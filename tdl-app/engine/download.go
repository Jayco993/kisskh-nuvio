package engine

import (
	"context"
	"errors"
	"fmt"
	"net/url"
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"sync"
	"time"

	"github.com/gotd/td/telegram"
	"github.com/gotd/td/telegram/query"
	"github.com/gotd/td/telegram/query/dialogs"
	"github.com/gotd/td/tg"
	"github.com/gotd/td/tgerr"
)

const (
	chunk   = 512 * 1024
	threads = 4
	stall   = 3 * time.Minute
)

var errRemoved = errors.New("removed")

// permanent marks errors that retrying cannot fix.
type permanent struct{ msg string }

func (p permanent) Error() string { return p.msg }

type link struct {
	username string
	channel  int64
	msg      int
	saved    bool
}

func parseLink(s string) (link, error) {
	var l link
	s = strings.TrimSpace(s)
	if rest, ok := strings.CutPrefix(s, "saved:"); ok {
		n, err := strconv.Atoi(rest)
		l.saved, l.msg = true, n
		return l, err
	}
	if !strings.Contains(s, "://") {
		s = "https://" + s
	}
	u, err := url.Parse(s)
	if err != nil || (u.Host != "t.me" && u.Host != "telegram.me") {
		return l, errors.New("not a t.me message link")
	}
	p := strings.Split(strings.Trim(u.Path, "/"), "/")
	if len(p) < 2 {
		return l, errors.New("link has no message number")
	}
	if l.msg, err = strconv.Atoi(p[len(p)-1]); err != nil {
		return l, errors.New("link has no message number")
	}
	if p[0] == "c" {
		if len(p) < 3 {
			return l, errors.New("link has no message number")
		}
		if l.channel, err = strconv.ParseInt(p[1], 10, 64); err != nil {
			return l, errors.New("bad chat number in link")
		}
	} else {
		l.username = p[0]
	}
	return l, nil
}

// Add queues a message link. Adding a failed link again retries it.
func Add(s string) error {
	s = strings.TrimSpace(s)
	if _, err := parseLink(s); err != nil {
		return err
	}
	mu.Lock()
	defer mu.Unlock()
	for _, it := range items {
		if it.Link == s {
			if it.State == "failed" || it.State == "done" {
				it.State, it.Error = "queued", ""
				save()
			}
			return nil
		}
	}
	items = append(items, &item{ID: time.Now().UnixNano(), Link: s, Name: s, State: "queued"})
	save()
	return nil
}

// Remove drops an item and its unfinished file.
func Remove(id int64) {
	mu.Lock()
	defer mu.Unlock()
	for i, it := range items {
		if it.ID == id {
			if it.Part != "" {
				_ = os.Remove(it.Part)
			}
			items = append(items[:i], items[i+1:]...)
			save()
			return
		}
	}
}

func next() *item {
	mu.Lock()
	defer mu.Unlock()
	for _, it := range items {
		if it.State == "queued" {
			it.State = "active"
			return it
		}
	}
	return nil
}

func exists(it *item) bool {
	mu.Lock()
	defer mu.Unlock()
	for _, x := range items {
		if x == it {
			return true
		}
	}
	return false
}

func update(f func()) {
	mu.Lock()
	defer mu.Unlock()
	f()
	save()
}

// process retries one item until it is done, removed or impossible.
func process(ctx context.Context, c *telegram.Client, it *item) {
	wait := time.Second
	for exists(it) && ctx.Err() == nil {
		before := progress(it)
		err := download(ctx, c, it)
		if err == nil {
			update(func() { it.State, it.Error = "done", "" })
			return
		}
		if errors.Is(err, errRemoved) {
			return
		}
		var p permanent
		rpc, isRPC := tgerr.As(err)
		if errors.As(err, &p) || (isRPC && (rpc.Code == 400 || rpc.Code == 403) && !expired(err)) {
			update(func() { it.State, it.Error = "failed", err.Error() })
			return
		}
		if isRPC && rpc.Code == 401 {
			update(func() { it.State = "queued" })
			setStep("need_phone")
			return
		}
		update(func() { it.Error = "retrying: " + err.Error() })
		if progress(it) > before || expired(err) {
			wait = time.Second
		}
		if d, ok := tgerr.AsFloodWait(err); ok {
			time.Sleep(d)
		}
		time.Sleep(wait)
		if wait < 30*time.Second {
			wait *= 2
		}
	}
}

func progress(it *item) int64 {
	mu.Lock()
	defer mu.Unlock()
	return it.Done
}

func expired(err error) bool {
	return tgerr.Is(err, "FILE_REFERENCE_EXPIRED", "FILE_REFERENCE_INVALID")
}

type media struct {
	name string
	size int64
	dc   int
	loc  tg.InputFileLocationClass
}

func findChannel(ctx context.Context, api *tg.Client, l link) (*tg.InputChannel, error) {
	if l.username != "" {
		res, err := api.ContactsResolveUsername(ctx, &tg.ContactsResolveUsernameRequest{Username: l.username})
		if err != nil {
			return nil, err
		}
		for _, ch := range res.Chats {
			if v, ok := ch.(*tg.Channel); ok {
				return &tg.InputChannel{ChannelID: v.ID, AccessHash: v.AccessHash}, nil
			}
		}
		return nil, permanent{"that name is not a channel or group"}
	}
	var found *tg.InputChannel
	stop := errors.New("found")
	err := query.GetDialogs(api).BatchSize(100).ForEach(ctx, func(_ context.Context, e dialogs.Elem) error {
		if p, ok := e.Peer.(*tg.InputPeerChannel); ok && p.ChannelID == l.channel {
			found = &tg.InputChannel{ChannelID: p.ChannelID, AccessHash: p.AccessHash}
			return stop
		}
		return nil
	})
	if found != nil {
		return found, nil
	}
	if err != nil {
		return nil, err
	}
	return nil, permanent{"chat not found: this account is not a member"}
}

// resolve fetches the message again, which also gives a fresh file reference.
func resolve(ctx context.Context, api *tg.Client, s string) (media, error) {
	var m media
	l, err := parseLink(s)
	if err != nil {
		return m, permanent{err.Error()}
	}
	ctx, cancel := context.WithTimeout(ctx, 3*time.Minute)
	defer cancel()
	var res tg.MessagesMessagesClass
	prefix := fmt.Sprintf("saved_%d_", l.msg)
	id := []tg.InputMessageClass{&tg.InputMessageID{ID: l.msg}}
	if l.saved {
		res, err = api.MessagesGetMessages(ctx, id)
	} else {
		ch, cerr := findChannel(ctx, api, l)
		if cerr != nil {
			return m, cerr
		}
		prefix = fmt.Sprintf("%d_%d_", ch.ChannelID, l.msg)
		res, err = api.ChannelsGetMessages(ctx, &tg.ChannelsGetMessagesRequest{Channel: ch, ID: id})
	}
	if err != nil {
		return m, err
	}
	list, ok := res.(interface{ GetMessages() []tg.MessageClass })
	if !ok || len(list.GetMessages()) == 0 {
		return m, permanent{"message not found"}
	}
	msg, ok := list.GetMessages()[0].(*tg.Message)
	if !ok {
		return m, permanent{"message not found"}
	}
	return mediaOf(msg, prefix)
}

// mediaOf describes the file attached to a message.
func mediaOf(msg *tg.Message, prefix string) (media, error) {
	var m media
	switch v := msg.Media.(type) {
	case *tg.MessageMediaDocument:
		d, ok := v.Document.(*tg.Document)
		if !ok {
			break
		}
		name := ""
		for _, a := range d.Attributes {
			if f, ok := a.(*tg.DocumentAttributeFilename); ok {
				name = f.FileName
			}
		}
		if name == "" {
			name = "file" + extension(d.MimeType)
		}
		return media{
			name: prefix + clean(name),
			size: d.Size,
			dc:   d.DCID,
			loc: &tg.InputDocumentFileLocation{
				ID: d.ID, AccessHash: d.AccessHash, FileReference: d.FileReference,
			},
		}, nil
	case *tg.MessageMediaPhoto:
		p, ok := v.Photo.(*tg.Photo)
		if !ok {
			break
		}
		kind, size := "", 0
		for _, s := range p.Sizes {
			switch x := s.(type) {
			case *tg.PhotoSize:
				if x.Size > size {
					kind, size = x.Type, x.Size
				}
			case *tg.PhotoSizeProgressive:
				for _, n := range x.Sizes {
					if n > size {
						kind, size = x.Type, n
					}
				}
			}
		}
		if size == 0 {
			break
		}
		return media{
			name: prefix + "photo.jpg",
			size: int64(size),
			dc:   p.DCID,
			loc: &tg.InputPhotoFileLocation{
				ID: p.ID, AccessHash: p.AccessHash, FileReference: p.FileReference, ThumbSize: kind,
			},
		}, nil
	}
	return m, permanent{"this message has no file"}
}

func extension(mime string) string {
	switch mime {
	case "video/mp4":
		return ".mp4"
	case "video/x-matroska":
		return ".mkv"
	case "audio/mpeg":
		return ".mp3"
	}
	return ".bin"
}

func clean(s string) string {
	s = strings.Map(func(r rune) rune {
		if r < 32 || strings.ContainsRune(`/\:*?"<>|`, r) {
			return '_'
		}
		return r
	}, s)
	// Android limits names to 255 bytes; keep the end so the extension survives.
	for len(s) > 180 {
		r := []rune(s)
		s = string(r[1:])
	}
	return s
}

// download resumes from the .part file and returns on the first error.
func download(ctx context.Context, c *telegram.Client, it *item) error {
	m, err := resolve(ctx, c.API(), it.Link)
	if err != nil {
		return err
	}
	if err := os.MkdirAll(outDir, 0o755); err != nil {
		return err
	}
	final := filepath.Join(outDir, m.name)
	update(func() { it.Name, it.Size, it.Part = m.name, m.size, final+".part" })
	if st, err := os.Stat(final); err == nil && st.Size() == m.size {
		update(func() { it.Done = m.size })
		return nil
	}

	part := final + ".part"
	f, err := os.OpenFile(part, os.O_CREATE|os.O_WRONLY, 0o644)
	if errors.Is(err, os.ErrExist) || errors.Is(err, os.ErrPermission) {
		// Android blocks this name (left by an old install): use another.
		part = final + ".new.part"
		update(func() { it.Part = part })
		f, err = os.OpenFile(part, os.O_CREATE|os.O_WRONLY, 0o644)
	}
	if err != nil {
		return err
	}
	defer f.Close()
	st, err := f.Stat()
	if err != nil {
		return err
	}
	offset := st.Size()
	if offset > m.size {
		offset = 0
	}
	offset -= offset % chunk
	if err := f.Truncate(offset); err != nil {
		return err
	}
	update(func() { it.Done = offset })

	api := c.API()
	if m.dc != c.Config().ThisDC {
		dctx, cancel := context.WithTimeout(ctx, stall)
		inv, err := c.DC(dctx, m.dc, threads)
		cancel()
		if err != nil {
			return err
		}
		defer inv.Close()
		api = tg.NewClient(inv)
	}

	for offset < m.size {
		if !exists(it) {
			return errRemoved
		}
		var (
			wg    sync.WaitGroup
			parts [threads][]byte
			errs  [threads]error
		)
		for i := 0; i < threads; i++ {
			off := offset + int64(i*chunk)
			if off >= m.size {
				break
			}
			wg.Add(1)
			go func(i int, off int64) {
				defer wg.Done()
				parts[i], errs[i] = fetch(ctx, api, m.loc, off)
			}(i, off)
		}
		wg.Wait()
		for i := 0; i < threads && offset < m.size; i++ {
			if errs[i] != nil {
				return errs[i]
			}
			want := m.size - offset
			if want > chunk {
				want = chunk
			}
			if int64(len(parts[i])) < want {
				return errors.New("short read")
			}
			if _, err := f.WriteAt(parts[i][:want], offset); err != nil {
				return err
			}
			offset += want
			mu.Lock()
			it.Done, it.Error = offset, ""
			mu.Unlock()
		}
		mu.Lock()
		it.Done, it.Error = offset, ""
		mu.Unlock()
	}
	if err := f.Sync(); err != nil {
		return err
	}
	return os.Rename(part, final)
}

func fetch(ctx context.Context, api *tg.Client, loc tg.InputFileLocationClass, off int64) ([]byte, error) {
	ctx, cancel := context.WithTimeout(ctx, stall)
	defer cancel()
	res, err := api.UploadGetFile(ctx, &tg.UploadGetFileRequest{
		Precise: true, Location: loc, Offset: off, Limit: chunk,
	})
	if err != nil {
		return nil, err
	}
	f, ok := res.(*tg.UploadFile)
	if !ok {
		return nil, errors.New("unexpected CDN redirect")
	}
	return f.Bytes, nil
}

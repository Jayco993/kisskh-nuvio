package engine

import (
	"encoding/json"
	"errors"

	"github.com/gotd/td/tg"
)

type savedFile struct {
	ID   int    `json:"id"`
	Name string `json:"name"`
	Size int64  `json:"size"`
}

// Saved lists one page of files in Saved Messages, newest first.
// Pass 0 for the first page, then "next" until it is 0.
func Saved(offset int) (string, error) {
	c, ctx, cancel, err := current()
	if err != nil {
		return "", err
	}
	defer cancel()
	res, err := c.API().MessagesGetHistory(ctx, &tg.MessagesGetHistoryRequest{
		Peer: &tg.InputPeerSelf{}, OffsetID: offset, Limit: 100,
	})
	if err != nil {
		return "", err
	}
	list, ok := res.(interface{ GetMessages() []tg.MessageClass })
	if !ok {
		return "", errors.New("unexpected reply from Telegram")
	}
	files, next := []savedFile{}, 0
	for _, x := range list.GetMessages() {
		next = x.GetID()
		if msg, ok := x.(*tg.Message); ok {
			if m, err := mediaOf(msg, ""); err == nil {
				files = append(files, savedFile{msg.ID, m.name, m.size})
			}
		}
	}
	b, err := json.Marshal(map[string]any{"items": files, "next": next})
	return string(b), err
}

// Package engine is a download-only Telegram client bound to Android with gomobile.
// Rule: a download never gives up on a temporary error.
package engine

import (
	"context"
	"encoding/json"
	"errors"
	"os"
	"path/filepath"
	"sync"
	"time"

	"github.com/cenkalti/backoff/v4"
	"github.com/gotd/td/session"
	"github.com/gotd/td/telegram"
	"github.com/gotd/td/telegram/auth"
	"github.com/gotd/td/tg"
)

// Telegram Desktop app ID, as used by tdl.
const (
	appID   = 2040
	appHash = "b18441a1ff607e10a989891a5462e627"
)

type item struct {
	ID    int64  `json:"id"`
	Link  string `json:"link"`
	Name  string `json:"name"`
	Done  int64  `json:"done"`
	Size  int64  `json:"size"`
	State string `json:"state"` // queued, active, done, failed
	Error string `json:"error"`
	Part  string `json:"part"`
}

var (
	mu       sync.Mutex
	started  bool
	dataDir  string
	outDir   string
	items    []*item
	authStep = "connecting"
	lastErr  string
	phone    string
	codeHash string
	client   *telegram.Client
	runCtx   context.Context
)

// Start connects and processes the queue. Calling it again does nothing.
func Start(stateDir, downloadDir string) {
	mu.Lock()
	defer mu.Unlock()
	if started {
		return
	}
	started, dataDir, outDir = true, stateDir, downloadDir
	load()
	go run()
}

func run() {
	for {
		b := func() backoff.BackOff {
			e := backoff.NewExponentialBackOff()
			e.MaxElapsedTime = 0 // never give up reconnecting
			e.MaxInterval = 30 * time.Second
			return e
		}
		c := telegram.NewClient(appID, appHash, telegram.Options{
			SessionStorage:      &session.FileStorage{Path: filepath.Join(dataDir, "session.json")},
			ReconnectionBackoff: b,
			NoUpdates:           true,
		})
		err := c.Run(context.Background(), func(ctx context.Context) error {
			mu.Lock()
			client, runCtx = c, ctx
			mu.Unlock()
			return work(ctx, c)
		})
		mu.Lock()
		client, runCtx, authStep = nil, nil, "connecting"
		if err != nil {
			lastErr = err.Error()
		}
		mu.Unlock()
		time.Sleep(3 * time.Second)
	}
}

func work(ctx context.Context, c *telegram.Client) error {
	for {
		if ctx.Err() != nil {
			return ctx.Err()
		}
		switch step() {
		case "connecting":
			sctx, cancel := context.WithTimeout(ctx, 30*time.Second)
			st, err := c.Auth().Status(sctx)
			cancel()
			if err != nil {
				setErr(err)
			} else if st.Authorized {
				setStep("ok")
			} else {
				setStep("need_phone")
			}
		case "ok":
			if it := next(); it != nil {
				process(ctx, c, it)
				continue
			}
		}
		time.Sleep(time.Second)
	}
}

func step() string {
	mu.Lock()
	defer mu.Unlock()
	return authStep
}

func setStep(s string) {
	mu.Lock()
	defer mu.Unlock()
	authStep, lastErr = s, ""
}

func setErr(err error) {
	mu.Lock()
	defer mu.Unlock()
	lastErr = err.Error()
}

func current() (*telegram.Client, context.Context, context.CancelFunc, error) {
	mu.Lock()
	defer mu.Unlock()
	if client == nil {
		return nil, nil, nil, errors.New("not connected yet, try again")
	}
	ctx, cancel := context.WithTimeout(runCtx, time.Minute)
	return client, ctx, cancel, nil
}

// SendCode asks Telegram to send a login code to the phone number.
func SendCode(number string) error {
	c, ctx, cancel, err := current()
	if err != nil {
		return err
	}
	defer cancel()
	sent, err := c.Auth().SendCode(ctx, number, auth.SendCodeOptions{})
	if err != nil {
		return err
	}
	code, ok := sent.(*tg.AuthSentCode)
	if !ok {
		return errors.New("unexpected reply from Telegram")
	}
	mu.Lock()
	phone, codeHash = number, code.PhoneCodeHash
	mu.Unlock()
	setStep("need_code")
	return nil
}

// SignIn submits the login code.
func SignIn(code string) error {
	c, ctx, cancel, err := current()
	if err != nil {
		return err
	}
	defer cancel()
	mu.Lock()
	p, h := phone, codeHash
	mu.Unlock()
	_, err = c.Auth().SignIn(ctx, p, code, h)
	if errors.Is(err, auth.ErrPasswordAuthNeeded) {
		setStep("need_password")
		return nil
	}
	if err != nil {
		return err
	}
	setStep("ok")
	return nil
}

// Password submits the two-step verification password.
func Password(password string) error {
	c, ctx, cancel, err := current()
	if err != nil {
		return err
	}
	defer cancel()
	if _, err = c.Auth().Password(ctx, password); err != nil {
		return err
	}
	setStep("ok")
	return nil
}

// Status returns the login step, last error and queue as JSON.
func Status() string {
	mu.Lock()
	defer mu.Unlock()
	b, _ := json.Marshal(map[string]any{"auth": authStep, "error": lastErr, "items": items})
	return string(b)
}

func load() {
	b, err := os.ReadFile(filepath.Join(dataDir, "queue.json"))
	if err != nil {
		return
	}
	if err := json.Unmarshal(b, &items); err != nil {
		lastErr = err.Error()
	}
	for _, it := range items {
		if it.State == "active" {
			it.State = "queued"
		}
	}
}

// save must be called with mu held.
func save() {
	b, err := json.Marshal(items)
	if err != nil {
		return
	}
	p := filepath.Join(dataDir, "queue.json")
	if os.WriteFile(p+".tmp", b, 0o600) == nil {
		_ = os.Rename(p+".tmp", p)
	}
}

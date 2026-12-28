package main

import (
	"encoding/base64"
	"encoding/json"
)

const (
	prefix        = "SCRIBBLY"
	database      = "scribbly"
	defaultListen = "127.0.0.1:8444"
	bodyLimit     = 10 << 20
	microphone    = "(self)"
)

var assets = map[string]bool{"/index.html": true, "/style.css": true, "/scribbly.js": true, "/mark.svg": true, "/grain.svg": true, "/fonts/dm-sans.woff2": true, "/fonts/caveat.woff2": true, "/app/index.html": true, "/app/backup.js": true, "/app/workspace.css": true, "/app/workspace.js": true}

// Accept only the existing encrypted v2 envelope. The server never needs the backup password.
func validated(raw []byte) []byte {
	var e struct {
		Version int    `json:"scribbly"`
		Salt    string `json:"salt"`
		IV      string `json:"iv"`
		Payload string `json:"payload"`
	}
	if !strict(raw, &e) || e.Version != 2 || len(e.Salt) != 24 || len(e.IV) != 16 || len(e.Payload) < 24 {
		return nil
	}
	for _, part := range []struct {
		v string
		n int
	}{{e.Salt, 16}, {e.IV, 12}, {e.Payload, 0}} {
		b, err := base64.StdEncoding.Strict().DecodeString(part.v)
		if err != nil || (part.n > 0 && len(b) != part.n) || len(b) < 12 || base64.StdEncoding.EncodedLen(len(b)) != len(part.v) {
			return nil
		}
	}
	b, _ := json.Marshal(e)
	return b
}

// Manual backups remain v2. Sync v3 stores two independent envelopes for the
// same random library key and an authenticated, separately encrypted library.
func validatedSync(raw []byte) []byte {
	var e struct {
		Version  int             `json:"scribbly"`
		Phrase   json.RawMessage `json:"phrase"`
		Recovery json.RawMessage `json:"recovery"`
		IV       string          `json:"iv"`
		Payload  string          `json:"payload"`
	}
	if !strict(raw, &e) || e.Version != 3 {
		return validated(raw)
	}
	for _, wrap := range []*json.RawMessage{&e.Phrase, &e.Recovery} {
		if len(*wrap) > 512 {
			return nil
		}
		*wrap = validated(*wrap)
		var slot struct{ Payload string }
		if *wrap == nil || json.Unmarshal(*wrap, &slot) != nil {
			return nil
		}
		b, err := base64.StdEncoding.Strict().DecodeString(slot.Payload)
		// JSON-encoded base64 of 32 bytes plus a 16-byte authentication tag.
		if err != nil || len(b) != 46+16 {
			return nil
		}
	}
	iv, err := base64.StdEncoding.Strict().DecodeString(e.IV)
	if err != nil || len(iv) != 12 || len(e.IV) != 16 {
		return nil
	}
	payload, err := base64.StdEncoding.Strict().DecodeString(e.Payload)
	if err != nil || len(payload) <= 16 || base64.StdEncoding.EncodedLen(len(payload)) != len(e.Payload) {
		return nil
	}
	b, _ := json.Marshal(e)
	return b
}

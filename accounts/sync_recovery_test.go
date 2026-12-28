package main

import (
	"encoding/base64"
	"encoding/json"
	"testing"
)

func TestSyncRecoveryEnvelope(t *testing.T) {
	b64 := func(n int) string { return base64.StdEncoding.EncodeToString(make([]byte, n)) }
	wrap := map[string]any{"scribbly": 2, "salt": b64(16), "iv": b64(12), "payload": b64(62)}
	row := map[string]any{"scribbly": 3, "phrase": wrap, "recovery": wrap, "iv": b64(12), "payload": b64(70)}
	raw := func(v any) []byte { b, _ := json.Marshal(v); return b }
	if validatedSync(raw(row)) == nil || validated(raw(row)) != nil || validatedSync(raw(wrap)) == nil {
		t.Fatal("envelope version policy")
	}
	for k, v := range map[string]any{"recovery": nil, "phrase": "plaintext", "payload": "plaintext", "iv": b64(11), "secret": "plaintext", "scribbly": 4} {
		prior, ok := row[k]
		row[k] = v
		if validatedSync(raw(row)) != nil {
			t.Errorf("accepted malformed %s", k)
		}
		if ok {
			row[k] = prior
		} else {
			delete(row, k)
		}
	}
	wrap["payload"] = b64(17)
	if validatedSync(raw(row)) != nil {
		t.Error("wrong library key size")
	}
}

package main

import (
	"bytes"
	"testing"
)

func TestLibraryKeyBinding(t *testing.T) {
	key := bytes.Repeat([]byte{3}, 32)
	slot := bytes.Repeat([]byte{7}, 32)
	sealed, err := protectLibraryKey(key, slot, true)
	if err != nil || bytes.Contains(sealed, key) {
		t.Fatal("DPAPI protection failed", err)
	}
	value, err := protectLibraryKey(sealed, slot, false)
	if err != nil || !bytes.Equal(key, value) {
		t.Fatal("DPAPI round trip failed", err)
	}
	slot[0]++
	if _, err = protectLibraryKey(sealed, slot, false); err == nil {
		t.Fatal("wrong account binding")
	}
	d := &Desktop{}
	if d.SyncVault("status", "../bad", "") != "" {
		t.Fatal("accepted invalid slot")
	}
}

func TestHelloAvailability(t *testing.T) {
	ok, err := helloCheck(false)
	if err != nil {
		t.Skipf("Windows Hello unavailable: %v", err)
	}
	t.Logf("Windows Hello available: %v", ok)
}

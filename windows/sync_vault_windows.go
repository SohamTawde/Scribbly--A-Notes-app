package main

import (
	"encoding/base64"
	"encoding/hex"
	"os"
	"path/filepath"
	"sync"
	"unsafe"

	"golang.org/x/sys/windows"
)

var vaultMutex sync.Mutex

// DPAPI protects the cached library key for this Windows user. Windows Hello
// is a separate in-app consent check, not a hardware binding of the DPAPI blob.
func protectLibraryKey(data, entropy []byte, seal bool) ([]byte, error) {
	in := windows.DataBlob{Size: uint32(len(data)), Data: &data[0]}
	context := windows.DataBlob{Size: uint32(len(entropy)), Data: &entropy[0]}
	var out windows.DataBlob
	var err error
	if seal {
		err = windows.CryptProtectData(&in, nil, &context, 0, nil, windows.CRYPTPROTECT_UI_FORBIDDEN, &out)
	} else {
		err = windows.CryptUnprotectData(&in, nil, &context, 0, nil, windows.CRYPTPROTECT_UI_FORBIDDEN, &out)
	}
	if err != nil {
		return nil, err
	}
	defer windows.LocalFree(windows.Handle(unsafe.Pointer(out.Data)))
	buf := unsafe.Slice(out.Data, out.Size)
	defer clear(buf)
	return append([]byte(nil), buf...), nil
}

func (d *Desktop) SyncVault(action, slot, secret string) string {
	if len(slot) != 64 || !vaultMutex.TryLock() {
		return ""
	}
	defer vaultMutex.Unlock()
	binding, err := hex.DecodeString(slot)
	if err != nil || hex.EncodeToString(binding) != slot {
		return ""
	}
	root, err := os.UserCacheDir()
	if err != nil {
		return ""
	}
	dir := filepath.Join(root, "Scribbly", "Sync")
	path := filepath.Join(dir, slot+".bin")
	stat, err := os.Lstat(path)
	if err != nil && !os.IsNotExist(err) {
		return ""
	}
	saved := err == nil
	if saved && (!stat.Mode().IsRegular() || stat.Size() > 4096 || stat.Size() == 0) {
		return ""
	}
	switch action {
	case "status":
		if saved {
			return "saved"
		}
		if ok, _ := helloCheck(false); ok {
			return "available"
		}
	case "forget":
		if !saved || os.Remove(path) == nil {
			return "ok"
		}
	case "save":
		value, err := base64.StdEncoding.Strict().DecodeString(secret)
		if err != nil || len(value) != 32 || saved {
			return ""
		}
		defer clear(value)
		if ok, _ := helloCheck(true); !ok {
			return ""
		}
		blob, err := protectLibraryKey(value, binding, true)
		if err != nil || os.MkdirAll(dir, 0700) != nil {
			return ""
		}
		f, err := os.CreateTemp(dir, "sync-*")
		if err != nil {
			return ""
		}
		defer os.Remove(f.Name())
		_, err = f.Write(blob)
		if f.Close() == nil && err == nil && os.Rename(f.Name(), path) == nil {
			return "ok"
		}
	case "open":
		if !saved {
			return ""
		}
		if ok, _ := helloCheck(true); !ok {
			return ""
		}
		blob, err := os.ReadFile(path)
		if err != nil || len(blob) == 0 || len(blob) > 4096 {
			return ""
		}
		value, err := protectLibraryKey(blob, binding, false)
		if err != nil || len(value) != 32 {
			return ""
		}
		defer clear(value)
		return base64.StdEncoding.EncodeToString(value)
	}
	return ""
}

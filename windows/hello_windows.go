package main

import (
	"fmt"
	"os"
	"runtime"
	"syscall"
	"time"
	"unsafe"

	"golang.org/x/sys/windows"
)

// Windows SDK UserConsentVerifierInterop.idl and windows.security.credentials.ui.h.
// The Wails bridge runs off the UI thread, so keep an MTA initialized for the
// entire operation. Never treat a successful HRESULT alone as user approval.
type helloObject struct{ vtable *[10]uintptr }

func (obj *helloObject) release() { syscall.SyscallN(obj.vtable[2], uintptr(unsafe.Pointer(obj))) }

func helloCheck(prompt bool) (bool, error) {
	runtime.LockOSThread()
	defer runtime.UnlockOSThread()
	dll := windows.NewLazySystemDLL("combase.dll")
	hr, _, _ := dll.NewProc("RoInitialize").Call(1)
	if int32(hr) < 0 {
		return false, fmt.Errorf("RoInitialize: %x", hr)
	}
	defer dll.NewProc("RoUninitialize").Call()
	makeString := func(value string) uintptr {
		data, _ := windows.UTF16FromString(value)
		var s uintptr
		hr, _, _ := dll.NewProc("WindowsCreateString").Call(uintptr(unsafe.Pointer(&data[0])), uintptr(len(data)-1), uintptr(unsafe.Pointer(&s)))
		if int32(hr) < 0 {
			return 0
		}
		return s
	}
	class := makeString("Windows.Security.Credentials.UI.UserConsentVerifier")
	if class == 0 {
		return false, fmt.Errorf("class unavailable")
	}
	defer dll.NewProc("WindowsDeleteString").Call(class)
	iid, _ := windows.GUIDFromString("{af4f3f91-564c-4ddc-b8b5-973447627c65}")
	if prompt {
		iid, _ = windows.GUIDFromString("{39e050c3-4e74-441a-8dc0-b81104df949c}")
	}
	var factory, op, info *helloObject
	hr, _, _ = dll.NewProc("RoGetActivationFactory").Call(class, uintptr(unsafe.Pointer(&iid)), uintptr(unsafe.Pointer(&factory)))
	if int32(hr) < 0 || factory == nil {
		return false, fmt.Errorf("Hello activation: %x", hr)
	}
	defer factory.release()
	if prompt {
		hwnd := windows.GetForegroundWindow()
		var pid uint32
		tid, _ := windows.GetWindowThreadProcessId(hwnd, &pid)
		if hwnd == 0 || tid == 0 || int(pid) != os.Getpid() {
			return false, fmt.Errorf("Scribbly must be in front")
		}
		message := makeString("Allow Scribbly to use your sync key on this PC")
		if message == 0 {
			return false, fmt.Errorf("message unavailable")
		}
		defer dll.NewProc("WindowsDeleteString").Call(message)
		resultIID, _ := windows.GUIDFromString("{fd596ffd-2318-558f-9dbe-d21df43764a5}")
		// IUserConsentVerifierInterop::RequestVerificationForWindowAsync
		hr, _, _ = syscall.SyscallN(factory.vtable[6], uintptr(unsafe.Pointer(factory)), uintptr(hwnd), message, uintptr(unsafe.Pointer(&resultIID)), uintptr(unsafe.Pointer(&op)))
	} else {
		// IUserConsentVerifierStatics::CheckAvailabilityAsync
		hr, _, _ = syscall.SyscallN(factory.vtable[6], uintptr(unsafe.Pointer(factory)), uintptr(unsafe.Pointer(&op)))
	}
	if int32(hr) < 0 || op == nil {
		return false, fmt.Errorf("Hello operation: %x", hr)
	}
	defer op.release()
	infoIID, _ := windows.GUIDFromString("{00000036-0000-0000-c000-000000000046}")
	hr, _, _ = syscall.SyscallN(op.vtable[0], uintptr(unsafe.Pointer(op)), uintptr(unsafe.Pointer(&infoIID)), uintptr(unsafe.Pointer(&info)))
	if int32(hr) < 0 || info == nil {
		return false, fmt.Errorf("IAsyncInfo: %x", hr)
	}
	defer info.release()
	timeout := 5 * time.Second
	if prompt {
		timeout = 2 * time.Minute
	}
	for end := time.Now().Add(timeout); time.Now().Before(end); {
		var status int32
		hr, _, _ = syscall.SyscallN(info.vtable[7], uintptr(unsafe.Pointer(info)), uintptr(unsafe.Pointer(&status)))
		if int32(hr) < 0 || status > 1 {
			return false, fmt.Errorf("Hello did not complete")
		}
		if status == 1 {
			result := int32(-1)
			hr, _, _ = syscall.SyscallN(op.vtable[8], uintptr(unsafe.Pointer(op)), uintptr(unsafe.Pointer(&result)))
			if int32(hr) < 0 {
				return false, fmt.Errorf("Hello result: %x", hr)
			}
			// UserConsentVerifierAvailability.Available / UserConsentVerificationResult.Verified.
			return result == 0, nil
		}
		time.Sleep(60 * time.Millisecond)
	}
	syscall.SyscallN(info.vtable[9], uintptr(unsafe.Pointer(info))) // IAsyncInfo::Cancel
	return false, fmt.Errorf("Hello timeout")
}

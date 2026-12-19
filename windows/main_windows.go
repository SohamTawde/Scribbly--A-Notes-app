package main

import (
	"context"
	"embed"
	"errors"
	"io/fs"
	"os"
	"path/filepath"
	"strings"
	"sync/atomic"

	"github.com/wailsapp/wails/v2"
	"github.com/wailsapp/wails/v2/pkg/options"
	"github.com/wailsapp/wails/v2/pkg/options/assetserver"
	"github.com/wailsapp/wails/v2/pkg/options/windows"
	"github.com/wailsapp/wails/v2/pkg/runtime"
)

//go:embed build/ui
var files embed.FS

type Desktop struct {
	ctx     context.Context
	editing atomic.Bool
}

// Let the editor confirm an Alt+F4 or taskbar close while a note is open.
func (d *Desktop) SetEditing(open bool) { d.editing.Store(open) }

func (d *Desktop) beforeClose(ctx context.Context) bool {
	if !d.editing.Load() {
		return false
	}
	runtime.EventsEmit(ctx, "scribbly:close")
	return true
}

// The WebView can request a backup, but only the native picker chooses its path.
func (d *Desktop) SaveBackup(content string) (bool, error) {
	name, err := runtime.SaveFileDialog(d.ctx, runtime.SaveDialogOptions{
		Title: "Export Scribbly backup", DefaultFilename: "Scribbly.json",
		Filters: []runtime.FileFilter{{DisplayName: "Scribbly backup", Pattern: "*.json"}},
	})
	if err != nil || name == "" {
		return false, err
	}
	if !strings.EqualFold(filepath.Ext(name), ".json") {
		return false, errors.New("Choose a filename ending in .json")
	}
	if err := os.WriteFile(name, []byte(content), 0600); err != nil {
		return false, err
	}
	return true, nil
}

func main() {
	ui, err := fs.Sub(files, "build/ui")
	if err != nil {
		panic(err)
	}
	root, err := os.UserConfigDir()
	if err != nil {
		panic(err)
	}
	desktop := &Desktop{}
	err = wails.Run(&options.App{
		Title: "Scribbly", Frameless: true, Width: 1320, Height: 850, MinWidth: 720, MinHeight: 520,
		BackgroundColour: options.NewRGB(255, 252, 245),
		Windows: &windows.Options{
			WebviewUserDataPath: filepath.Join(root, "Scribbly", "WebView2"),
			WindowClassName:     "ScribblyNotes",
		},
		AssetServer:   &assetserver.Options{Assets: ui},
		OnBeforeClose: desktop.beforeClose,
		OnStartup:     func(ctx context.Context) { desktop.ctx = ctx },
		Bind:          []interface{}{desktop},
	})
	if err != nil {
		panic(err)
	}
}

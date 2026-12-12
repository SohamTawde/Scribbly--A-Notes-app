// Command resources generates the Windows icon and DPI manifest at build time.
package main

import (
	"image/png"
	"log"
	"os"

	"github.com/tc-hib/winres"
)

func check(err error) {
	if err != nil {
		log.Fatal(err)
	}
}

func main() {
	input, err := os.Open("icon.png")
	check(err)
	img, err := png.Decode(input)
	check(err)
	check(input.Close())
	icon, err := winres.NewIconFromResizedImage(img, []int{256, 128, 64, 48, 32, 16})
	check(err)
	var rs winres.ResourceSet
	check(rs.SetIcon(winres.ID(1), icon))
	rs.SetManifest(winres.AppManifest{DPIAwareness: winres.DPIPerMonitorV2})
	out, err := os.Create("rsrc_windows_amd64.syso")
	check(err)
	check(rs.WriteObject(out, winres.ArchAMD64))
	check(out.Close())
}

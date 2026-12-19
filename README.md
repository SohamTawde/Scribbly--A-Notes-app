<p align="center">
  <img src="docs/banner.svg" alt="Scribbly — Notes, lists and little drawings" width="100%">
</p>

<p align="center">
  <strong>Scribbly keeps notes, sketches and voice memos on your device. No account required.</strong>
</p>

<p align="center">
  <a href="#web">Web</a> &nbsp; · &nbsp;
  <a href="#windows">Windows</a> &nbsp; · &nbsp;
  <a href="#android">Android</a> &nbsp; · &nbsp;
  <a href="#reminders-and-notifications">Reminders</a> &nbsp; · &nbsp;
  <a href="#backups">Backups</a> &nbsp; · &nbsp;
  <a href="LICENSE">All rights reserved</a>
</p>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/dark.png">
  <img src="docs/workspace.png" alt="Scribbly in a browser, with a pinned weekend checklist, a cat sketch and four pastel notes" width="100%">
</picture>

## Scribbly in action

| Pin a plan | Sketch an idea |
| :--- | :--- |
| ![Writing a cycling note, pinning it and searching for Saturday ride](docs/ride.gif) | ![Drawing a sunrise over two peaks and saving it to My notes](docs/sunrise.gif) |
| Add a tag and pin the note so it stays above recent edits. | Draw on the canvas, give the sketch a title and find it by name. |

On Windows and the web, use the bell to set a reminder for a note. If you archive it by mistake, choose **Undo** in the popup to bring it back.

## Make it yours

Start with a **checklist** for the weekend. Pin it, cross off the first errand, then open **Sketch** and draw what you want your new desk to look like. Give both notes the same tag to find them together later.

On Windows and the web, you can switch between a grid and a list, sort by title or last edit, and search inside notes and checklist items. Archive finished work or move it to Trash, where it stays until you restore or permanently delete it.

| | Web & Windows | Android |
| --- | --- | --- |
| Capture | Text, checklists, sketches, images and audio | Text, sketches, voice notes and photos with text recognition |
| Organize | Pins, six colors, tags, archive and trash | Sticky pinboard, tags, search and reminders by time or place |
| Storage | Separate local libraries with JSON backup and import | Local Room database and a private vault with device authentication |

## Quick start

Choose your platform below. Windows and the web share an editor, but each keeps its own library. See [Backups](#backups) to move notes between them.

### Web

Open [website/app/index.html](website/app/index.html) from your **local copy** in a current browser. Keep the `website` folder together so the fonts and artwork load. The [product page](website/index.html) has a separate, temporary playground.

For a stable local address, run the following from the repository root with Python 3, then open [localhost:8080/app/](http://localhost:8080/app/).

```sh
python -m http.server 8080 --bind 127.0.0.1 --directory website
```

> [!TIP]
> Press **/** to search or **Ctrl + S** to save an open note. Choose **Settings → Remove example notes** for a clean start. Any example you edited stays in your library.

### Windows

Build on 64-bit Windows with Go 1.23 or newer, PowerShell, and the Microsoft Edge WebView2 Runtime. Fetching Go modules on the first build requires internet access.

```powershell
.\windows\build.ps1
.\windows\build\Scribbly.exe
```

The [build script](windows/build.ps1) embeds the shared web workspace, fonts and artwork into the executable and creates `windows/build/Scribbly-Windows.zip`. The app runs without a local server. The library stays in your Windows profile, separate from the executable.

### Android

Open the project root in Android Studio with JDK 17 and Android SDK 36 installed. Let Gradle sync, then run the [app](app/) on a phone or emulator with Android 7.0 (API 24) or later.

To install a debug build from PowerShell with a device connected, run `.\gradlew.bat installDebug`.

## Reminders and notifications

In the Windows or web editor, choose the **bell**, set a local date and time, then save the note. Use the toolbar bell to see upcoming and overdue notes. Only active notes trigger reminders. Choose **Open** to edit a note or **Done** to clear its reminder.

Popups appear inside Scribbly. If you close the app or switch tabs, overdue reminders appear on your return. Archiving or moving a note to Trash also gives you a brief **Undo** option.

## Backups

**Each library lives on its own device.** There is no automatic sync. The Windows app and web app use IndexedDB, and each browser profile and site address has its own storage. Export a copy before clearing site data, changing addresses, or moving computers.

1. Open **Settings → Export backup** in the Windows or web app.
2. Keep the JSON file somewhere private. It includes attachments and trash, and is **unencrypted**.
3. On the destination, choose **Settings → Import backup**. Existing IDs are skipped, so importing again will leave the destination’s edits intact.

Android uses a separate format. The web and Windows apps accept attachments up to 12 MB each. Recording needs microphone permission and a supported browser or runtime. Use **Choose audio** to attach an existing recording.

## Inside the project

| Directory | What lives here |
| --- | --- |
| [app/](app/) | Native Android app built with Kotlin, Jetpack Compose and Room |
| [website/app/](website/app/) | Shared note editor, sketch canvas and local library in HTML, CSS and JavaScript |
| [windows/](windows/) | Go and Wails desktop shell, native backup dialog and Windows build tooling |
| [website/](website/) | Product page, interactive playground, fonts and artwork |

---

Made by [Soham Tawde](https://github.com/SohamTawde) · [All rights reserved](LICENSE) · [DM Sans](website/fonts/dm-sans-LICENSE.txt) and [Caveat](website/fonts/caveat-LICENSE.txt) under the SIL Open Font License.

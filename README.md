[English](README.md) · [繁體中文（香港）](README.zh-HK.md) · [繁體中文（台灣）](README.zh-TW.md) · [简体中文](README.zh-CN.md)

<div align="center">

<img src="app/res/drawable/ic_logo_old.png" width="120" alt="YogaNotes logo">

# YogaNotes

**Write by hand. Send straight to Notion. Even on a 2016 tablet.**

YogaNotes is a tiny, offline-first handwriting app with built-in Notion sync — built for the first-generation Lenovo Yoga Book and every stylus tablet modern note apps left behind.

✨ **Notion direct** · 🪶 **~200 KB** · 📄 **True A4** · 🌙 **Smart-dark exam PDFs** · ✒️ **Real pressure** · 🔌 **Fully offline**

[![Latest release](https://img.shields.io/github/v/release/bug-png/YogaNote?label=latest&color=brightgreen)](https://github.com/bug-png/YogaNote/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/bug-png/YogaNote/total?color=blue)](https://github.com/bug-png/YogaNote/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-yellow.svg)](LICENSE)
[![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-3ddc84?logo=android&logoColor=white)](#download)
[![APK size](https://img.shields.io/badge/APK-~200KB-orange)](#download)
[![Pure Java](https://img.shields.io/badge/pure-Java%20%C2%B7%20zero%20dependencies-b07219)](#build-from-source)

[Download](#download) · [Features](#features) · [Why YogaNotes?](#why-yoganotes) · [Screenshots](#screenshots) · [FAQ](#faq) · [繁體中文（香港）](README.zh-HK.md) · [繁體中文（台灣）](README.zh-TW.md) · [简体中文](README.zh-CN.md)

<img src="docs/screenshots/06-editor-a4.png" width="820" alt="YogaNotes editor with A4 paper">

</div>

---

## Why YogaNotes?

Modern handwriting apps assume modern hardware. On a 2016 Yoga Book — Atom CPU, 4 GB RAM, Android 7.1.1, an EMR pen in the keyboard deck — they lag, heat up, drain the battery, or simply refuse to install.

YogaNotes was written from scratch for exactly that machine:

- **~200 KB APK, pure Java, zero dependencies.** No Flutter engine, no web view, no bloat.
- **Dense pages stay smooth.** Incremental rendering, background saving, vector ink drawn at device resolution.
- **Real pen feel.** Pressure-sensitive strokes with a perfect-freehand-style outline algorithm, tuned on real hardware.
- **Your notes, your cloud.** Optional Notion sync to *your own* database — or fully offline, forever.

If your tablet still has a great pen but abandoned software, this is for you.

## Download

**[⬇ Download the latest APK](https://github.com/bug-png/YogaNote/releases/latest)** — every version from v1.0 is kept in [Releases](https://github.com/bug-png/YogaNote/releases).

1. Download `YogaNotes-vX.Y.apk` from Releases.
2. Install it (allow "install from unknown sources" if Android asks).
3. Upgrading over an existing install keeps all your notes. The app also checks for updates in **Settings → Check for updates** and cleans up the downloaded update file afterwards.

Requires **Android 6.0+**. A stylus is recommended; finger input works too.

## Highlights

### 🔗 Notion, built in — not bolted on
Finish a note, tap upload, done. YogaNotes files the PDF into **your own** Notion database, auto-matched to the right subject and tagged `ENote`. Multi-select a whole batch on the home screen. Your integration is shared with only the one database you choose — the app never sees the rest of your workspace. No Notion? Everything works fully offline.

### 🪶 Tiny and smooth on old hardware
~200 KB pure Java, zero dependencies, Android 6.0+. Dense pages, background saving, vector ink at device resolution — no lag, no heat, no bloat on weak tablets.

### 📄 Real paper, real exams
True A4 by default (plus A5, Letter, custom mm), fourteen paper templates, PDF/PNG exam import with **smart dark mode** that keeps diagrams readable, and export at exact page size.

### ✒️ Pen feel that respects your pen
Per-pen pressure curves and mm-accurate widths, zoom that remembers where you left each page, and an eraser that can return to your pen automatically. Notes are auto-saved and backed up before every upgrade.

## Features

| | |
|---|---|
| ✒️ **Four pens** | Fountain pen, ballpoint, pencil, highlighter — each remembers its own width (in real mm) and colour |
| 🎚️ **Pressure** | EMR pressure curve per pen, adjustable response, built-in pen-pressure test in Settings |
| 🧽 **Eraser** | Whole-stroke and partial; optional "return to pen after erasing" |
| 🪢 **Lasso & tools** | Move / recolour / copy / scale / delete, shapes, images, text boxes |
| 📄 **Real paper sizes** | A4 by default (A4 landscape, A5, Letter, custom mm); fourteen templates — ruled, grid, dotted, college, staff, tab, Cornell… |
| 🔍 **Zoom that remembers** | Pinch zoom anchored to your fingers; each notebook page reopens at the size and position you left it |
| 📥 **Exam papers** | Import PDF/PNG, write on top, smart dark mode keeps diagrams readable |
| 📤 **Export** | PDF/PNG at true page size (A4 = 595×842 pt) |
| 🗂️ **Organise** | Folders, search, subject tags, multi-select |
| 🔗 **Notion sync** | Upload finished notes as PDF straight into your Notion database, auto-matched by subject, tagged `ENote` |
| 🌙 **Dark mode** | Black paper, inverted ink, dark home previews — easy on the eyes at night |
| 💾 **Safe notes** | Auto-save, backup export/restore (`.yoganotes`), automatic backup before upgrades |
| 🩹 **Study tools** | Masking tape to hide answers (tap to reveal), hold-to-snap shapes, scratch-to-erase with anti-misfire checks |
| 🔋 **Weak-hardware first** | Background IO, power-saving mode, no polling, no wakelocks |

## Screenshots

| Home (dark) | Home (light) | Editor (A4) |
|---|---|---|
| ![Home dark](docs/screenshots/05-home-dark-preview.png) | ![Home light](docs/screenshots/06-home-light-preview.png) | ![Editor A4](docs/screenshots/06-editor-a4.png) |

| Stroke shape | Settings |
|---|---|
| ![Stroke shape](docs/screenshots/12-shape-compare.png) | ![Settings](docs/screenshots/03-settings-eraser-return.png) |

## YogaNotes vs most note apps

Most modern note apps are excellent — on modern hardware. The difference is the target device:

| | YogaNotes | Most note apps |
|---|---|---|
| APK size | ~200 KB | Often 50–150 MB |
| Tech | Pure Java, zero dependencies | Bundled engines / frameworks |
| Minimum Android | 6.0 | Often 8.0+ in current versions |
| Old stylus tablets | Built and tuned for them | Often lag on dense pages, or no longer install |
| Notion sync | ✅ Built in | Rare |
| Platforms | Android | Often cross-platform |
| Sync | Notion / offline | Various cloud services |

Choose a mainstream note app for cross-platform sync on modern devices. Choose YogaNotes when the device is old, the pen is good, and every megabyte and millisecond counts.

## Notion sync

Write a note, tap upload — YogaNotes exports a PDF and files it into your Notion database under the right subject with an `ENote` tag. It uses **your own** Notion internal integration, shared only with the one database you choose; the app can never see the rest of your workspace. Multi-select on the home screen uploads a whole batch at once.

### Step by step: get your Notion token (about 3 minutes)

> ⚠️ **Security first — read this before you start**
> - Your token is like a password. Never post it in GitHub Issues, screenshots, chat, or anywhere public. If it leaks, delete the integration in Notion immediately and create a new one.
> - **Share the integration with only ONE database** — your notes database. Do not share it with your whole workspace, and do not use a public/OAuth connection that grants access to everything. YogaNotes only ever needs that one database.
> - YogaNotes stores the token only in the app's private storage on your device. It is never sent anywhere except to Notion's API.

**Before you start:** you need a Notion database for your notes with these properties (names must match): `Name` (title), `Select` (select — the subject), `Tags` (multi-select), and `Files & media` (files). One row per note; YogaNotes attaches the PDF to `Files & media`, sets the subject in `Select`, and adds the `ENote` tag.

1. **Create the integration.** On a computer, open [notion.so/my-integrations](https://www.notion.so/my-integrations) and click **New integration**.
   <!-- 📸 Screenshot placeholder: docs/screenshots/notion-01-new-integration.png — the "New integration" button -->
2. **Name it** `YogaNotes`, choose your workspace, and set type to **Internal**. Click **Submit / Save**.
   <!-- 📸 Screenshot placeholder: docs/screenshots/notion-02-name-internal.png — name + Internal type -->
3. **Turn on the permissions.** In the integration's **Capabilities**, enable **Read content**, **Update content**, and **Insert content**. (Read-only is not enough — uploading needs Update + Insert.)
   <!-- 📸 Screenshot placeholder: docs/screenshots/notion-03-capabilities.png — Read/Update/Insert ticked -->
4. **Copy the secret.** Click **Show** next to **Internal Integration Secret** and copy it. It starts with `secret_` or `ntn_`. Keep it private — treat it like a password.
   <!-- 📸 Screenshot placeholder: docs/screenshots/notion-04-copy-secret.png — secret field, value blurred -->
5. **Share ONLY your notes database.** Open that one database in Notion → top-right **`...`** → **Connections** → **Connect to** → choose **YogaNotes** → **Confirm**.
   <!-- 📸 Screenshot placeholder: docs/screenshots/notion-05-connect-database.png — ... → Connections → YogaNotes -->
   ⚠️ Connect it to this database only. If you skip this step, YogaNotes will say it cannot find the database — that almost always means the database was not shared with the integration.
6. **Paste the token into YogaNotes.** In the app: **Settings → Notion** → paste the token → tap **Test connection**. You should see your subjects listed. If the test fails, check steps 3 and 5 first — missing Update/Insert permission and an unshared database are the two usual causes.
   <!-- 📸 Screenshot placeholder: docs/screenshots/notion-06-paste-token.png — Settings → Notion, token masked -->
7. **Upload your first note.** Write a note, then upload from the editor — or long-press on the home screen to multi-select several notes and upload them in one batch. YogaNotes matches the subject from the note's subject tag, folder, or name (e.g. `ICT`, `Chinese`, `Geography`, `Math`, `English` in the title), creates/updates the row, attaches the PDF, and adds the `ENote` tag. If the subject is ambiguous, the app asks you once and remembers your choice.

**Troubleshooting**

| Symptom | Likely cause | Fix |
|---|---|---|
| "Cannot find the database" | Database not shared with the integration | Redo step 5 on the correct database |
| Test fails / 401 / 403 | Wrong or incomplete token, or missing permissions | Re-copy the secret (step 4); enable Read + Update + Insert (step 3) |
| Upload fails on a large note | Notion free-plan file limit (5 MB) | YogaNotes compresses the whole PDF to under 5 MB automatically when syncing; normal export is never compressed |
| Wrong subject filed | Subject not detectable from name/tag/folder | Set the subject tag on the note in YogaNotes, then re-upload |

Official reference: [Notion — Create an integration](https://developers.notion.com/docs/create-a-notion-integration) · [Notion — Add connections to pages](https://www.notion.so/help/add-and-manage-connections-with-the-api)


## Roadmap

### Done

- [x] Search inside notes (per-page keywords + typed text; handwriting OCR not included)
- [x] More paper templates and custom templates
- [x] Page-level Notion re-sync
- [x] Translations (English, 繁體中文（香港）, 繁體中文（台灣）, 简体中文)
- [x] Masking tape / layers, hold-to-snap shapes, scratch-to-erase
- [x] Notion sync auto-compresses the whole PDF to 4.5–4.9 MB (normal export stays uncompressed)

### Future vision

Realistic next steps for a tiny, offline-first app — direction, not promised dates:

- [ ] Full UI translation (deep dialogs too, not just main screens)
- [ ] Notebook covers and colour labels on the home screen
- [ ] Page thumbnails with drag-to-reorder and duplicate page
- [ ] Two-page spread view for landscape tablets
- [ ] Audio notes attached to a page (record while writing, tap to replay)
- [ ] Handwriting-to-text via an optional external OCR service you choose (never bundled, never forced)
- [ ] Sync backup folder you pick (local folder / SD card / your own cloud folder)
- [ ] Stylus button shortcuts and palm-rejection tuning per device
- [ ] Exam mode: timer, page lock, and one-tap PDF hand-in to Notion

Ideas and bug reports are welcome in [Issues](https://github.com/bug-png/YogaNote/issues).

## FAQ

**Will updating delete my notes?**
No. Notes live in the app's private storage and survive overwrite upgrades; the app also makes an automatic backup before upgrading. Uninstalling without a backup does delete them — export a `.yoganotes` backup first.

**Does it work without Notion / offline?**
Yes, completely. Notion sync is optional and uses your own token.

**Why is the APK so small?**
Pure Java, no bundled engines or libraries, vector icons drawn in code. Small is a feature on old hardware.

**My pen has no pressure. Will it still work?**
Yes — strokes fall back to velocity-based width. Settings includes a pen-pressure test so you can see what your pen reports.

**Is this a fork of another note app?**
No. It is written from scratch; no other note app's code or assets are used. The stroke outline algorithm is a Java reimplementation inspired by [perfect-freehand](https://github.com/steveruizok/perfect-freehand) (MIT), and the UI follows familiar conventions from modern note apps.

## Build from source

Requirements: JDK 17 and Android SDK build-tools 34 + platform android-34.

```bash
export ANDROID_TOOLS=/path/to/tools   # containing jdk-17.../ and sdk/
./build.sh
```

This produces the APK, signed with a locally generated keystore (`app/debug.keystore`, created on first build — never commit it).

## Contributing

Bug reports, device reports ("works great on my Galaxy Note 10.1!") and pull requests are all welcome — see [CONTRIBUTING.md](CONTRIBUTING.md). Changelog: [CHANGELOG.md](CHANGELOG.md).

## Credits

- Stroke outline algorithm inspired by [perfect-freehand](https://github.com/steveruizok/perfect-freehand) (MIT, © Steve Ruiz)
- Interface inspired by [Saber](https://github.com/saber-notes/saber); no Saber code or assets are used
- Built with Muse (小喜), tested on a real first-generation Lenovo Yoga Book

## License

[MIT](LICENSE) — do what you like, keep the copyright notice.

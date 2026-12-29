<div align="center">

<img src="app/res/drawable/ic_logo_old.png" width="120" alt="YogaNotes logo">

# YogaNotes

**Write by hand. Send straight to Notion. Even on a 2016 tablet.**

YogaNotes is a tiny, offline-first handwriting app with built-in Notion sync — built for the first-generation Lenovo Yoga Book and every stylus tablet modern note apps left behind.

✨ **Notion direct** · 🪶 **~180 KB** · 📄 **True A4** · 🌙 **Smart-dark exam PDFs** · ✒️ **Real pressure** · 🔌 **Fully offline**

[![Latest release](https://img.shields.io/github/v/release/bug-png/YogaNote?label=latest&color=brightgreen)](https://github.com/bug-png/YogaNote/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/bug-png/YogaNote/total?color=blue)](https://github.com/bug-png/YogaNote/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-yellow.svg)](LICENSE)
[![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-3ddc84?logo=android&logoColor=white)](#download)
[![APK size](https://img.shields.io/badge/APK-~180KB-orange)](#download)
[![Pure Java](https://img.shields.io/badge/pure-Java%20%C2%B7%20zero%20dependencies-b07219)](#build-from-source)

[Download](#download) · [Features](#features) · [Why YogaNotes?](#why-yoganotes) · [Screenshots](#screenshots) · [FAQ](#faq) · [繁體中文](#繁體中文)

<img src="docs/screenshots/06-editor-a4.png" width="820" alt="YogaNotes editor with A4 paper">

</div>

---

## Why YogaNotes?

Modern handwriting apps assume modern hardware. On a 2016 Yoga Book — Atom CPU, 4 GB RAM, Android 7.1.1, an EMR pen in the keyboard deck — they lag, heat up, drain the battery, or simply refuse to install.

YogaNotes was written from scratch for exactly that machine:

- **~180 KB APK, pure Java, zero dependencies.** No Flutter engine, no web view, no bloat.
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
~180 KB pure Java, zero dependencies, Android 6.0+. Dense pages, background saving, vector ink at device resolution — no lag, no heat, no bloat on weak tablets.

### 📄 Real paper, real exams
True A4 by default (plus A5, Letter, custom mm), nine paper templates, PDF/PNG exam import with **smart dark mode** that keeps diagrams readable, and export at exact page size.

### ✒️ Pen feel that respects your pen
Per-pen pressure curves and mm-accurate widths, zoom that remembers where you left each page, and an eraser that can return to your pen automatically. Notes are auto-saved and backed up before every upgrade.

## Features

| | |
|---|---|
| ✒️ **Four pens** | Fountain pen, ballpoint, pencil, highlighter — each remembers its own width (in real mm) and colour |
| 🎚️ **Pressure** | EMR pressure curve per pen, adjustable response, built-in pen-pressure test in Settings |
| 🧽 **Eraser** | Whole-stroke and partial; optional "return to pen after erasing" |
| 🪢 **Lasso & tools** | Move / recolour / copy / scale / delete, shapes, images, text boxes |
| 📄 **Real paper sizes** | A4 by default (A4 landscape, A5, Letter, custom mm); nine templates — ruled, grid, dotted, college, staff, tab, Cornell… |
| 🔍 **Zoom that remembers** | Pinch zoom anchored to your fingers; each notebook page reopens at the size and position you left it |
| 📥 **Exam papers** | Import PDF/PNG, write on top, smart dark mode keeps diagrams readable |
| 📤 **Export** | PDF/PNG at true page size (A4 = 595×842 pt) |
| 🗂️ **Organise** | Folders, search, subject tags, multi-select |
| 🔗 **Notion sync** | Upload finished notes as PDF straight into your Notion database, auto-matched by subject, tagged `ENote` |
| 🌙 **Dark mode** | Black paper, inverted ink, dark home previews — easy on the eyes at night |
| 💾 **Safe notes** | Auto-save, backup export/restore (`.yoganotes`), automatic backup before upgrades |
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
| APK size | ~180 KB | Often 50–150 MB |
| Tech | Pure Java, zero dependencies | Bundled engines / frameworks |
| Minimum Android | 6.0 | Often 8.0+ in current versions |
| Old stylus tablets | Built and tuned for them | Often lag on dense pages, or no longer install |
| Notion sync | ✅ Built in | Rare |
| Platforms | Android | Often cross-platform |
| Sync | Notion / offline | Various cloud services |

Choose a mainstream note app for cross-platform sync on modern devices. Choose YogaNotes when the device is old, the pen is good, and every megabyte and millisecond counts.

## Notion sync

Write a note, tap upload — YogaNotes exports a PDF and files it into your Notion database under the right subject with an `ENote` tag. It uses **your own** Notion internal integration, shared only with the one database you choose; the app can never see the rest of your workspace. Multi-select on the home screen uploads a whole batch at once.

## Roadmap

- [ ] Handwriting recognition / search inside notes
- [ ] More paper templates and custom templates
- [ ] Page-level Notion re-sync
- [ ] F-Droid listing
- [ ] Translations

Ideas and bug reports are welcome in [Issues](https://github.com/bug-png/YogaNote/issues).

## FAQ

**Will updating delete my notes?**
No. Notes live in the app's private storage and survive overwrite upgrades; the app also makes an automatic backup before upgrading. Uninstalling without a backup does delete them — export a `.yoganotes` backup first.

**Does it work without Notion / offline?**
Yes, completely. Notion sync is optional and uses your own token.

**Why is the APK so small?**
Pure Java, no bundled engines or libraries, hand-drawn vector icons. Small is a feature on old hardware.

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
- Interface follows familiar conventions from modern open-source note apps; no other app's code or assets are used
- Built with 小喜, tested on a real first-generation Lenovo Yoga Book

## Licence

[MIT](LICENSE) — do what you like, keep the copyright notice.

---

## 繁體中文

<div align="center">

**手寫完，直接入 Notion。2016 年嘅平板都行得順。**

YogaNotes 係細小、離線優先、內置 Notion 同步嘅手寫筆記 app——為第一代 Lenovo Yoga Book 而整，俾所有俾現代筆記 app 遺棄、但支筆仲好好用嘅平板。

✨ **Notion 直傳** · 🪶 **約 180KB** · 📄 **真 A4** · 🌙 **試卷智能深色** · ✒️ **真壓感** · 🔌 **完全離線**

[⬇ 下載最新 APK](https://github.com/bug-png/YogaNote/releases/latest) · [全部版本](https://github.com/bug-png/YogaNote/releases)

</div>

### 點解要 YogaNotes？

現代筆記 app 假設你用緊現代硬件。喺 2016 年嘅 Yoga Book（Atom CPU、4GB RAM、Android 7.1.1、鍵盤位 EMR 筆）上面，佢哋唔係 lag、發熱、耗電，就係根本裝唔到。

YogaNotes 由零寫起，專為呢部機而做：

- **APK 約 180KB，純 Java，零依賴。** 冇 Flutter 引擎，冇 web view，冇臃腫。
- **寫滿成頁都順。** 增量渲染、背景儲存、筆跡用裝置解像度向量直畫，放大唔矇。
- **真筆感。** 壓感筆跡用 perfect-freehand 式輪廓算法，喺真機上面調校。
- **你嘅筆記，你嘅雲。** 可選 Notion 同步去你自己嘅 database；唔用就完全離線。

### 賣點

**🔗 Notion 內置，唔係外掛。** 寫完撳上傳就得：PDF 直接入你自己嘅 Notion database，自動對科目、加 `ENote` tag，主頁多選一次過上傳成批。Integration 只分享俾你揀嗰個 database，app 睇唔到你其他嘢。唔用 Notion 就完全離線。

**🪶 細小，舊機都順。** 約 180KB 純 Java、零依賴、Android 6.0 起。寫滿成頁、背景儲存、向量筆跡，弱平板都唔 lag 唔熱。

**📄 真紙張、真試卷。** 預設真 A4（另有 A5、Letter、自訂 mm）、九種底紙、匯入 PDF/PNG 試卷加智能深色保留圖表、匯出跟真尺寸。

**✒️ 尊重支筆。** 每支筆獨立壓感同 mm 粗幼、放大位置記得住、擦完自動返筆、自動儲存加升級前備份。

### 功能

| | |
|---|---|
| ✒️ **四支筆** | 鋼筆、原子筆、鉛筆、螢光筆，各自記住粗幼（真 mm）同顏色 |
| 🎚️ **壓感** | 每支筆獨立壓感曲線，設定有筆壓測試 |
| 🧽 **橡皮** | 整筆／局部，可揀「擦完自動返筆」 |
| 🪢 **套索** | 搬／改色／複製／縮放／刪除，加圖形、圖片、文字框 |
| 📄 **真紙張尺寸** | 預設 A4（另有 A4 橫向、A5、Letter、自訂 mm）；九種底紙 |
| 🔍 **記住放大** | 雙指縮放跟中點；每本每頁再入返去返之前大細同位置 |
| 📥 **試卷** | 匯入 PDF/PNG 喺上面寫，智能深色保留圖表顏色 |
| 📤 **匯出** | PDF/PNG 跟真頁面尺寸（A4 = 595×842 pt） |
| 🗂️ **整理** | 資料夾、搜尋、科目標籤、多選 |
| 🔗 **Notion 同步** | 寫完直接上傳 PDF 去你 Notion database 對應科目，自動加 `ENote` tag；只存取你分享嗰個 database |
| 🌙 **深色模式** | 黑紙白墨，主頁預覽都跟深色 |
| 💾 **筆記安全** | 自動儲存、備份匯出／還原、升級前自動備份 |
| 🔋 **弱硬件優先** | 背景 IO、省電模式、冇輪詢冇 wakelock |

### 安裝

**[⬇ 下載最新 APK](https://github.com/bug-png/YogaNote/releases/latest)**——v1.0 起每一版都保留喺 [Releases](https://github.com/bug-png/YogaNote/releases)。

1. 喺 Releases 下載 `YogaNotes-vX.Y.apk`。
2. 安裝（系統問就允許不明來源）。
3. 覆蓋升級保留全部筆記；app 內 **設定 → 檢查更新** 都得，更新完會自動刪更新檔。

需要 **Android 6.0 以上**，建議用手寫筆，手指都得。

### 截圖

| 主頁（深色） | 主頁（淺色） | 編輯器（A4） |
|---|---|---|
| ![主頁深色](docs/screenshots/05-home-dark-preview.png) | ![主頁淺色](docs/screenshots/06-home-light-preview.png) | ![編輯器 A4](docs/screenshots/06-editor-a4.png) |

| 筆跡形狀 | 設定 |
|---|---|
| ![筆跡形狀](docs/screenshots/12-shape-compare.png) | ![設定](docs/screenshots/03-settings-eraser-return.png) |

### 同大部份筆記 app 比較

大部份現代筆記 app 喺現代硬件上面都好好用，分別在於目標裝置：YogaNotes 約 180KB、純 Java、Android 6.0 起、專為舊手寫平板調校、有 Notion 同步；大部份筆記 app 跨平台、同步選擇多，但體積往往 50–150MB，新版多數要 Android 8 以上，舊機寫滿成頁容易 lag。現代裝置跨平台揀主流 app；舊機好筆揀 YogaNotes。

### Notion 同步

寫完撳上傳，YogaNotes 匯出 PDF 入你 Notion database 對應科目，加 `ENote` tag。用你自己嘅 Notion internal integration，只分享俾你揀嗰個 database，app 永遠睇唔到你其他 workspace。主頁多選一次過上傳成批。

### 路線圖

- [ ] 手寫辨識／筆記內搜尋
- [ ] 更多底紙同自訂底紙
- [ ] 逐頁 Notion 重新同步
- [ ] F-Droid 上架
- [ ] 翻譯

意見同 bug 歡迎去 [Issues](https://github.com/bug-png/YogaNote/issues)。

### 常見問題

**更新會唔會唔見筆記？** 唔會，覆蓋升級保留，升級前仲有自動備份。解除安裝就冇，記得先匯出備份。

**唔用 Notion 得唔得？** 得，完全離線用到，Notion 只係可選。

**點解 APK 咁細？** 純 Java，冇內置引擎同函式庫，圖示向量手畫。舊硬件上面，細就係功能。

**支筆冇壓感得唔得？** 得，粗幼改跟速度。設定有筆壓測試，睇到支筆實際俾咩數值。

**係唔係其他筆記 app 嘅 fork？** 唔係，由零寫起，冇用其他筆記 app 任何 code 或圖檔。筆跡算法參考 perfect-freehand（MIT），介面跟現代筆記 app 嘅熟悉慣例。

### 編譯

需要 JDK 17 同 Android SDK build-tools 34：

```bash
export ANDROID_TOOLS=/path/to/tools   # 入面有 jdk-17.../ 同 sdk/
./build.sh
```

產出 APK，用本機生成嘅 keystore 簽名（`app/debug.keystore`，第一次編譯自動建立，唔好 commit）。

### 貢獻

Bug 報告、裝置報告（「我部 Galaxy Note 10.1 行得好好！」）同 pull request 都歡迎，見 [CONTRIBUTING.md](CONTRIBUTING.md)。更新紀錄：[CHANGELOG.md](CHANGELOG.md)。

### 致謝

- 筆跡輪廓算法參考 [perfect-freehand](https://github.com/steveruizok/perfect-freehand)（MIT，© Steve Ruiz）
- 介面跟現代開源筆記 app 嘅熟悉慣例；冇用其他 app 任何 code 或圖檔
- 同小喜一齊整，喺真第一代 Lenovo Yoga Book 上面測試

### 授權

[MIT](LICENSE)——任用，保留版權聲明就得。

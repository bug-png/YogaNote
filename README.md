# YogaNotes

A lightweight handwriting notes app for old Android tablets with a stylus — built for the first-generation Lenovo Yoga Book (Android 7.1.1, Create Pad EMR pen), where modern note apps lag or no longer install.

Pure Java, no dependencies, ~150 KB APK. Runs on Android 6.0+ (minSdk 23).

[繁體中文](#繁體中文)

## Screenshots

| Home (dark) | Home (light) | Editor (A4) |
|---|---|---|
| ![Home dark](docs/screenshots/05-home-dark-preview.png) | ![Home light](docs/screenshots/06-home-light-preview.png) | ![Editor A4](docs/screenshots/06-editor-a4.png) |

![Stroke shape](docs/screenshots/12-shape-compare.png)
![Settings](docs/screenshots/03-settings-eraser-return.png)

## Features

- Fountain pen, ballpoint, pencil and highlighter, each remembering its own width (in mm) and colour; pressure-sensitive strokes using a perfect-freehand-style outline algorithm
- Eraser (whole-stroke and partial) with optional "return to pen after erasing"
- Lasso (move / recolour / copy / scale / delete), shapes, images, text boxes
- A4 by default (also A4 landscape, A5, Letter, custom mm); nine paper templates (blank, ruled, grid, dotted, college, staff, guitar tab, Cornell…)
- PDF/PNG exam-paper import with smart dark mode (keeps diagram colours readable); PDF/PNG export at true page size
- Folders, search, subject tags, multi-select batch upload
- Notion sync: upload finished notes as PDF to your own Notion database row, auto-matched by subject, tagged `ENote` (bring your own internal integration token; only the database you share is accessible)
- In-app update checker (point it at your own `version.json`)
- Backup export/restore (`.yoganotes`), auto-backup before upgrades
- Dark mode with black paper and inverted ink, like Saber
- Optimised for weak hardware: incremental rendering, background saving, power-saving mode, dense pages stay smooth

## Install

Download the APK from Releases and install it (allow "install from unknown sources" if asked). Upgrading over an existing install keeps your notes.

In-app updates: Settings → Check for updates. The update source is a `version.json` URL you can change.

## Build

Requirements: JDK 17 and Android SDK build-tools 34 + platform android-34.

```bash
export ANDROID_TOOLS=/path/to/tools   # containing jdk-17.../ and sdk/
./build.sh
```

This produces `YogaNotes-v4.4.apk`, signed with a locally generated debug keystore (`app/debug.keystore`, created on first build — never commit it).

## Licence

MIT — see [LICENSE](LICENSE).

Stroke outline algorithm is a Java reimplementation inspired by [perfect-freehand](https://github.com/steveruizok/perfect-freehand) (MIT, © Steve Ruiz). UI layout is inspired by [Saber](https://github.com/saber-notes/saber); no Saber code or assets are used.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Changelog: [CHANGELOG.md](CHANGELOG.md).

---

## 繁體中文

YogaNotes 係為舊 Android 平板加手寫筆而整嘅輕量筆記 app，最初為第一代 Lenovo Yoga Book（Android 7.1.1、Create Pad EMR 筆）而做——嗰部機裝唔到或者行唔順現代筆記 app。

純 Java、零依賴、APK 約 150KB，Android 6.0 以上就得。

### 功能

- 鋼筆、原子筆、鉛筆、螢光筆，各自記住粗幼（mm）同顏色；壓感筆跡用 perfect-freehand 式輪廓算法
- 橡皮（整筆／局部），可揀「擦完自動返筆」
- 套索（搬／改色／複製／縮放／刪除）、圖形、圖片、文字框
- 預設 A4（另有 A4 橫向、A5、Letter、自訂 mm）；九種底紙
- 匯入 PDF/PNG 試卷，智能深色模式保留圖表顏色；匯出 PDF/PNG 跟返真頁面尺寸
- 資料夾、搜尋、科目標籤、多選批量上傳
- Notion 同步：寫完筆記直接上傳 PDF 去你自己 Notion database 對應科目，自動加 `ENote` tag（用你自己嘅 internal integration token，只存取你分享嗰個 database）
- App 內更新檢查（可自訂 `version.json` 地址）
- 備份匯出／還原，升級前自動備份
- 深色模式黑紙白墨，跟 Saber 咁
- 為弱硬件優化：增量渲染、背景儲存、省電模式，密密麻麻寫滿都唔卡

### 安裝

去 Releases 下載 APK 安裝（系統問就允許不明來源）。覆蓋升級會保留筆記。

### 編譯

需要 JDK 17 同 Android SDK build-tools 34：

```bash
export ANDROID_TOOLS=/path/to/tools
./build.sh
```

### 授權

MIT，見 [LICENSE](LICENSE)。筆跡算法參考 perfect-freehand（MIT）；介面受 Saber 啟發，冇用佢嘅 code 或者圖檔。

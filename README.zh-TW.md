[English](README.md) · [繁體中文（香港）](README.zh-HK.md) · [繁體中文（台灣）](README.zh-TW.md) · [简体中文](README.zh-CN.md)

<div align="center">

<img src="app/res/drawable/ic_logo_old.png" width="120" alt="YogaNotes logo">

# YogaNotes

**手寫完，直接送進 Notion。2016 年的平板也跑得順。**

YogaNotes 是小巧、離線優先、內建 Notion 同步的手寫筆記 app——為第一代 Lenovo Yoga Book 而做，給所有被現代筆記 app 遺棄、但筆還很好用的平板。

✨ **Notion 直傳** · 🪶 **約 200KB** · 📄 **真 A4** · 🌙 **考卷智慧深色** · ✒️ **真壓感** · 🔌 **完全離線**

[![最新版本](https://img.shields.io/github/v/release/bug-png/YogaNote?label=latest&color=brightgreen)](https://github.com/bug-png/YogaNote/releases/latest)
[![下載數](https://img.shields.io/github/downloads/bug-png/YogaNote/total?color=blue)](https://github.com/bug-png/YogaNote/releases)
[![授權: MIT](https://img.shields.io/badge/license-MIT-yellow.svg)](LICENSE)
[![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-3ddc84?logo=android&logoColor=white)](#安裝)
[![APK 大小](https://img.shields.io/badge/APK-~200KB-orange)](#安裝)
[![純 Java](https://img.shields.io/badge/pure-Java%20%C2%B7%20zero%20dependencies-b07219)](#編譯)

[安裝](#安裝) · [功能](#功能) · [為什麼要-yoganotes](#為什麼要-yoganotes) · [截圖](#截圖) · [常見問題](#常見問題) · [English](README.md) · [繁體中文（香港）](README.zh-HK.md) · [简体中文](README.zh-CN.md)

<img src="docs/screenshots/06-editor-a4.png" width="820" alt="YogaNotes A4 編輯器">

</div>

---

## 為什麼要 YogaNotes？

現代筆記 app 假設你用的是現代硬體。在 2016 年的 Yoga Book（Atom CPU、4GB RAM、Android 7.1.1、鍵盤區 EMR 筆）上，它們不是 lag、發熱、耗電，就是根本裝不起來。

YogaNotes 從零寫起，專為這台機器而做：

- **APK 約 200KB，純 Java，零依賴。** 沒有 Flutter 引擎，沒有 web view，沒有臃腫。
- **寫滿整頁也順。** 增量渲染、背景儲存、筆跡以裝置解析度向量直繪，放大不糊。
- **真筆感。** 壓感筆跡使用 perfect-freehand 式輪廓演算法，在真機上調校。
- **你的筆記，你的雲端。** 可選 Notion 同步到你自己的 database；不用就完全離線。

## 安裝

**[⬇ 下載最新 APK](https://github.com/bug-png/YogaNote/releases/latest)**——v1.0 起每一版都保留在 [Releases](https://github.com/bug-png/YogaNote/releases)。

1. 在 Releases 下載 `YogaNotes-vX.Y.apk`。
2. 安裝（系統詢問時允許不明來源）。
3. 覆蓋升級保留全部筆記；app 內 **設定 → 檢查更新** 也可以，更新完會自動刪除更新檔。

需要 **Android 6.0 以上**，建議使用手寫筆，手指也可以。

## 賣點

**🔗 Notion 內建，不是外掛。** 寫完按上傳就好：PDF 直接進你自己的 Notion database，自動對科目、加 `ENote` tag，主頁多選一次上傳整批。Integration 只分享給你選的那個 database，app 看不到你其他東西。不用 Notion 就完全離線。

**🪶 小巧，舊機也順。** 約 200KB 純 Java、零依賴、Android 6.0 起。寫滿整頁、背景儲存、向量筆跡，弱平板也不 lag 不熱。

**📄 真紙張、真考卷。** 預設真 A4（另有 A5、Letter、自訂 mm）、14 種底紙、匯入 PDF/PNG 考卷加智慧深色保留圖表、匯出跟真尺寸。

**✒️ 尊重你的筆。** 每支筆獨立壓感與 mm 粗細、放大位置記得住、擦完自動回筆、自動儲存加升級前備份。

## 功能

| | |
|---|---|
| ✒️ **四支筆** | 鋼筆、原子筆、鉛筆、螢光筆，各自記住粗細（真 mm）與顏色 |
| 🎚️ **壓感** | 每支筆獨立壓感曲線，設定有筆壓測試 |
| 🧽 **橡皮擦** | 整筆／局部，可選「擦完自動回筆」 |
| 🪢 **套索** | 移動／改色／複製／縮放／刪除，加圖形、圖片、文字框 |
| 📄 **真紙張尺寸** | 預設 A4（另有 A4 橫向、A5、Letter、自訂 mm）；14 種底紙 |
| 🔍 **記住放大** | 雙指縮放跟中點；每本每頁再進來回到之前的大小與位置 |
| 📥 **考卷** | 匯入 PDF/PNG 在上面寫，智慧深色保留圖表顏色 |
| 📤 **匯出** | PDF/PNG 跟真頁面尺寸（A4 = 595×842 pt） |
| 🗂️ **整理** | 資料夾、搜尋、科目標籤、多選 |
| 🔗 **Notion 同步** | 寫完直接上傳 PDF 到你的 Notion database 對應科目，自動加 `ENote` tag；只存取你分享的那個 database |
| 🌙 **深色模式** | 黑紙白墨，主頁預覽也跟深色 |
| 💾 **筆記安全** | 自動儲存、備份匯出／還原、升級前自動備份 |
| 🩹 **複習工具** | 遮答案膠帶（點一下顯示）、停筆變形、劃線擦除（防誤判） |
| 🔋 **弱硬體優先** | 背景 IO、省電模式、沒有輪詢沒有 wakelock |

## 截圖

| 主頁（深色） | 主頁（淺色） | 編輯器（A4） |
|---|---|---|
| ![主頁深色](docs/screenshots/05-home-dark-preview.png) | ![主頁淺色](docs/screenshots/06-home-light-preview.png) | ![編輯器 A4](docs/screenshots/06-editor-a4.png) |

| 筆跡形狀 | 設定 |
|---|---|
| ![筆跡形狀](docs/screenshots/12-shape-compare.png) | ![設定](docs/screenshots/03-settings-eraser-return.png) |

## 與大多數筆記 app 比較

大多數現代筆記 app 在現代硬體上都很好用，差別在於目標裝置：

| | YogaNotes | 大多數筆記 app |
|---|---|---|
| APK 大小 | 約 200KB | 往往 50–150MB |
| 技術 | 純 Java，零依賴 | 內建引擎／框架 |
| 最低 Android | 6.0 | 新版往往 8.0 以上 |
| 舊手寫平板 | 專為它們而做與調校 | 寫滿整頁容易 lag，或者裝不起來 |
| Notion 同步 | ✅ 內建 | 罕見 |
| 平台 | Android | 往往跨平台 |
| 同步 | Notion／離線 | 各種雲端服務 |

現代裝置要跨平台同步，選主流筆記 app；裝置舊、筆好、每一 MB 與每一毫秒都重要，選 YogaNotes。

## Notion 同步

寫完按上傳，YogaNotes 匯出 PDF 進你的 Notion database 對應科目，加 `ENote` tag。使用你自己的 Notion internal integration，只分享給你選的那個 database，app 永遠看不到你其他 workspace。主頁多選一次上傳整批。

### 手把手教學：取得 Notion token（約 3 分鐘）

> ⚠️ **安全警告——開始之前看清楚**
> - Token 等於密碼。不要貼到 GitHub Issues、截圖、聊天或任何公開地方。萬一外洩，立刻在 Notion 刪除該 integration，再重新建立。
> - **只分享給一個 database**——你放筆記的那個。不要分享整個 workspace，不要用給全部權限的公開／OAuth 連接。YogaNotes 只需要那一個 database。
> - YogaNotes 只會把 token 存在裝置裡 app 私有儲存，除了 Notion API 之外不會傳到任何地方。

**開始之前：** 你需要一個放筆記的 Notion database，欄位名稱要完全符合：`Name`（標題）、`Select`（select，科目）、`Tags`（multi-select）、`Files & media`（files）。一本筆記一行；YogaNotes 會把 PDF 放進 `Files & media`、科目放進 `Select`、再加 `ENote` tag。

1. **建立 integration。** 用電腦開啟 [notion.so/my-integrations](https://www.notion.so/my-integrations)，按 **New integration**。
   <!-- 📸 截圖預留位：docs/screenshots/notion-01-new-integration.png ——「New integration」按鈕 -->
2. **命名**為 `YogaNotes`，選你的 workspace，類型選 **Internal**，按 **Submit / Save**。
   <!-- 📸 截圖預留位：docs/screenshots/notion-02-name-internal.png —— 名稱加 Internal 類型 -->
3. **開啟權限。** 在 integration 的 **Capabilities** 裡，開啟 **Read content**、**Update content**、**Insert content** 三項。（只有 Read 不夠——上傳需要 Update 加 Insert。）
   <!-- 📸 截圖預留位：docs/screenshots/notion-03-capabilities.png —— Read/Update/Insert 三格全勾 -->
4. **複製 secret。** 按 **Internal Integration Secret** 旁邊的 **Show**，複製它。開頭是 `secret_` 或 `ntn_`。當密碼保管，不要給人看。
   <!-- 📸 截圖預留位：docs/screenshots/notion-04-copy-secret.png —— secret 欄位，數值要打馬賽克 -->
5. **只分享你筆記的那個 database。** 在 Notion 開啟該 database → 右上角 **`...`** → **Connections** → **Connect to** → 選 **YogaNotes** → **Confirm**。
   <!-- 📸 截圖預留位：docs/screenshots/notion-05-connect-database.png —— ... → Connections → YogaNotes -->
   ⚠️ 只連這一個 database。跳過這步，YogaNotes 會說找不到 database——多半是還沒分享給 integration。
6. **把 token 貼進 YogaNotes。** 在 app 裡：**設定 → Notion** → 貼上 token → 按 **測試連接**。看到你的科目列出來就成功。測試失敗，先查第 3 步與第 5 步——缺 Update/Insert 權限與未分享 database 是最常見兩個原因。
   <!-- 📸 截圖預留位：docs/screenshots/notion-06-paste-token.png —— 設定 → Notion，token 打馬賽克 -->
7. **上傳第一本筆記。** 寫完筆記在編輯器上傳，或在主頁長按多選幾本一次上傳。YogaNotes 會由筆記的科目 tag、資料夾或名稱（例如標題有 `ICT`、`Chinese`、`Geography`、`Math`、`English`）自動對科目，建立／更新該行、附上 PDF、加 `ENote` tag。科目不確定時，app 會問你一次，之後記住你的選擇。

**出問題怎麼辦**

| 症狀 | 多半原因 | 怎麼修 |
|---|---|---|
| 「找不到 database」 | 未將 database 分享給 integration | 在正確的 database 重做第 5 步 |
| 測試失敗／401／403 | Token 貼錯／不完整，或缺權限 | 重新複製 secret（第 4 步）；開啟 Read + Update + Insert（第 3 步） |
| 大筆記上傳失敗 | Notion 免費版檔案上限（5MB） | 同步時 YogaNotes 會自動把整份 PDF 壓到 5MB 以下；一般匯出不會壓縮 |
| 進錯科目 | 由名稱／tag／資料夾分不出科目 | 在 YogaNotes 給筆記設定科目 tag，再重新上傳 |

官方參考：[Notion — Create an integration](https://developers.notion.com/docs/create-a-notion-integration) · [Notion — Add connections to pages](https://www.notion.so/help/add-and-manage-connections-with-the-api)


## 路線圖

### 已完成

- [x] 筆記內搜尋（每頁關鍵字＋打字內容；不含手寫 OCR）
- [x] 更多底紙與自訂底紙
- [x] 逐頁 Notion 重新同步
- [x] 翻譯（英文、繁體中文（香港）、繁體中文（台灣）、简体中文）
- [x] 遮答案膠帶／圖層、停筆變形、劃線擦除
- [x] 同步 Notion 自動把整份 PDF 壓到 4.5–4.9MB（一般匯出不壓縮）

### 未來願景

小巧、離線優先 app 的現實下一步——方向，不是承諾日期：

- [ ] 完整介面翻譯（深層對話框也譯，不只主畫面）
- [ ] 主頁筆記封面與顏色標籤
- [ ] 頁面縮圖拖放排序、複製頁面
- [ ] 橫向平板雙頁並排檢視
- [ ] 頁面錄音筆記（邊寫邊錄，點按重播）
- [ ] 手寫轉文字，經你自己選的外部 OCR 服務（不內建、不強迫）
- [ ] 自選備份資料夾同步（本機／SD 卡／你自己的雲端資料夾）
- [ ] 筆身按鍵快捷與逐機手掌防誤觸調校
- [ ] 考試模式：計時、鎖頁、一鍵 PDF 交到 Notion

意見與 bug 歡迎到 [Issues](https://github.com/bug-png/YogaNote/issues)。

## 常見問題

**更新會不會不見筆記？** 不會，覆蓋升級保留，升級前還有自動備份。移除安裝就沒了，記得先匯出備份。

**不用 Notion 可以嗎？** 可以，完全離線可用，Notion 只是可選。

**為什麼 APK 這麼小？** 純 Java，沒有內建引擎與函式庫，圖示向量手繪。舊硬體上，小就是功能。

**筆沒有壓感可以嗎？** 可以，粗細改跟速度。設定有筆壓測試，看得到筆實際給什麼數值。

**是其他筆記 app 的 fork 嗎？** 不是，從零寫起，沒有使用其他筆記 app 任何 code 或圖檔。筆跡演算法參考 perfect-freehand（MIT），介面跟現代筆記 app 的熟悉慣例。

## 編譯

需要 JDK 17 與 Android SDK build-tools 34：

```bash
export ANDROID_TOOLS=/path/to/tools   # 裡面有 jdk-17.../ 與 sdk/
./build.sh
```

產出 APK，用本機產生的 keystore 簽名（`app/debug.keystore`，第一次編譯自動建立，不要 commit）。

## 貢獻

Bug 報告、裝置報告（「我的 Galaxy Note 10.1 跑得很好！」）與 pull request 都歡迎，見 [CONTRIBUTING.md](CONTRIBUTING.md)。更新紀錄：[CHANGELOG.md](CHANGELOG.md)。

## 致謝

- 筆跡輪廓演算法參考 [perfect-freehand](https://github.com/steveruizok/perfect-freehand)（MIT，© Steve Ruiz）
- 介面受 [Saber](https://github.com/saber-notes/saber) 啟發，沒有使用 Saber 任何 code 或圖檔
- 與 Muse（小喜）一起做，在真第一代 Lenovo Yoga Book 上測試

## 授權

[MIT](LICENSE)——可以自由使用，保留版權聲明就好。

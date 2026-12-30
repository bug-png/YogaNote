[English](README.md) · [繁體中文（香港）](README.zh-HK.md) · [繁體中文（台灣）](README.zh-TW.md) · [简体中文](README.zh-CN.md)

<div align="center">

<img src="app/res/drawable/ic_logo_old.png" width="120" alt="YogaNotes logo">

# YogaNotes

**手寫完，直接入 Notion。2016 年嘅平板都行得順。**

YogaNotes 係細小、離線優先、內置 Notion 同步嘅手寫筆記 app——為第一代 Lenovo Yoga Book 而整，俾所有俾現代筆記 app 遺棄、但支筆仲好好用嘅平板。

✨ **Notion 直傳** · 🪶 **約 200KB** · 📄 **真 A4** · 🌙 **試卷智能深色** · ✒️ **真壓感** · 🔌 **完全離線**

[![最新版本](https://img.shields.io/github/v/release/bug-png/YogaNote?label=latest&color=brightgreen)](https://github.com/bug-png/YogaNote/releases/latest)
[![下載數](https://img.shields.io/github/downloads/bug-png/YogaNote/total?color=blue)](https://github.com/bug-png/YogaNote/releases)
[![授權: MIT](https://img.shields.io/badge/license-MIT-yellow.svg)](LICENSE)
[![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-3ddc84?logo=android&logoColor=white)](#安裝)
[![APK 大細](https://img.shields.io/badge/APK-~200KB-orange)](#安裝)
[![純 Java](https://img.shields.io/badge/pure-Java%20%C2%B7%20zero%20dependencies-b07219)](#編譯)

[安裝](#安裝) · [功能](#功能) · [點解要-yoganotes](#點解要-yoganotes) · [截圖](#截圖) · [常見問題](#常見問題) · [English](README.md) · [繁體中文（台灣）](README.zh-TW.md) · [简体中文](README.zh-CN.md)

<img src="docs/screenshots/06-editor-a4.png" width="820" alt="YogaNotes A4 編輯器">

</div>

---

## 點解要 YogaNotes？

現代筆記 app 假設你用緊現代硬件。喺 2016 年嘅 Yoga Book（Atom CPU、4GB RAM、Android 7.1.1、鍵盤位 EMR 筆）上面，佢哋唔係 lag、發熱、耗電，就係根本裝唔到。

YogaNotes 由零寫起，專為呢部機而做：

- **APK 約 200KB，純 Java，零依賴。** 冇 Flutter 引擎，冇 web view，冇臃腫。
- **寫滿成頁都順。** 增量渲染、背景儲存、筆跡用裝置解像度向量直畫，放大唔矇。
- **真筆感。** 壓感筆跡用 perfect-freehand 式輪廓算法，喺真機上面調校。
- **你嘅筆記，你嘅雲。** 可選 Notion 同步去你自己嘅 database；唔用就完全離線。

## 安裝

**[⬇ 下載最新 APK](https://github.com/bug-png/YogaNote/releases/latest)**——v1.0 起每一版都保留喺 [Releases](https://github.com/bug-png/YogaNote/releases)。

1. 喺 Releases 下載 `YogaNotes-vX.Y.apk`。
2. 安裝（系統問就允許不明來源）。
3. 覆蓋升級保留全部筆記；app 內 **設定 → 檢查更新** 都得，更新完會自動刪更新檔。

需要 **Android 6.0 以上**，建議用手寫筆，手指都得。

## 賣點

**🔗 Notion 內置，唔係外掛。** 寫完撳上傳就得：PDF 直接入你自己嘅 Notion database，自動對科目、加 `ENote` tag，主頁多選一次過上傳成批。Integration 只分享俾你揀嗰個 database，app 睇唔到你其他嘢。唔用 Notion 就完全離線。

**🪶 細小，舊機都順。** 約 200KB 純 Java、零依賴、Android 6.0 起。寫滿成頁、背景儲存、向量筆跡，弱平板都唔 lag 唔熱。

**📄 真紙張、真試卷。** 預設真 A4（另有 A5、Letter、自訂 mm）、14 種底紙、匯入 PDF/PNG 試卷加智能深色保留圖表、匯出跟真尺寸。

**✒️ 尊重支筆。** 每支筆獨立壓感同 mm 粗幼、放大位置記得住、擦完自動返筆、自動儲存加升級前備份。

## 功能

| | |
|---|---|
| ✒️ **四支筆** | 鋼筆、原子筆、鉛筆、螢光筆，各自記住粗幼（真 mm）同顏色 |
| 🎚️ **壓感** | 每支筆獨立壓感曲線，設定有筆壓測試 |
| 🧽 **擦膠** | 整筆／局部，可揀「擦完自動返筆」 |
| 🪢 **套索** | 搬／改色／複製／縮放／刪除，加圖形、圖片、文字框 |
| 📄 **真紙張尺寸** | 預設 A4（另有 A4 橫向、A5、Letter、自訂 mm）；14 種底紙 |
| 🔍 **記住放大** | 雙指縮放跟中點；每本每頁再入返，會去返之前嘅大細同位置 |
| 📥 **試卷** | 匯入 PDF/PNG 喺上面寫，智能深色保留圖表顏色 |
| 📤 **匯出** | PDF/PNG 跟真頁面尺寸（A4 = 595×842 pt） |
| 🗂️ **整理** | 資料夾、搜尋、科目標籤、多選 |
| 🔗 **Notion 同步** | 寫完直接上傳 PDF 去你 Notion database 對應科目，自動加 `ENote` tag；只存取你分享嗰個 database |
| 🌙 **深色模式** | 黑紙白墨，主頁預覽都跟深色 |
| 💾 **筆記安全** | 自動儲存、備份匯出／還原、升級前自動備份 |
| 🩹 **溫習工具** | 遮答案膠紙（撳一下顯示）、停筆變形、劃線擦除（防誤判） |
| 🔋 **弱硬件優先** | 背景 IO、省電模式、冇輪詢冇 wakelock |

## 截圖

| 主頁（深色） | 主頁（淺色） | 編輯器（A4） |
|---|---|---|
| ![主頁深色](docs/screenshots/05-home-dark-preview.png) | ![主頁淺色](docs/screenshots/06-home-light-preview.png) | ![編輯器 A4](docs/screenshots/06-editor-a4.png) |

| 筆跡形狀 | 設定 |
|---|---|
| ![筆跡形狀](docs/screenshots/12-shape-compare.png) | ![設定](docs/screenshots/03-settings-eraser-return.png) |

## 同大部份筆記 app 比較

大部份現代筆記 app 喺現代硬件上面都好好用，分別在於目標裝置：

| | YogaNotes | 大部份筆記 app |
|---|---|---|
| APK 大細 | 約 200KB | 往往 50–150MB |
| 技術 | 純 Java，零依賴 | 內置引擎／框架 |
| 最低 Android | 6.0 | 新版往往 8.0 以上 |
| 舊手寫平板 | 專為佢哋而整同調校 | 寫滿成頁容易 lag，或者裝唔到 |
| Notion 同步 | ✅ 內置 | 罕有 |
| 平台 | Android | 往往跨平台 |
| 同步 | Notion／離線 | 各種雲端服務 |

現代裝置要跨平台同步，揀主流筆記 app；裝置舊、支筆好、每一 MB 同每一毫秒都重要，揀 YogaNotes。

## Notion 同步

寫完撳上傳，YogaNotes 匯出 PDF 入你 Notion database 對應科目，加 `ENote` tag。用你自己嘅 Notion internal integration，只分享俾你揀嗰個 database，app 永遠睇唔到你其他 workspace。主頁多選一次過上傳成批。

### 手把手教學：攞 Notion token（約 3 分鐘）

> ⚠️ **安全警告——開始之前睇清楚**
> - Token 等於密碼。唔好貼去 GitHub Issues、截圖、聊天或者任何公開地方。萬一洩漏，即刻喺 Notion 刪咗個 integration，再整過新嘅。
> - **只分享俾一個 database**——你放筆記嗰個。唔好分享成個 workspace，唔好用俾晒全部權限嘅公開／OAuth 連接。YogaNotes 只需要嗰一個 database。
> - YogaNotes 只會將 token 存喺裝置入面 app 私有儲存，除咗 Notion API 之外唔會傳去任何地方。

**開始之前：** 你需要一個放筆記嘅 Notion database，欄位名要跟足：`Name`（標題）、`Select`（select，科目）、`Tags`（multi-select）、`Files & media`（files）。一本筆記一行；YogaNotes 會將 PDF 放入 `Files & media`、科目入 `Select`、再加 `ENote` tag。

1. **建立 integration。** 用電腦開 [notion.so/my-integrations](https://www.notion.so/my-integrations)，撳 **New integration**。
   <!-- 📸 截圖預留位：docs/screenshots/notion-01-new-integration.png ——「New integration」掣 -->
2. **改名**做 `YogaNotes`，揀你嘅 workspace，類型揀 **Internal**，撳 **Submit / Save**。
   <!-- 📸 截圖預留位：docs/screenshots/notion-02-name-internal.png —— 名稱加 Internal 類型 -->
3. **開權限。** 喺 integration 嘅 **Capabilities** 入面，開 **Read content**、**Update content**、**Insert content** 三樣。（淨係 Read 唔夠——上傳要 Update 加 Insert。）
   <!-- 📸 截圖預留位：docs/screenshots/notion-03-capabilities.png —— Read/Update/Insert 三格剔晒 -->
4. **複製 secret。** 撳 **Internal Integration Secret** 隔籬嘅 **Show**，複製佢。開頭係 `secret_` 或者 `ntn_`。當密碼咁保管，唔好俾人睇。
   <!-- 📸 截圖預留位：docs/screenshots/notion-04-copy-secret.png —— secret 欄位，數值要打格仔 -->
5. **只分享你筆記嗰個 database。** 喺 Notion 開嗰個 database → 右上角 **`...`** → **Connections** → **Connect to** → 揀 **YogaNotes** → **Confirm**。
   <!-- 📸 截圖預留位：docs/screenshots/notion-05-connect-database.png —— ... → Connections → YogaNotes -->
   ⚠️ 只連呢一個 database。跳過呢步，YogaNotes 會話搵唔到 database——九成九都係未分享俾 integration。
6. **將 token 貼入 YogaNotes。** 喺 app 入面：**設定 → Notion** → 貼上 token → 撳 **測試連接**。見到你啲科目列出嚟就成功。測試失敗，先查第 3 步同第 5 步——欠 Update/Insert 權限同未分享 database 係最常見兩個原因。
   <!-- 📸 截圖預留位：docs/screenshots/notion-06-paste-token.png —— 設定 → Notion，token 打格仔 -->
7. **上傳第一本筆記。** 寫完筆記喺編輯器上傳，或者喺主頁長撳多選幾本一次過上傳。YogaNotes 會由筆記嘅科目 tag、資料夾或者名（例如標題有 `ICT`、`Chinese`、`Geography`、`Math`、`English`）自動對科目，建立／更新嗰行、附上 PDF、加 `ENote` tag。科目唔肯定嗰陣，app 會問你一次，之後記住你嘅選擇。

**出問題點算**

| 症狀 | 多數原因 | 點修 |
|---|---|---|
| 「搵唔到 database」 | 未將 database 分享俾 integration | 喺啱嗰個 database 重做第 5 步 |
| 測試失敗／401／403 | Token 貼錯／唔完整，或者欠權限 | 重新複製 secret（第 4 步）；開齊 Read + Update + Insert（第 3 步） |
| 大筆記上傳失敗 | Notion 免費版檔案上限（5MB） | 同步嗰陣 YogaNotes 會自動將成份 PDF 壓到 5MB 以下；普通匯出唔會壓縮 |
| 入錯科目 | 由名／tag／資料夾分唔到科目 | 喺 YogaNotes 俾筆記設定科目 tag，再重新上傳 |

官方參考：[Notion — Create an integration](https://developers.notion.com/docs/create-a-notion-integration) · [Notion — Add connections to pages](https://www.notion.so/help/add-and-manage-connections-with-the-api)


## 路線圖

### 已完成

- [x] 筆記內搜尋（每頁關鍵字＋打字內容；唔包手寫 OCR）
- [x] 更多底紙同自訂底紙
- [x] 逐頁 Notion 重新同步
- [x] 翻譯（英文、繁體中文（香港）、繁體中文（台灣）、简体中文）
- [x] 遮答案膠紙／圖層、停筆變形、劃線擦除
- [x] 同步 Notion 自動將成份 PDF 壓到 4.5–4.9MB（普通匯出唔壓縮）

### 未來願景

細小、離線優先 app 嘅現實下一步——方向，唔係承諾日期：

- [ ] 完整介面翻譯（深層對話框都譯，唔淨主畫面）
- [ ] 主頁筆記封面同顏色標籤
- [ ] 頁面縮圖拖放排序、複製頁面
- [ ] 橫向平板雙頁並排檢視
- [ ] 頁面錄音筆記（邊寫邊錄，撳返重播）
- [ ] 手寫轉文字，經你自己揀嘅外部 OCR 服務（唔內置、唔強迫）
- [ ] 自選備份資料夾同步（本機／SD 卡／你自己雲端資料夾）
- [ ] 筆身按鍵快捷同逐機手掌防誤觸調校
- [ ] 考試模式：計時、鎖頁、一撳 PDF 交去 Notion

意見同 bug 歡迎去 [Issues](https://github.com/bug-png/YogaNote/issues)。

## 常見問題

**更新會唔會唔見筆記？** 唔會，覆蓋升級保留，升級前仲有自動備份。解除安裝就冇，記得先匯出備份。

**唔用 Notion 得唔得？** 得，完全離線用到，Notion 只係可選。

**點解 APK 咁細？** 純 Java，冇內置引擎同函式庫，圖示向量手畫。舊硬件上面，細就係功能。

**支筆冇壓感得唔得？** 得，粗幼改跟速度。設定有筆壓測試，睇到支筆實際俾咩數值。

**係唔係其他筆記 app 嘅 fork？** 唔係，由零寫起，冇用其他筆記 app 任何 code 或圖檔。筆跡算法參考 perfect-freehand（MIT），介面跟現代筆記 app 嘅熟悉慣例。

## 編譯

需要 JDK 17 同 Android SDK build-tools 34：

```bash
export ANDROID_TOOLS=/path/to/tools   # 入面有 jdk-17.../ 同 sdk/
./build.sh
```

產出 APK，用本機生成嘅 keystore 簽名（`app/debug.keystore`，第一次編譯自動建立，唔好 commit）。

## 貢獻

Bug 報告、裝置報告（「我部 Galaxy Note 10.1 行得好好！」）同 pull request 都歡迎，見 [CONTRIBUTING.md](CONTRIBUTING.md)。更新紀錄：[CHANGELOG.md](CHANGELOG.md)。

## 致謝

- 筆跡輪廓算法參考 [perfect-freehand](https://github.com/steveruizok/perfect-freehand)（MIT，© Steve Ruiz）
- 介面受 [Saber](https://github.com/saber-notes/saber) 啟發，冇用 Saber 任何 code 或圖檔
- 同 Muse（小喜）一齊整，喺真第一代 Lenovo Yoga Book 上面測試

## 授權

[MIT](LICENSE)——可以自由使用，保留版權聲明就得。

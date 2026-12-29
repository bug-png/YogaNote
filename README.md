# YogaNote — YogaNotes 更新源

呢個 repo 係 YogaNotes app 嘅固定更新源，app 已預設指向：

`https://raw.githubusercontent.com/bug-png/YogaNote/main/version.json`

## 檔案

- `version.json` — 最新版本資料：`versionCode`、`versionName`、`apk_b64_url`、`sha256`、`notes`
- `YogaNotes.apk.b64` — 最新 APK 以 base64 文字儲存（每行 76 字元）。
  App 下載後會解碼返做 APK、核對 SHA-256，啱先彈安裝。

點解唔直接放 .apk：推送工具只支援文字檔，所以用 base64 文字代替，
效果一樣，用戶唔使做任何嘢。

## 出新版步驟

1. Build 新 APK（versionCode 要大過上一版，簽名要用返同一個 keystore，
   唔係覆蓋安裝會失敗、筆記有風險）。
2. `base64 -w 76 YogaNotes-vX.Y.apk > YogaNotes.apk.b64`
3. 更新 `version.json` 嘅 versionCode / versionName / sha256
   （`sha256sum YogaNotes-vX.Y.apk`）/ notes。
4. Push 兩個檔案上 main。用戶開 app（非省電模式）會自動檢查，
   或者喺設定撳「檢查更新」。

`version.json` 亦支援直接 APK 連結：填 `apk_url`（或 `apkUrl`）代替
`apk_b64_url`，app 會直接下載；`sha256` 有填就會驗證。

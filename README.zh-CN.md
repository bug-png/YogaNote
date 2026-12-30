[English](README.md) · [繁體中文（香港）](README.zh-HK.md) · [繁體中文（台灣）](README.zh-TW.md) · [简体中文](README.zh-CN.md)

<div align="center">

<img src="app/res/drawable/ic_logo_old.png" width="120" alt="YogaNotes logo">

# YogaNotes

**手写完，直接送进 Notion。2016 年的平板也跑得顺。**

YogaNotes 是小巧、离线优先、内置 Notion 同步的手写笔记 app——为第一代 Lenovo Yoga Book 而做，给所有被现代笔记 app 遗弃、但笔还很好用的平板。

✨ **Notion 直传** · 🪶 **约 200KB** · 📄 **真 A4** · 🌙 **试卷智能深色** · ✒️ **真压感** · 🔌 **完全离线**

[![最新版本](https://img.shields.io/github/v/release/bug-png/YogaNote?label=latest&color=brightgreen)](https://github.com/bug-png/YogaNote/releases/latest)
[![下载数](https://img.shields.io/github/downloads/bug-png/YogaNote/total?color=blue)](https://github.com/bug-png/YogaNote/releases)
[![授权: MIT](https://img.shields.io/badge/license-MIT-yellow.svg)](LICENSE)
[![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-3ddc84?logo=android&logoColor=white)](#安装)
[![APK 大小](https://img.shields.io/badge/APK-~200KB-orange)](#安装)
[![纯 Java](https://img.shields.io/badge/pure-Java%20%C2%B7%20zero%20dependencies-b07219)](#编译)

[安装](#安装) · [功能](#功能) · [为什么要-yoganotes](#为什么要-yoganotes) · [截图](#截图) · [常见问题](#常见问题) · [English](README.md) · [繁體中文（香港）](README.zh-HK.md) · [繁體中文（台灣）](README.zh-TW.md)

<img src="docs/screenshots/06-editor-a4.png" width="820" alt="YogaNotes A4 编辑器">

</div>

---

## 为什么要 YogaNotes？

现代笔记 app 假设你用的是现代硬件。在 2016 年的 Yoga Book（Atom CPU、4GB RAM、Android 7.1.1、键盘区 EMR 笔）上，它们不是 lag、发热、耗电，就是根本装不起来。

YogaNotes 从零写起，专为这台机器而做：

- **APK 约 200KB，纯 Java，零依赖。** 没有 Flutter 引擎，没有 web view，没有臃肿。
- **写满整页也顺。** 增量渲染、背景保存、笔迹以设备分辨率向量直绘，放大不糊。
- **真笔感。** 压感笔迹使用 perfect-freehand 式轮廓算法，在真机上调校。
- **你的笔记，你的云端。** 可选 Notion 同步到你自己的 database；不用就完全离线。

## 安装

**[⬇ 下载最新 APK](https://github.com/bug-png/YogaNote/releases/latest)**——v1.0 起每一版都保留在 [Releases](https://github.com/bug-png/YogaNote/releases)。

1. 在 Releases 下载 `YogaNotes-vX.Y.apk`。
2. 安装（系统询问时允许不明来源）。
3. 覆盖升级保留全部笔记；app 内 **设置 → 检查更新** 也可以，更新完会自动删除更新文件。

需要 **Android 6.0 以上**，建议使用手写笔，手指也可以。

## 卖点

**🔗 Notion 内置，不是外挂。** 写完按上传就好：PDF 直接进你自己的 Notion database，自动对科目、加 `ENote` tag，主页多选一次上传整批。Integration 只分享给你选的那个 database，app 看不到你其他东西。不用 Notion 就完全离线。

**🪶 小巧，旧机也顺。** 约 200KB 纯 Java、零依赖、Android 6.0 起。写满整页、背景保存、向量笔迹，弱平板也不 lag 不热。

**📄 真纸张、真试卷。** 默认真 A4（另有 A5、Letter、自定义 mm）、14 种底纸、导入 PDF/PNG 试卷加智能深色保留图表、导出跟真尺寸。

**✒️ 尊重你的笔。** 每支笔独立压感与 mm 粗细、放大位置记得住、擦完自动回笔、自动保存加升级前备份。

## 功能

| | |
|---|---|
| ✒️ **四支笔** | 钢笔、圆珠笔、铅笔、荧光笔，各自记住粗细（真 mm）与颜色 |
| 🎚️ **压感** | 每支笔独立压感曲线，设置有笔压测试 |
| 🧽 **橡皮擦** | 整笔／局部，可选「擦完自动回笔」 |
| 🪢 **套索** | 移动／改色／复制／缩放／删除，加图形、图片、文字框 |
| 📄 **真纸张尺寸** | 默认 A4（另有 A4 横向、A5、Letter、自定义 mm）；14 种底纸 |
| 🔍 **记住放大** | 双指缩放跟中点；每本每页再进来回到之前的大小与位置 |
| 📥 **试卷** | 导入 PDF/PNG 在上面写，智能深色保留图表颜色 |
| 📤 **导出** | PDF/PNG 跟真页面尺寸（A4 = 595×842 pt） |
| 🗂️ **整理** | 文件夹、搜索、科目标签、多选 |
| 🔗 **Notion 同步** | 写完直接上传 PDF 到你的 Notion database 对应科目，自动加 `ENote` tag；只访问你分享的那个 database |
| 🌙 **深色模式** | 黑纸白墨，主页预览也跟深色 |
| 💾 **笔记安全** | 自动保存、备份导出／还原、升级前自动备份 |
| 🩹 **复习工具** | 遮答案胶带（点一下显示）、停笔变形、划线擦除（防误判） |
| 🔋 **弱硬件优先** | 背景 IO、省电模式、没有轮询没有 wakelock |

## 截图

| 主页（深色） | 主页（浅色） | 编辑器（A4） |
|---|---|---|
| ![主页深色](docs/screenshots/05-home-dark-preview.png) | ![主页浅色](docs/screenshots/06-home-light-preview.png) | ![编辑器 A4](docs/screenshots/06-editor-a4.png) |

| 笔迹形状 | 设置 |
|---|---|
| ![笔迹形状](docs/screenshots/12-shape-compare.png) | ![设置](docs/screenshots/03-settings-eraser-return.png) |

## 与大多数笔记 app 比较

大多数现代笔记 app 在现代硬件上都很好用，差别在于目标设备：

| | YogaNotes | 大多数笔记 app |
|---|---|---|
| APK 大小 | 约 200KB | 往往 50–150MB |
| 技术 | 纯 Java，零依赖 | 内置引擎／框架 |
| 最低 Android | 6.0 | 新版往往 8.0 以上 |
| 旧手写平板 | 专为它们而做与调校 | 写满整页容易 lag，或者装不起来 |
| Notion 同步 | ✅ 内置 | 罕见 |
| 平台 | Android | 往往跨平台 |
| 同步 | Notion／离线 | 各种云端服务 |

现代设备要跨平台同步，选主流笔记 app；设备旧、笔好、每一 MB 与每一毫秒都重要，选 YogaNotes。

## Notion 同步

写完按上传，YogaNotes 导出 PDF 进你的 Notion database 对应科目，加 `ENote` tag。使用你自己的 Notion internal integration，只分享给你选的那个 database，app 永远看不到你其他 workspace。主页多选一次上传整批。

### 手把手教程：取得 Notion token（约 3 分钟）

> ⚠️ **安全警告——开始之前看清楚**
> - Token 等于密码。不要贴到 GitHub Issues、截图、聊天或任何公开地方。万一外泄，立刻在 Notion 删除该 integration，再重新创建。
> - **只分享给一个 database**——你放笔记的那个。不要分享整个 workspace，不要用给全部权限的公开／OAuth 连接。YogaNotes 只需要那一个 database。
> - YogaNotes 只会把 token 存在设备里 app 私有存储，除了 Notion API 之外不会传到任何地方。

**开始之前：** 你需要一个放笔记的 Notion database，字段名称要完全符合：`Name`（标题）、`Select`（select，科目）、`Tags`（multi-select）、`Files & media`（files）。一本笔记一行；YogaNotes 会把 PDF 放进 `Files & media`、科目放进 `Select`、再加 `ENote` tag。

1. **创建 integration。** 用电脑开启 [notion.so/my-integrations](https://www.notion.so/my-integrations)，按 **New integration**。
   <!-- 📸 截图预留位：docs/screenshots/notion-01-new-integration.png ——「New integration」按钮 -->
2. **命名**为 `YogaNotes`，选你的 workspace，类型选 **Internal**，按 **Submit / Save**。
   <!-- 📸 截图预留位：docs/screenshots/notion-02-name-internal.png —— 名称加 Internal 类型 -->
3. **开启权限。** 在 integration 的 **Capabilities** 里，开启 **Read content**、**Update content**、**Insert content** 三项。（只有 Read 不够——上传需要 Update 加 Insert。）
   <!-- 📸 截图预留位：docs/screenshots/notion-03-capabilities.png —— Read/Update/Insert 三格全勾 -->
4. **复制 secret。** 按 **Internal Integration Secret** 旁边的 **Show**，复制它。开头是 `secret_` 或 `ntn_`。当密码保管，不要给人看。
   <!-- 📸 截图预留位：docs/screenshots/notion-04-copy-secret.png —— secret 字段，数值要打码 -->
5. **只分享你笔记的那个 database。** 在 Notion 开启该 database → 右上角 **`...`** → **Connections** → **Connect to** → 选 **YogaNotes** → **Confirm**。
   <!-- 📸 截图预留位：docs/screenshots/notion-05-connect-database.png —— ... → Connections → YogaNotes -->
   ⚠️ 只连这一个 database。跳过这步，YogaNotes 会说找不到 database——多半是还没分享给 integration。
6. **把 token 贴进 YogaNotes。** 在 app 里：**设置 → Notion** → 贴上 token → 按 **测试连接**。看到你的科目列出来就成功。测试失败，先查第 3 步与第 5 步——缺 Update/Insert 权限与未分享 database 是最常见两个原因。
   <!-- 📸 截图预留位：docs/screenshots/notion-06-paste-token.png —— 设置 → Notion，token 打码 -->
7. **上传第一本笔记。** 写完笔记在编辑器上传，或在主页长按多选几本一次上传。YogaNotes 会由笔记的科目 tag、文件夹或名称（例如标题有 `ICT`、`Chinese`、`Geography`、`Math`、`English`）自动对科目，创建／更新该行、附上 PDF、加 `ENote` tag。科目不确定时，app 会问你一次，之后记住你的选择。

**出问题怎么办**

| 症状 | 多半原因 | 怎么修 |
|---|---|---|
| 「找不到 database」 | 未将 database 分享给 integration | 在正确的 database 重做第 5 步 |
| 测试失败／401／403 | Token 贴错／不完整，或缺权限 | 重新复制 secret（第 4 步）；开启 Read + Update + Insert（第 3 步） |
| 大笔记上传失败 | Notion 免费版文件上限（5MB） | 同步时 YogaNotes 会自动把整份 PDF 压到 5MB 以下；普通导出不会压缩 |
| 进错科目 | 由名称／tag／文件夹分不出科目 | 在 YogaNotes 给笔记设置科目标签，再重新上传 |

官方参考：[Notion — Create an integration](https://developers.notion.com/docs/create-a-notion-integration) · [Notion — Add connections to pages](https://www.notion.so/help/add-and-manage-connections-with-the-api)


## 路线图

### 已完成

- [x] 笔记内搜索（每页关键词＋打字内容；不含手写 OCR）
- [x] 更多底纸与自定义底纸
- [x] 逐页 Notion 重新同步
- [x] 翻译（英文、繁體中文（香港）、繁體中文（台灣）、简体中文）
- [x] 遮答案胶带／图层、停笔变形、划线擦除
- [x] 同步 Notion 自动把整份 PDF 压到 4.5–4.9MB（普通导出不压缩）

### 未来愿景

小巧、离线优先 app 的现实下一步——方向，不是承诺日期：

- [ ] 完整界面翻译（深层对话框也译，不只主画面）
- [ ] 主页笔记封面与颜色标签
- [ ] 页面缩略图拖放排序、复制页面
- [ ] 横向平板双页并排查看
- [ ] 页面录音笔记（边写边录，点击重播）
- [ ] 手写转文字，经你自己选的外部 OCR 服务（不内置、不强迫）
- [ ] 自选备份文件夹同步（本地／SD 卡／你自己的云端文件夹）
- [ ] 笔身按键快捷与逐台设备手掌防误触调整
- [ ] 考试模式：计时、锁页、一键 PDF 交到 Notion

意见与 bug 欢迎到 [Issues](https://github.com/bug-png/YogaNote/issues)。

## 常见问题

**更新会不会不见笔记？** 不会，覆盖升级保留，升级前还有自动备份。卸载就没了，记得先导出备份。

**不用 Notion 可以吗？** 可以，完全离线可用，Notion 只是可选。

**为什么 APK 这么小？** 纯 Java，没有内置引擎与函数库，图标向量手绘。旧硬件上，小就是功能。

**笔没有压感可以吗？** 可以，粗细改跟速度。设置有笔压测试，看得到笔实际给什么数值。

**是其他笔记 app 的 fork 吗？** 不是，从零写起，没有使用其他笔记 app 任何 code 或图片文件。笔迹算法参考 perfect-freehand（MIT），界面跟现代笔记 app 的熟悉惯例。

## 编译

需要 JDK 17 与 Android SDK build-tools 34：

```bash
export ANDROID_TOOLS=/path/to/tools   # 里面有 jdk-17.../ 与 sdk/
./build.sh
```

产出 APK，用本地产生的 keystore 签名（`app/debug.keystore`，第一次编译自动创建，不要 commit）。

## 贡献

Bug 报告、设备报告（「我的 Galaxy Note 10.1 跑得很好！」）与 pull request 都欢迎，见 [CONTRIBUTING.md](CONTRIBUTING.md)。更新记录：[CHANGELOG.md](CHANGELOG.md)。

## 致谢

- 笔迹轮廓算法参考 [perfect-freehand](https://github.com/steveruizok/perfect-freehand)（MIT，© Steve Ruiz）
- 界面受 [Saber](https://github.com/saber-notes/saber) 启发，没有使用 Saber 任何 code 或图片文件
- 与 Muse（小喜）一起做，在真第一代 Lenovo Yoga Book 上测试

## 授权

[MIT](LICENSE)——可以自由使用，保留版权声明就好。

# OPB（Old Phone Bilibili）

> 源码目录名为 **OBP**（按你的命名要求），应用显示名为 **OPB**。
> 包名：`com.opb` · 版本：`1.4.5` · 最低 Android 2.3 · targetSdk 23

OPB 是一个面向 **Android 2.3–4.x** 的第三方哔哩哔哩客户端，目标不是复刻新版 B 站，而是让老手机、老平板和 Android 模拟器还能比较完整地浏览、播放和互动。

它保留老设备能承受的 360P 播放、弹幕、登录、点赞投币和基础浏览；Android 4.0+ 还会开启评论、分区、用户主页、收藏夹、三连、搜索和更新检查等完整功能。界面走拟物化/黑白高对比路线，同时也提供扁平化和 B 站粉白皮肤。

本项目与哔哩哔哩官方无关，仅供学习、怀旧和个人使用。请尊重视频作者、平台版权和 B 站接口规则。

---

## 主要功能

### 浏览

- 首页推荐、热门、分区
- 双列 / 单列切换
- 关键词搜索视频、搜索用户
- 视频详情、UP 主主页、收藏夹、稍后再看
- 首页缓存：再次打开先显示上次内容，再后台刷新
- 底部菜单 + 左侧抽屉，支持左边缘右滑打开
- 全屏“我的”页面，登录入口收在“我的”里
- 横屏 / 竖屏全局切换

### 播放

- 360P / 720P 清晰度选择，失败会明确提示并自动回退
- 弹幕开关、字号、速度、不透明度
- 播放器手势：左亮度 / 右音量
- 长按 2.0x 倍速
- 多 P 选集、播放进度、重试
- 未登录播放被 B 站 412 风控时会提示登录或换网络

### 互动

- 扫码登录、Cookie 保持
- 点赞、投币、收藏、三连
- 评论列表、热门/最新切换
- 回复在原评论下方内联展开/收起，不弹窗
- 评论整体可收起/展开

### 皮肤

- 全屏皮肤中心，卡片式选择
- 官方内置 5 套：
  - 拟物·白（默认）
  - 拟物·黑
  - 扁平·白
  - 扁平·黑
  - B站粉白
- 本地皮肤：`.opbs` 文件
- 兼容旧 `.btheme` 皮肤包
- 自定义主题：背景图、背景色、强调色

本地皮肤目录：

```text
/sdcard/Android/data/com.opb/files/themes/
```

也可以放在旧目录：

```text
/sdcard/OPB/themes/current/
```

皮肤格式是 ZIP：

```text
theme.opbs
├── theme.json
└── background.jpg / background.png（可选）
```

`theme.json` 示例：

```json
{
  "schema": 1,
  "name": "Night Blue",
  "author": "jxy23658",
  "background": "background.png",
  "colors": {
    "bg": "#14283C",
    "panel": "#20384C",
    "text": "#FFFFFF",
    "accent": "#66CCFF",
    "onAccent": "#000000"
  },
  "created": "2026-12-06"
}
```

配套桌面主题工坊：**BiliThemeStudio**（独立目录/仓库，Windows EXE / Ubuntu 源码）。

### 更新检查

- 启动时自动检查 GitHub Releases，可在设置关闭
- 底部菜单 → 检查更新
- 发现新版本可“直接下载 APK”或“打开发布页”
- 仓库地址在 `res/values/strings.xml` 的 `github_repo` 中配置

---

## 系统分级

| 系统 | 模式 | 功能 |
| --- | --- | --- |
| Android 2.3 / 3.x | 基础 | 热门、视频搜索、360P、弹幕、登录、点赞、投币、多 P 选集 |
| Android 4.0+ | 完整 | 评论、分区、用户主页、收藏夹、三连、推荐、皮肤、更新检查 |

基础模式会关闭高级入口、封面/头像加载和部分网络请求，尽量减少老设备压力。

---

## 源码结构

```text
OBP/
├── AndroidManifest.xml
├── build.ps1                 # aapt2 + javac + d8 + zipalign + apksigner
├── res/
│   ├── layout/               # 主界面、详情、设置、皮肤中心等
│   ├── drawable*/            # 拟物/扁平/黑白控件和图标
│   └── values/               # 主题、颜色、字符串
├── src/com/opb/
│   ├── MainActivity.java
│   ├── VideoDetailActivity.java
│   ├── SkinActivity.java
│   ├── SettingsActivity.java
│   ├── UpdateChecker.java
│   ├── api/                  # B 站接口、WBI、HTTP
│   ├── player/               # 播放器、弹幕、本地代理
│   └── qr/                   # Project Nayuki 二维码库（MIT）
├── THIRD_PARTY_NOTICES.md
└── README.md
```

没有使用 Gradle，构建脚本直接调用 Android SDK 工具，方便在 Windows 上快速出包，也方便老项目维护。

---

## 构建

### 环境

- Windows 10/11
- JDK 17
- Android SDK
  - build-tools 34.0.0
  - platform android-9（`android.jar`）
- PowerShell

### 1. 准备 debug.keystore

`build.ps1` 默认使用项目根目录的 `debug.keystore`，没有会自动生成：

```bat
keytool -genkeypair -v -keystore debug.keystore -alias androiddebugkey ^
  -keyalg RSA -keysize 2048 -validity 10000 ^
  -storepass android -keypass android ^
  -dname "CN=Android Debug,O=Android,C=US"
```

这个文件不要提交到 Git，`.gitignore` 已经排除。

### 2. 检查 SDK 路径

`build.ps1` 顶部：

```powershell
param(
    [string]$SdkRoot = "F:\az4ddongx\tools\android-sdk",
    [string]$JdkHome = "C:\Program Files\Java\jdk-17",
    [switch]$SkipSign
)
```

改成你自己的 SDK/JDK 路径，或者用参数传入。

### 3. 打包

```bat
cd /d F:\az4ddongx\OBP
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

输出：

```text
dist\OPB.apk
```

只编译不签名：

```bat
powershell -ExecutionPolicy Bypass -File .\build.ps1 -SkipSign
```

---

## 安装

- `minSdkVersion 9`，`targetSdkVersion 23`
- 包名：`com.opb`
- 新版可以和旧包 `com.retro.bili23` 同时安装
- Android 14 模拟器建议装 targetSdk 23 的包；更老的设备可以用原版 1.3.5

---

## GitHub 更新仓库

在 `res/values/strings.xml` 修改：

```xml
<string name="github_repo">你的用户名/OPB</string>
```

发布 Release 时：

- tag：`v1.4.5`（以后递增，例如 `v1.4.6`）
- 附件上传 APK
- 必须是已发布 Release，不要 Draft / Pre-release
- `releases/latest` 会读取最新正式版

App 按 `versionName` 数字比较，例如 `1.4.6 > 1.4.5`。

---

## 第三方与版权

- 二维码模块：Project Nayuki，MIT，见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
- 图标、B 站名称、接口、视频、弹幕和商标不属于本项目
- 本项目与哔哩哔哩官方无关
- 原版 1.3.5 源码如果来自他人项目，请先确认其许可证，再决定整个仓库的协议
- 新功能代码由项目作者与 AI 辅助完成；请勿在 README 或 Release 中声称所有代码均由单人独立手写

建议协议：**MIT**。确认原版源码授权后，在根目录加入 `LICENSE`。

---

## 开发者

- 开发者：jxy23658（DeepSeek）
- QQ：356326085
- 邮箱：356326085@qq.com

如果这个项目让你翻出了旧手机，欢迎 Star、提 Issue 或提交 PR。
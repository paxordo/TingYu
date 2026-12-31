<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="92" alt="听屿 TingYu 图标" />

# 听屿 · TingYu

**极简护眼的本地有声书播放器（Android）**

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-3d6b56.svg)](LICENSE.md)
[![Version](https://img.shields.io/badge/Version-v2.0.0-4a6278.svg)](https://github.com/paxordo/TingYu/releases)
[![Platform](https://img.shields.io/badge/Android-10%2B-6b7c6e.svg)](#下载与安装)

简体中文 · [English](README_EN.md)

</div>

---

**听屿（TingYu）** 是一款面向 Android 的本地有声书播放器，无广告、无追踪、无需注册账号。项目基于开源播放器 [Clio Audiobook Player](https://github.com/mryx007/clio-audiobook-player)（源自 Paul Woitaschek 的 [Voice](https://github.com/PaulWoitaschek/Voice)）深度重构与打磨，专注于安静、护眼、顺手的日常听书体验。

## 界面预览

<p align="center">
  <img src="screenshots/zh-player-light.jpg" width="30%" alt="播放页 · 浅色弥散" />
  &nbsp;
  <img src="screenshots/zh-listening-light.jpg" width="30%" alt="在听 · 浅色模式" />
  &nbsp;
  <img src="screenshots/zh-summary-light.jpg" width="30%" alt="听书总结 · 浅色模式" />
</p>
<p align="center">
  <img src="screenshots/zh-library-dark.jpg" width="30%" alt="书库 · 夜间模式" />
  &nbsp;
  <img src="screenshots/zh-settings-dark.jpg" width="30%" alt="设置与云端同步" />
  &nbsp;
  <img src="screenshots/zh-widget-dark.jpg" width="30%" alt="4×2 桌面小插件" />
</p>

## 核心特性

### 护眼美学与极简交互
- **日夜双套护眼底色**：白天提供「暖纸素宣 / 素瓷微灰 / 青岚浅绿」3 套柔光纸面底色，夜间提供 4 套非纯黑深色底色，与 5 款克制强调色自由搭配；支持跟随系统或按自定义暗色时段自动切换。
- **播放页封面弥散**：按当前封面主色实时渲染柔和氛围光晕，支持下滑手势丝滑收起至底部悬浮播放条。
- **4 栏极简导航**：在听、书库、总结、设置四页常驻保活，底部纯图标无文字冗余，切换安静流畅。

### 专为长篇有声书打磨的播放体验
- **单书独立设置**：每本书可独立记忆播放语速（也可一键跟随全局语速）与每集跳过片头/片尾秒数（自带短章保护与手动拖动放行）。
- **睡前定时关闭**：支持按分钟或按集数定时停止，支持播放时自动开启、摇一摇延长定时以及结束前音量柔和渐弱。
- **精细操控**：快进/快退秒数独立可调、暂停后自动回退、进度条按住加粗跟手与书签位置微点提示，同时内置音频调节（均衡器、音量放大、跳过静音）。
- **目录与书签**：当前集动态音波高亮与一键定位，支持快速记录书签。

### 书库整理与听书总结
- **自动目录分类**：兼容多级本地文件夹分类并支持自定义分类，支持 1 / 2 / 3 列切换、状态筛选（全部 / 未听 / 已听完）及封面自动更新感知。
- **多维听书总结**：按自然日与 24 小时时段精准记录收听时长，支持近 7 天 / 30 天 / 年度 / 全部切换、单日下钻分析与书籍时长排行。
- **桌面小插件与锁屏 5 键**：提供 4×2 播放卡片与 4×1 迷你播放条双规格小插件（自动跟随日夜配色），锁屏与通知栏提供对称 5 键控制（上一集 · 快退 · 播放/暂停 · 快进 · 下一集）。

### 本地与云端备份同步
- **全量轻量快照**：支持本地 JSON 导出与智能合并恢复，涵盖进度、书签、单书倍速/跳头尾、分类、收听统计与外观偏好（含已删书历史进度保留，换机或重新放回文件也能续听）。
- **多通道云端同步**：内置 **WebDAV** 与 **PocketBase**（支持邮箱验证码登录）手动与静默自动备份，本地凭据采用 Android 硬件密钥加密存储，不夹带进任何备份文件。
- **中英双语**：完整简体中文与英文界面，可在应用内独立切换语言。

## 下载与安装

- 前往 [GitHub Releases](https://github.com/paxordo/TingYu/releases) 下载最新正式签名包 `TingYu-v2.0.0.apk`。
- 应用包名：`app.tingyu.audiobook`（可与原版 Voice / Clio 共存）。
- 最低系统要求：Android 10（API 29）及以上。

## 本地构建

环境要求：JDK 17+（推荐使用 Android Studio 自带 JBR）、Android SDK。

```bash
# 运行全部单元测试
./gradlew voiceUnitTest

# 构建免费开源 Debug 包
./gradlew :app:assembleFreeDebug

# 构建免费开源 Release 包（若存在 signing/signing.properties 与 signing/signing.keystore 将自动正式签名）
./gradlew :app:assembleFreeRelease
```

## 开源致谢

听屿基于以下优秀的开源项目构建，特此致谢：
- [Voice](https://github.com/PaulWoitaschek/Voice) — Paul Woitaschek
- [Clio Audiobook Player](https://github.com/mryx007/clio-audiobook-player) — mryx007

完整上游署名与修改说明请参见 [NOTICE.md](NOTICE.md)。

## 开源协议

本项目沿用 [GNU General Public License v3.0 (GPLv3)](LICENSE.md) 开源协议发布。

# Changelog (简体中文)

This file holds the Simplified Chinese release notes, shown in the app when its language is Chinese (Simplified).
Every version section mirrors the one in [CHANGELOG.md](CHANGELOG.md), with
these subsections in this order: `### 新功能`, `### 改进`,
`### 修复`, `### 已知问题`. Versions before 0.14.0 exist
only in English.

## [Unreleased]

### 修复
- 含有多种不同格式音轨或字幕轨的影片，现在会播放你所选的轨道
- 在网络短暂中断时向后跳转，不会再因错误而结束播放
- 出现播放错误后选择“重试”，现在会从播放停止处继续
- 出现播放错误后在“重试”上按 OK，现在按第一次就会生效
- 当功放或电视不再接收比特流音频时，播放不再卡住。此时 Glacier 会自行解码声音 (#74)
- 96 或 192 kHz 的 DTS-HD 以比特流发送到功放时，不再在片刻后卡住 (#74)

## [0.15.0] - 2026-12-23

### 新功能
- 搜索页面新增了语音搜索按钮。它只在支持语音识别的电视上显示，Fire TV 上不显示
- 连续播放 3 集或 90 分钟没有按键后，Glacier 会询问你是否还在观看。可在“设置 › 播放”中更改或关闭
- 电影和剧集可以在各自的页面添加到播放列表，也可以在播放列表页面中移出

### 修复
- 当服务器重复列出同一标题时，Glacier 启动时不再崩溃 (#68)
- 从播放列表中移出项目后，焦点会移到下一项，而不是跳到页面顶部

## [0.14.0] - 2026-12-17

### 新功能
- Glacier 现已支持波兰语、简体中文、匈牙利语和罗马尼亚语

### 修复
- 设置中再次显示服务器的当前版本，而不是登录时保存的版本
- 下一集开始时仍按住的按键，不再在新的一集里快进快退
- 在一行的最后一张卡片上按右键，会停在原处，不再跳到导航栏
- 在详情页的演员表上按下键，会直接进入下一行

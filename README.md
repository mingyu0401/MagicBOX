# MagicBOX

MagicOS 11 专用的 LSPosed 模块：重启后保持 USB 调试的开关状态（重启前是开就保持开，是关就保持关）。

## 功能

- 重启后恢复重启前的 USB 调试状态，而不是固定关闭
- 开关在模块应用内控制，通过 LSPosed 远程偏好同步给 system_server

## 使用

1. 安装 APK，在 LSPosed 中启用模块并勾选「系统框架」作用域
2. 重启手机使模块生效
3. 打开 MagicBOX，按需开关「重启后保持 USB 调试状态」

## 环境

- MagicOS 11（Android 17）
- LSPosed 2.2.2+ / libxposed API 102
- arm64-v8a

## 致谢

界面设计来自 [ONextBox](https://github.com/MiToverG422/ONextBox)（GPL-3.0）。

## 许可

GPL-3.0

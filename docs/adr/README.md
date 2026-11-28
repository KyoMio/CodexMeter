# CodexMeter 架构决策记录（ADR）

本目录记录真实且不直觉的架构权衡、并发不变量与外部平台/厂商约束。源码注释不得承载长篇架构论述或临时绕过辩解，相关约束统一迁入此处并在变更时同步维护。

| 编号 | 主题 | 状态 | 核心范围 |
| --- | --- | --- | --- |
| [ADR-0001](0001-minimal-android-stack-and-single-module.md) | 极简技术栈与单模块 Gradle | 已生效 | 单模块 `:app`、手写 `AppContainer`、OkHttp、AES-GCM 无生物识别门禁 |
| [ADR-0002](0002-async-writeback-and-notification-target-serialization.md) | 异步写回版本守卫与通知目标串行化 | 已生效 | `VersionedStateGuard`、`SnapshotEpoch`、`NotificationTargetBoundary`、CM-10 锁序 |
| [ADR-0003](0003-antigravity-cloudcode-pa-and-proto3-quota-semantics.md) | Antigravity Cloud Code PA 与 proto3 额度语义 | 已生效 | `daily-cloudcode-pa` 主路径、回退链、proto3 默认值省略即耗尽 |
| [ADR-0004](0004-provider-auth-and-token-rotation-tradeoffs.md) | Provider 认证与令牌轮换约束 | 已生效 | Codex device-code、xAI 单次不重试、Claude 交换端、WebView 兼容与厂商接口怪癖 |
| [ADR-0005](0005-widget-glance-rendering-and-size-breakpoints.md) | Glance 微件渲染与尺寸断点 | 已生效 | 位图光条、Responsive 断点间距、按账号独立投影、暗色导航回退 |

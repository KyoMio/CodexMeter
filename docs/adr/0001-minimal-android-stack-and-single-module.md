# ADR-0001: 极简技术栈与单模块 Gradle

- **状态**: 已生效
- **涉及代码**: `settings.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/java/com/kmnexus/codexmeter/app/AppContainer.kt`, `app/src/main/java/com/kmnexus/codexmeter/data/secure/AesGcmPayloadCipher.kt`, `app/src/main/java/com/kmnexus/codexmeter/data/secure/AndroidKeystoreSecretKeyProvider.kt`

## 决策

1. **保持单模块 Gradle（`:app`）**: 以包边界代替多模块拆仓，依赖方向与层间隔离由 `app/src/test/java/com/kmnexus/codexmeter/ArchitectureGuardrailsTest.kt` 静态扫描执行。
2. **手写 `AppContainer` 组装依赖**: 不引入 Hilt 或 Dagger，编译期可控、冷启动零反射开销，并支持测试按需替换接口。
3. **固定网络与序列化栈**: 全量使用 `OkHttp` 与 `kotlinx.serialization`，不引入 Retrofit 或 Ktor Client。
4. **本地加密但不设读取级生物识别门禁**: `PayloadCipher` 使用 `AndroidKeystoreSecretKeyProvider` 提供的 AES-256 Keystore 密钥做 AES-GCM 加密。读取凭证不启用每次解密生物识别弹窗，确保 WorkManager 后台刷新可自动执行。同时禁用 Android Auto Backup，密钥不出 Keystore，卸载后会话不可恢复。
5. **不引入后台保活与远端上报 SDK**: 禁止 `ForegroundService`、Firebase、Crashlytics、远端埋点或广告 SDK。

## 权衡与后果

- 优点: 构建速度快，包结构直观，测试能在纯 JVM 上替换 `PayloadCipher` 密钥提供者执行真实加解密测试。
- 约束: 所有跨层边界必须通过 `ArchitectureGuardrailsTest.kt` 守卫（例如 `CM-2.5` 扫描 Gradle 与 Mainfest 违禁依赖），不能依赖编译器模块可见性。

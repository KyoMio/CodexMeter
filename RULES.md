# CodexMeter Development Rules

## 1. 文档定位与优先级

本文是 `CodexMeter` 的开发规则索引与核心契约。开工前按需阅读：

| 场景 | 必读文档 |
| --- | --- |
| 产品范围、Provider 清单 | `docs/PRD.md` |
| 架构分层、数据流、安全边界 | `docs/ARCHITECTURE.md` |
| 实现契约与验收口径 | `docs/SPEC.md` |
| Codex device-code 登录与遗留 `auth.json` | `docs/CODEX_DEVICE_CODE_LOGIN_SPEC.md` |
| 架构权衡与平台/厂商约束 | `docs/adr/` |
| 模块功能地图与形式化模型 | `docs/features/`、`docs/formal/` |
| UI / Widget / 通知视觉与交互 | `DESIGN.md` |

优先级规则：

- 产品范围以 `docs/PRD.md` 为准，架构边界以 `docs/ARCHITECTURE.md` 为准，工程红线以本文为准。
- 发现文档与代码冲突时立即停止实现，先核实并更新文档或请用户拍板，禁止靠猜。

## 2. 自动化护栏索引

原散落在文档中的结构、规模、命名与安全条款已升格为静态门禁与类型原语，不再手写长清单：

| 原规则 | 执行载体 | 说明 |
| --- | --- | --- |
| 包依赖方向（`ui`/`widget`/`refresh` 隔离） | `ArchitectureGuardrailsTest.kt` | 扫描 `import` 与全限定引用，越界直接红灯 |
| 禁用类后缀（`Manager`/`Helper`/`Utils`） | `ArchitectureGuardrailsTest.kt` | 只减不增白名单，强制使用领域动词命名 |
| 违禁依赖与单模块约束 | `ArchitectureGuardrailsTest.kt` | 禁 Hilt/Retrofit/Ktor/Firebase/Crashlytics/ForegroundService |
| 日志与诊断脱敏红线 | `ArchitectureGuardrailsTest.kt` | 拦截 `Log.*`/`println` 与非脱敏器引用凭据字段 |
| 中英资源对称 | `ArchitectureGuardrailsTest.kt` | 强制 `values/strings.xml` 与 `values-zh-rCN/strings.xml` key 一致 |
| 禁止新增 `TODO`/`HACK`/`workaround`/临时绕过注释 | `ArchitectureGuardrailsTest.kt` | 只减不增扫描 `app/src/main/java` 注释 |
| 文件/类/函数/参数规模、Magic Number、异常吞没 | `config/detekt/detekt.yml` | 新代码强制拦截 `LongMethod`、`LargeClass`、`MagicNumber`、`SwallowedException`、`TooGenericExceptionCaught` |
| 异步写回防覆盖竞态 | `VersionedStateGuard` + `SnapshotEpoch` | 编译期强制携带版本令牌，过期写回确定性丢弃 |

## 3. 分层、模型与 Provider 边界

### 3.1 包结构与职责隔离

- 包名全小写；Provider 实现放在 `providers.<providerId>`（Codex 私有实现仅在 `providers.codex`）；UI 页面按 feature 拆包（`ui.home`、`ui.settings`、`ui.account`）；通用模型只放 `domain` 或 `core`。
- Composable 只渲染 `UiState` 并发出 `UiIntent`，禁止直接写业务、网络、数据库、DataStore、凭据解析或解密逻辑。
- ViewModel 只暴露 `StateFlow<UiState>` 并调用 UseCase/Repository，禁止持有明文 token 或直连 OkHttp。
- 首页、Widget、通知、告警共享 `CurrentQuotaState` 或其裁剪模型，禁止三处各自重复计算 freshness、状态色或主额度。
- DTO 字段默认 nullable，必须经 Mapper 转为领域模型；DTO、Room Entity 与 UI State 互不混用。
- 禁止用布尔参数组合控制复杂分支（如 `refresh(force, silent, notify)`）；禁止提前堆抽象；所有 `suspend` API 必须 main-safe，禁止在主线程执行网络、文件、数据库、加解密与 JSON 解析。
- 可访问性与多语言契约见 `DESIGN.md`：所有用户可见文案（Compose/Widget/通知/错误/诊断）必须走 string resources，颜色不可作为唯一状态提示。

### 3.2 网络、Provider 与存储契约

- 所有网络调用统一通过 `ProviderHttpClient`（明确 timeout，`User-Agent: CodexMeter/<version>`）；Release 构建不打印请求与响应体。
- 字段缺失展示不可用，禁止本地估算 token 或费用；网络失败不得清空 `last-known-good` 快照；私有错误统一映射为 `QuotaError`，UI 不展示原始异常 `message`。
- 每个 Provider 必须提供 `ProviderConfig`（`ProviderRegistry`）、`SessionImporter`（`SessionImportRouter`）、`<Name>RefreshProvider`（`CompositeRefreshProvider`）、`<Name>Client`、DTO、Mapper、`QuotaError` 映射、单元测试与脱敏规则。
- **Codex 认证铁律**：
  - 仅允许 `docs/CODEX_DEVICE_CODE_LOGIN_SPEC.md` 定义的外部浏览器 device-code 流程；禁止内嵌 WebView、手工凭证输入、Cookie Header、新建 `auth.json` 导入或本地 OAuth 回调服务。
  - 既有已保存 OAuth 会话（含历史 `auth.json` 迁移）保持可刷新且绝不自动删除；legacy raw `auth.json` 仅作整体脱敏，不保存原文。
  - 非 Codex 的 WebView/loopback 例外见 `docs/ARCHITECTURE.md` §11.2 与 `docs/adr/0004-provider-auth-and-token-rotation-tradeoffs.md`。
- **存储分层**：
  - Room 仅存非敏感业务数据（`ProviderAccount`、`QuotaSnapshot`、`RefreshAttempt`、`AlertState`），严禁存入任何 token、auth code、Cookie、原始 `auth.json`、callback URL 或原始响应体。
  - DataStore 仅存轻量配置（默认账号、主窗口、Widget 配置、阈值、保留期、通知开关）。
  - `SecureSessionStore` 使用 Android Keystore + AES-GCM 加密，密钥不出硬件库且不启用每次读取生物识别弹窗，保障后台刷新（详见 `docs/adr/0001-minimal-android-stack-and-single-module.md`）。

## 4. 刷新并发、微件与通知契约

### 4.1 刷新与并发（ADR-0002）

- 所有刷新入口统一进入 `RefreshCoordinator`，同一 `(providerId, accountId)` 执行 single-flight；WorkManager 使用 unique work 防止任务堆积。
- token refresh 必须串行并立即保存新加密信封；刷新成功写 `QuotaSnapshot`，失败仅写 `RefreshAttempt` 不覆盖成功快照；401/403 连续失败或凭证吊销进入 `NeedsReauth`。
- 异步写回强制携带 `SnapshotEpoch` 经 `VersionedStateGuard` 提交；常驻通知目标写入与投递共享 `NotificationTargetBoundary` 锁序（详见 `docs/adr/0002-async-writeback-and-notification-target-serialization.md` 与 `docs/formal/`）。

### 4.2 微件与通知告警

- **Glance 微件（ADR-0005）**：仅消费裁剪后的 `WidgetQuotaState`；不直连网络、不查 Provider、不解密会话、不做内部按钮，点击打开 App 对应入口；固定账号仅读本地最新快照，不启动多账号并行后台刷新。
- **通知与告警**：由 `NotificationOrchestrator`、`AlertPolicy`、`AlertStateStore` 统一管理；Worker 与 Repository 不直接发通知。
- **告警阈值**：剩余 30% 只变更状态色与文案，10% 与 0% 触发通知；同一账号、窗口、`resetAt`、阈值只提醒一次，reset 后清理旧告警状态；通知权限未授予时不阻塞首页与微件。

## 5. 安全与脱敏红线

- **零明文红线**：`accessToken`、`refreshToken`、`idToken`、auth code、code verifier、device auth id、Cookie、完整 `auth.json`、完整 OAuth callback URL query 与原始 usage API 响应体严禁进入日志、诊断文本、截图、Room 明文、DataStore 明文、通知、微件、崩溃信息或测试 fixture。
- **明确不做**：Codex 凭证手填、网页解析、本地 token/费用估算、报告导出、云同步、Android Auto Backup、第三方代理、无关高敏权限。
- **诊断边界**：仅记录 App/Android 版本、`providerId`、脱敏后 `accountId` 后缀、session 状态、最近成功/失败刷新时间、错误类型、HTTP status、WorkManager 状态、通知权限状态与微件最近更新时间；所有诊断输出必须经 `DiagnosticsRedactor` 脱敏。

## 6. 注释与 ADR 规范

- 默认不写解释“代码在做什么”的注释；禁止同义反复 KDoc、分段横幅、过期重构说明与“先这样/临时绕过”辩解注释（由 `ArchitectureGuardrailsTest.kt` 拦截）。
- 真实且不直觉的架构权衡、并发不变量与外部平台/厂商限制迁入 `docs/adr/`，源码中仅保留极简的外部协议或公共契约单行说明。
- 代码评审前使用 `$pstack-no-comments` 自检；无法当场修复的真实根因须单独开列 Issue/TODO 追踪，不得留在代码注释中。

## 7. 测试、CI 门禁与 Issue 复现铁律

核心逻辑必须 TDD（测试先行）：Provider DTO Mapper、device-code 状态机与取消/过期/stale 丢弃、token 交换/刷新错误映射、session envelope 迁移、`QuotaError` 映射、`RefreshCoordinator` 降级与 `last-known-good` 保护、`AlertPolicy` 去重、脱敏诊断、Room migration。

必测场景至少覆盖：

- device-code 缺字段、等待授权、新 attempt 取消旧 attempt、过期停止轮询、usage 校验失败不保存账号。
- legacy raw `auth.json` 整体脱敏、token/auth code/Cookie 脱敏。
- usage API 字段缺失、401/403 映射 `reauthRequired`、网络失败不覆盖成功快照。
- 剩余额度 30/10/0 阈值行为与 reset 后告警状态清理。

### 7.1 CI 必过门禁

本地交付与 CI（`.github/workflows/ci.yml`）共用一条龙门禁：

```bash
./gradlew detekt testDebugUnitTest verifyRoborazziDebug assembleDebug && npx -y @google/design.md lint DESIGN.md
```

- 任一环节失败不允许交付，禁止跳过步骤或放宽阈值换取绿色；涉及正式包改动时额外验证 `./gradlew assembleRelease`。
- Roborazzi 黄金基线在 macOS 录制；Linux CI 若因字体渲染报像素 diff，在 CI 镜像重录 `recordRoborazziDebug` 更新基线，禁止删测或放宽判定。
- 环境缺少 Android SDK / JDK 时必须如实上报验证受限，严禁虚报通过。

### 7.2 Issue 复现铁律（Repro-first）

接到线上兼容性或 UI 故障类 Issue，修复前必须先用 MockWebServer 抓包单测或 `node scripts/control-codexmeter.mjs seed-fixture --scenario <name>` 在 debug 包稳定复现至少 2 次并保留截图/日志；UI 或 Provider 修复交付物必须附带 Roborazzi 前后对比或模拟器截图以及单元测试输出。

## 8. 变更、文档同步与交付标准

- 提交遵循 Conventional Commits（`feat:`、`fix:`、`test:`、`docs:`），单次提交聚焦一类改动，重构与功能分离；严禁提交构建产物、keystore、`local.properties`、签名配置或 IDE 噪音。
- 变更产品范围、架构边界、开发规范、UI 视觉或新增 Provider/高风险认证存储时，必须在同一变更内同步更新 `docs/PRD.md`、`docs/ARCHITECTURE.md`、`RULES.md`、`DESIGN.md`、`docs/adr/` 与 `docs/features/`。
- **Agent 协作与 DoD**：严禁凭记忆改架构或大段重写无关文件；产物必须落盘，汇报只给结果、路径、验证状态与剩余风险；交付前确认架构护栏与 Detekt 全绿、敏感信息零泄漏、核心路径有测试、验证命令已实跑、变更可回滚。

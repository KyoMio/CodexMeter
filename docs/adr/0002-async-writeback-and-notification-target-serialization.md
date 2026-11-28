# ADR-0002: 异步写回版本守卫与通知目标串行化

- **状态**: 已生效
- **涉及代码**: `core/concurrency/VersionedStateGuard.kt`, `refresh/RefreshCoordinator.kt`, `app/CurrentAccountQuotaStateRepublisher.kt`, `notification/NotificationTargetBoundary.kt`, `notification/NotificationAccountTargetResolver.kt`, `notification/CurrentQuotaNotificationPublisher.kt`, `data/repository/AccountMutationRepository.kt`, `data/repository/AccountDeletionRepository.kt`, `data/repository/RoomQuotaStores.kt`, `domain/auth/SessionLoginUseCase.kt`, `ui/settings/SettingsViewModel.kt`
- **形式化模型**: `docs/formal/RefreshCoordinator.tla`, `docs/formal/MAPPING.md`

## 背景

网络刷新、重命名、账号切换、账号删除与重登验证均为异步可挂起链路。晚返回的旧请求可能覆盖用户刚刚切换或修改的状态，甚至复活已删除账号或向系统发送指向旧账号的常驻通知（CM-10）。

## 决策与核心不变量

### 1. 编译期版本令牌（`VersionedStateGuard` + `SnapshotEpoch`）

- 每次异步刷新或状态重建在发起 I/O 前调用 `captureReadToken(accountId)` 获取 `SnapshotEpoch(accountId, generation)`，不在挂起点跨越时持锁。
- 任何本地编辑（切换默认账号、重命名、删除、导入、配置变更）必须包裹在 `beginEdit()` 与 `endEdit()`（`finally` 中成对调用）之间。
- `beginEdit()` 与 `endEdit()` 两端均原子递增 `generation` 并维护 `inFlightEdits`。在编辑窗口内捕获的旧 `SnapshotEpoch` 在编辑结束后仍保持过期。
- 写回状态必须通过 `commitIfFresh(epoch, selectedAccountIdProvider, write)`，在 `commitMutex` 内重新读取当前选中账号并校验 `generation` 与 `inFlightEdits == 0`。持久化后的重发布使用 `commitSerialized`，避免与刷新写回交错。

### 2. 通知目标单点解析与投稿串行边界（CM-10 R1/R2）

- 常驻通知的目标账号计算与投递前校验共用同一 `NotificationAccountTargetResolver` 实现（锁定账号优先，否则回落到当前默认账号），杜绝双份逻辑漂移。
- 每次改变通知目标的写入（默认账号切换、锁定账号变更、删除回落与回滚恢复、账号行删除）与 `CurrentQuotaNotificationPublisher` 的“重查目标 + 提交系统通知”共享同一个 `NotificationTargetBoundary` 互斥锁。
- **死锁自由锁序契约**: 刷新/发布路径先进入 `VersionedStateGuard.commitMutex`，再进入 `NotificationTargetBoundary`。所有目标写入方只围绕写入本身获取 `NotificationTargetBoundary`，重发布与后置刷新必须在释放锁之后执行，严禁在边界锁内嵌套重入。

### 3. 删除与晚到登录提交的定序协议（CM-10 R4/R5）

- **暂存与验证在锁外**: `SessionImporter` 验证凭证并用临时随机键（非真实账号凭证键）写入暂存信封，不直接写正式凭证文件。这样可以保证在验证挂起期间账号删除不被阻塞。
- **决策、提交与补偿在锁内**: `SessionLoginUseCase` 与 `AccountDeletionRepository` 串行进入同一 `NotificationTargetBoundary`。
  - 重登（`allowNewRow = false`）绑定原 `expectedLocalAccountId`: 若在验证期间原行已删或被同 ID 新行替换，立即丢弃晚到结果并仅清理自己的暂存键，绝不复活已删除账号或覆盖新账号凭证。
  - 提交顺序固定为: 消费暂存并写正式凭证文件 ->（目标移动时）写当前选择 -> Room 事务写入账号与快照。
  - 若中途失败或取消，在 `NonCancellable` 下执行所有权校验补偿: 仅当正式凭证文件或选择槽位仍等于本次写入的内容时才回滚，绝不覆盖并发后继的成功写入。
- **Settings 本地编辑保护**: `SettingsViewModel` 对并发 `loadSettings` 读取使用写计数与窗口重查保护，防止旧读取覆盖刚提交的用户修改或重绑定。

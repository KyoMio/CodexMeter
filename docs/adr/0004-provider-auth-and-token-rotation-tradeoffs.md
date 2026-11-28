# ADR-0004: Provider 认证与令牌轮换约束

- **状态**: 已生效
- **涉及代码**: `app/AppContainer.kt`, `core/network/ProviderHttpClient.kt`, `providers/codex/**`, `providers/grok/**`, `providers/claude/**`, `providers/common/auth/OAuthTokenClient.kt`, `providers/zai/**`, `providers/zaibalance/**`, `providers/minimax/**`, `providers/kimi/**`, `providers/kimicode/**`, `refresh/NeedsReauthPolicy.kt`, `ui/auth/WebViewAuthScreen.kt`, `ui/navigation/CodexMeterNavHost.kt`, `ui/quota/QuotaWindowLabels.kt`

## 决策与厂商约束

### 1. Codex 登录与刷新策略
- **仅外部浏览器 device-code 流程**: 禁止内嵌 WebView、手工填凭证或新导入 `auth.json`；既有已保存的 OAuth 会话（含历史 `auth.json` 迁移）保持可刷新且不自动删除。
- **Cloudflare 挑战快速失败 vs 普通 403/404 兼容**: `CodexDeviceCodeClient` 检测到 `cf-mitigated` 响应头（与状态码无关，`ProviderHttpResponse` 已转小写）或 HTML challenge 特征时立即终止轮询并提示；无 challenge 特征的普通 403/404 保持 `Pending`，以兼容部分部署用 403/404 表达 `authorization_pending`。
- **仅在临近过期时刷新 token**: `CodexRefreshProvider` 不在每次轮询刷新 token，只在过期前窗口或遇到 401/403 后刷新一次，避免高频率轮换在失败时丢失新 refresh token。
- **连续失败重登策略（`NeedsReauthPolicy`）**: 单次 401/403 可能是瞬时抖动或轮换竞态，连续两次认证失败才将账号标为 `NeedsReauth`；缺失会话、解密失败或 refresh token 被拒则立即标记。
- **位置窗口标签按真实时长解析**: Codex 的 `primary_window` / `secondary_window` 为位置槽位（当 5 小时窗口取消时 `primary_window` 可能承载周额度）。`QuotaWindowLabels` 对 `five_hour` / `weekly` 按上报 `durationSeconds` 解析展示标题，避免误标。

### 2. xAI / Grok 令牌轮换与发现边界
- **强制禁用 OkHttp 传输重试**: xAI 每次 `refresh_token` 授权都会轮换 refresh token。若网络响应在传输层丢失而 OkHttp 自动重放请求，服务端会因旧令牌已失效而作废新令牌。`GrokTokenRefresher` 默认且必须使用 `ProviderHttpClient.noRetry()`。
- **信任域与容错解析**: OIDC 发现的端点必须留在 `auth.x.ai`，而设备验证页位于一等宿主 `accounts.x.ai`，二者同时受信任；`expires_in` 兼容整数、浮点与字符串形式，避免字段格式漂移丢弃已轮换的令牌对；缺少 `expires_in` 时保持未知，不用 `id_token` 过期时间替代。

### 3. Claude 与非 Codex WebView 兼容约束
- **Claude token 交换端点**: 交换请求发往 `https://claude.ai/v1/oauth/token`（使用 JSON 请求体并附带 `state`，`console.anthropic.com/oauth/code/callback` 仅作为已注册的 `redirect_uri` 标识回传，不直接请求该路径）。
- **人工粘贴回退（仅 Claude）**: 当内嵌 WebView 无法完成跳转时，Claude 控制台会渲染可复制的 `code#state` 文本，因此通过 `manualPasteEnabled` 开放脱敏清洗后的粘贴入口（过滤零宽字符后校验唯一 `#` 与 `state`）。
- **非 Codex 内嵌 WebView 兼容配置（`WebViewAuthScreen`）**:
  - 去掉默认 User-Agent 中的 `; wv` 与 `Version/x.y` 标记以通过 Google 登录与 Cloudflare 检测。
  - `AndroidView` 下固定占满父容器高度，防止 `height: 100dvh` 页面（Kimi）折叠为 0。
  - Kimi 进入 `/code`（跳过会破坏弹窗按钮的重定向页 `/code/console`），并在登录前会写入访客 `kimi-auth`，因此仅在用户点击确认时读取。
  - Claude 授权页要求 `document.hasFocus()` 才启用按钮，加载完成时主动请求焦点。
  - Cookie 捕获页启用软件渲染层以避免 Compose `AndroidView` 硬件层偶发白屏；Google OAuth 页面保留硬件层，因为软件层会纵向压缩长登录页（该软件层兼容为已知平台绕过，跟踪于内部待办清单）。

### 4. 其他厂商额度接口约束
- **bigmodel / z.ai**: `ZaiBalanceClient` 对 HTTP 200 下响应体返回 `1000` / `1001` / `401` 映射为重登错误；`ZaiBalanceMapper` 使用 `BigDecimal` 格式化两位小数以处理 `0E-9` 科学计数法。`ZaiQuotaClient` 与 `GrokBillingClient` 采用 JSON 树防御解析，容忍缺字段与数字/字符串类型漂移。
- **MiniMax**: `current_*_usage_count` 表示剩余额度（`used = total - remaining`），`total_count == 0` 时改用百分比字段；过滤 `status == 3`（无权限能力，避免未订阅功能显示 100% 虚高）。
- **Kimi / Kimi Code**: 周期配额在接口未上报真实周期长度时保持中性周期标签，不伪造周/月时长。
- **遗留类型说明**: `ApiKeyLoginUseCase` 为旧路径保留类型，生产容器统一使用 `SessionLoginUseCase` 执行带边界锁的凭证提交；未经统一边界协议不得重新接入。

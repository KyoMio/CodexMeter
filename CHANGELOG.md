# Changelog

## [0.3.2] - 2026-12-12

### Fixed
- 修复上游 Antigravity 升级 Gemini 4 后，手机端首页 Gemini 额度卡片整体消失的问题：服务端按 User-Agent 版本门控配额数据，`hub/2.15` 及以下版本的摘要响应根本不含 Gemini 分组，UA 升级为 `antigravity/hub/2.39.0` 后 Gemini 5 小时/每周窗口（含真实剩余量与重置倒计时）恢复显示。

## [0.3.1] - 2026-11-28

### Fixed
- 修复切换、重命名或删除账号时，延迟返回的后台刷新结果可能覆盖最新状态的问题。
- 修复切换账号、删除账号或并发重登时，常驻通知偶发展示旧账号内容，或延迟完成的重登覆盖/复活已删账号的问题。
- 修复 Codex 设备码登录遇到 Cloudflare `cf-mitigated` 拦截响应头时静默轮询至超时的问题，改为立即中止并提示。

## [0.3.0] - 2026-11-26

### ⚠️ 风险提示
- 根据近期 Google 的风控策略及社群消息，通过 OAuth 读取额度（如 Antigravity）的行为可能涉嫌违反相关服务条款（ToS），存在触发账号风控的风险，请用户在使用前再三斟酌并自行评估风险。

### Added
- 首页新增紧凑账号选择器，废弃全局「当前账号」概念并统一为「默认账号（最近查看）」；Account 页移除「设为当前」按钮并改显「默认」徽标；常驻通知移除「跟随当前账号」选项并惰性锁定既有默认账号（删除绑定账号后自动重绑并实时刷新通知）。

### Fixed
- 全链路支持 0% / 已耗尽（`Depleted`）配额窗口（覆盖 Antigravity / Claude / Cursor / DeepSeek / Kimi / Kimi Code / MiniMax / z.ai 等全部供应商）：Widget 配置页保持可选并标注已耗尽、微件正常展示 `0%` / `0.00`（`Danger`）、账号页摘要与告警开关不消失、首页状态正确显示红色「已耗尽」而非灰色「暂不可用」、0% 正常触发耗尽告警、24h 趋势图与常驻通知回退不再丢弃耗尽窗口。
- 修复 Antigravity proto3 JSON 省略 `0.0` 时全耗尽摘要丢失 5h/weekly 拆分及 `mergeModels` 误回退 `1.0` / 丢弃耗尽模型的问题。
- 修复账号管理页配额摘要与告警开关在超过 4 个窗口时被截断的问题。

## [0.2.6] - 2026-10-26

### Fixed
- Antigravity 额度抓取与上游 CodexBar 对齐：配额请求注入 project（未 onboard 账号自动走 onboardUser 解析）、User-Agent 改为 Hub 客户端族、主数据源切换到 `retrieveUserQuotaSummary` 分组摘要——修复订阅账号只显示单一窗口、缺每周额度、新模型（如 `gemini-4-argon`）不在列表的问题；`fetchAvailableModels` 作为模型明细回退。
- Antigravity 窗口按上游双 family 展示：Gemini 与 Claude/GPT（含其他模型）各含 5 小时 / 每周窗口，恰好 2×2；模型明细保留在每个窗口内。
- Antigravity 窗口排序改为 family 分组（Gemini 在前），周期识别在文本信号之外增加按重置时间推断的兜底；首页与通知的主窗口改为 Gemini 组内最紧（Gemini 缺席时取 Claude/GPT 组内）。
- 账号卡片额度块改为每行两个的网格布局，展示窗口上限 3 → 4。

## [0.2.5] - 2026-10-25

### Fixed
- Antigravity：所有 Gemini 模型（含 `gemini-4-argon` 等新代号）合并进单一「Gemini」窗口，不再因命名不含 pro/flash 而丢失；100% 耗尽的模型（proto3 响应省略 0.0 值）显示为已用尽而非整桶丢弃；未知模型归入「其他模型」窗口；同一模型多行数据取最低剩余。
- Claude 登录：拒绝授权、会话过期、页面加载失败（如 QUIC 错误）分别给出具体提示，不再无声白屏；回调先校验再拦截，失败不再卡死页面；新增「在浏览器中打开 + 手动粘贴授权码」兜底通道（仅 Claude 显示）。
- Codex 设备码登录：识别 auth.openai.com 的 Cloudflare 挑战页并立即提示「登录请求被 OpenAI 的防护拦截，请更换网络后重试」，不再被当作等待授权而静默轮询至超时。

## [0.2.4] - 2026-10-08

### Added
- 新增 "Kimi Code API" 接入面（providerId `kimi_code`）：在 Kimi Code 控制台创建长期有效的 API Key，选择中国站（`https://api.kimi.com`，默认）或国际站（`https://api.kimi.ai`）后应用内输入即可添加账号，App 调 `GET /coding/v1/usages` 采集 5 小时 / 每周 / 每月额度。比例池优先、计数回退不推断周期；key 加密存储，不进日志与诊断。原有 Kimi Cookie 账号不受影响。

## [0.2.3] - 2026-10-07

### Fixed
- 修复 Kimi 内嵌登录页白屏及重定向后登录窗口无法打开的问题。
- 补充 Kimi 网页会话与路径 Cookie 提取，修复登录后提示未找到会话的问题。
- Kimi 短期额度按接口周期显示；周期不明的长期额度改为“周期额度”，不再误标为周额度。保留实际重置时间、额度数值和已有窗口选择。

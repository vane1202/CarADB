# Changelog

> 注：当前版本仍处于测试验证阶段，未正式发布 V1.0。基础架构与通用 ADB 能力参考并衍生自开源项目 [SkyADB](https://github.com/sky22333/skyadb)。

## [Unreleased] - 2026-12-30

### Added & Changed (车型技术库 V2.0 · A 批)
- **A1 保留样板并重构快速接入**：完整保留 `CA-0001`（2021 款哈弗 H6 国潮版）与 `CA-0002`（2026 款第二代长安 X5 PLUS）的硬件参数、固件、出处与实车验证结论；分开展示整机存储与 `/data` 分区容量；详情页拆分为「快速接入 / 技术档案 / 故障排查 / 实测记录」四标签，按 7 步操作端表与互斥分支组织接入步骤，常驻「结束与恢复」说明，并清除旧版敏感维护口令/拨号暗码，统一改为厂商授权指引。
- **A2 核实并收录新增离线车型档案**：交叉核读原文后新增 `CA-0003`（吉利星越 L）、`CA-0004`（吉利博越 L）、`CA-0005`（吉利星瑞·资料不完整）、`CA-0006`（长安 CS75 PLUS）、`CA-0007`（长安逸动 PLUS·资料不完整）、`CA-0008`（奇瑞艾瑞泽 8）、`CA-0009`（奇瑞瑞虎 8 PLUS·资料不完整）、`CA-0010`（第三代哈弗 H6，与国潮版彻底隔离）及 B 批候选替补 `CA-0011`（第二代长安 CS55 PLUS）。独立标注 USB 与无线证据状态及版本适用性，不编造步骤与实车结果。
- **A3 动态筛选、进度迁移与连接页联动**：根据实际档案动态生成品牌筛选并补充未知车型通用只读帮助；按稳定步骤 ID 与步骤内容版本迁移勾选进度（不按原序号继承概念已变步骤，不清空历史）；首页「前往连接车机 / 返回车型教程」保留选中档案与状态，严格区分「教程进度」与「本次有效会话设备读取结果」（断线/切换设备/旧会话自动清零，部分读取分列成功项与失败项）；内置 8 项高频故障排查并直通脱敏诊断日志。
- **测试修复与补强**：改用稳定语义标识修复 `NavigationUiTest.tabsAnimateAndRapidSwitchingSettlesOnLastTab` 与 `VehicleLibraryUiTest.offlineListSearchFilterDetailTabsStepsAndCopyWork`，新增多品牌检索、进度迁移、会话只读隔离、资产零口令审计及跨页往返等单测与仪测。

## [Unreleased] - 2026-12-27

### Added
- **品牌与 Design System 1.0**：正式采用 Logo A1（自适应前景/背景/单色图标），落地 `CarAdbTheme.colors`、`AppDimens`、`CarAdbCard`、`CarAdbRiskBadge`、`CarAdbStatusBadge`、`CarAdbCommandBlock`。
- **完整 17 页高清设计预览**：补充并归档全部 17 个页面（浅色/深色共 34 张 2× PNG）至 `docs/img/design/` 并接入 `README.md`。
- **构建信息**：新增 `BuildConfig.GIT_COMMIT`，设置页品牌卡区分展示 App 版本、构建号、Git Commit 与 Design System 版本。

### Changed & Fixed
- **P0 AI 风险确认**：`AiViewModel` 接入 `AiDiagnosticRouter.classifyShellRisk`，阻断 R3 高危命令、强制 R2 写入二次确认；确认弹窗支持展开/收起及复制完整 Shell 命令，展示目标设备、修改范围与恢复方案。
- **P0 第三方应用全屏管理**：明确区分当前系统策略、用户待应用策略、写入成功/失败、待实车视觉验证、实车验证通过与已恢复原值状态，新增“确认实车视觉生效”及“软件管家公签版”待研究技术入口。
- **P0 诊断日志清理**：支持结构化日志独立清空及脱敏 JSON/TXT 导出，实车记录清理前支持导出备份且不删除密钥/配置/恢复快照。
- **P1 第三方车机桌面资源库**：核实并补充 6 个开源桌面项目的 GitHub Star 数、最近更新时间、协议与兼容状态，保留 NiSA Launcher（Nissa Launcher）于储备说明。
- **深色模式可读性**：修复 `AiScreen` 中 `enriched-markdown` 列表、引用、代码块与表格在深色模式下的对比度问题。
- **独立仓库**：项目脱离原 fork，建立独立仓库 `vane1202/CarADB` 并明确标注参考项目 `SkyADB`。

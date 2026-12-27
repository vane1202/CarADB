# Changelog

> 注：当前版本仍处于测试验证阶段，未正式发布 V1.0。基础架构与通用 ADB 能力参考并衍生自开源项目 [SkyADB](https://github.com/sky22333/skyadb)。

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

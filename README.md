# CarADB

<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"
       alt="CarADB Logo"
       width="160">
</p>

**CarADB** 是一款专为 Android 车机设计的专业管理、ADB 调试与智能诊断工具，独立维护并面向汽车爱好者、车机改装玩家与技术开发人员。

> **参考与致谢**：本项目已从原项目独立演进为 **CarADB**，其底层 ADB / Fastboot 连接、无线调试、屏幕镜像及基础工具架构参考并衍生自开源项目 **[SkyADB](https://github.com/sky22333/skyadb)**（原名 `sky adb`）。

## 核心功能

- **USB ADB / Fastboot 连接与状态管理**：支持独立 Session ID、USB 授权超时/取消恢复、心跳健康监测与退避重连
- **车机硬件性能诊断**：原生只读采集 CPU、内存、存储（区分物理存储与 `/data` 分区）、进程与 USB 状态
- **车机中心与第三方应用全屏管理**：支持批量管理 `policy_control`、写入前原值自动备份与一键恢复、原厂关键功能保护
- **AI 智能助手与风险分级**：内置诊断能力优先，R0–R3 风险分级与写入操作用户确认
- **车型技术知识库（离线）**：独立建档（如 `CA-0001` 哈弗 H6 Android 8.1、`CA-0002` 长安 X5 PLUS Android 9.0），严格区分代际与实测状态
- **第三方车机桌面资源库（离线）**：收录主流开源车机桌面项目资料与官方本地预览截图
- **结构化诊断日志与脱敏导出**：支持按级别筛选、脱敏 TXT/JSON 导出及独立清理实车测试记录
- **基础 ADB 工具集**：无线配对、局域网发现、应用管理、APK 安装、文件传输、屏幕镜像、虚拟遥控器与 Shell 终端

## 品牌与 UI 规范

- 采用 **CarADB Design System 1.0**（深海军蓝 `#0B1F3A` / 信号薄荷绿 `#00C896` / 纯白 `#FFFFFF`）
- 支持浅色与深色主题，遵循扁平 1dp 描边卡片与等宽数据排版规范

## 技术栈

- Kotlin + Jetpack Compose + Miuix 0.9.4
- Kadb 2.1.5 + kadb-mdns 2.1.4
- scrcpy-server 5.0.1
- Coroutines / Flow / DataStore / OkHttp / Koog / enriched-markdown

详细实现、构建验证、安全边界与参考项目说明见 [项目技术文档](docs/README.md)。

package com.sky22333.skyadb.ai

import com.sky22333.skyadb.command.CommandRisk

enum class BuiltInDiagnosticTopic {
    CPU,
    MEMORY,
    STORAGE,
    PROCESSES,
    APPS,
    DISPLAY,
    USB,
}

data class AiCommandRiskAssessment(
    val command: String,
    val risk: CommandRisk,
    val requiresUserConfirmation: Boolean,
    val blocked: Boolean,
    val reason: String,
)

/**
 * TASK-08: Bridges AI troubleshooting to built-in read-only diagnostics
 * and guards against unverified/high-risk shell commands.
 */
object AiDiagnosticRouter {
    private val r3Patterns = listOf(
        "pm uninstall --user 0",
        "dpm set-device-owner",
        "mount -o rw",
        "rm -rf",
        "dd if=",
        "flash ",
        "su ",
        "su\n",
    )

    private val r2Patterns = listOf(
        "settings put ",
        "settings delete ",
        "pm disable",
        "pm enable",
        "pm uninstall",
        "wm size ",
        "wm density ",
        "reboot",
    )

    fun routeBuiltInCapabilities(prompt: String): List<BuiltInDiagnosticTopic> {
        val lower = prompt.lowercase()
        val topics = mutableListOf<BuiltInDiagnosticTopic>()
        if (listOf("cpu", "卡顿", "负载", "温度", "频率", "核心").any { it in lower }) topics += BuiltInDiagnosticTopic.CPU
        if (listOf("内存", "ram", "mem", "杀后台", "oom").any { it in lower }) topics += BuiltInDiagnosticTopic.MEMORY
        if (listOf("存储", "空间", "data", "容量", "大文件").any { it in lower }) topics += BuiltInDiagnosticTopic.STORAGE
        if (listOf("进程", "pid", "ps", "占用").any { it in lower }) topics += BuiltInDiagnosticTopic.PROCESSES
        if (listOf("应用", "冻结", "停用", "包名", "apk").any { it in lower }) topics += BuiltInDiagnosticTopic.APPS
        if (listOf("全屏", "沉浸", "分辨率", "dpi", "窗口", "桌面", "policy_control").any { it in lower }) topics += BuiltInDiagnosticTopic.DISPLAY
        if (listOf("usb", "otg", "断连", "枚举", "授权", "重连").any { it in lower }) topics += BuiltInDiagnosticTopic.USB
        return topics.distinct()
    }

    fun classifyShellRisk(command: String): AiCommandRiskAssessment {
        val normalized = command.trim().lowercase()
        if (normalized.isEmpty()) {
            return AiCommandRiskAssessment(command, CommandRisk.R3, requiresUserConfirmation = true, blocked = true, reason = "空命令")
        }
        if (r3Patterns.any { it in normalized } || normalized == "su") {
            return AiCommandRiskAssessment(
                command = command,
                risk = CommandRisk.R3,
                requiresUserConfirmation = true,
                blocked = true,
                reason = "涉及 Root、系统卸载或高危写入，已按安全红线阻断。",
            )
        }
        if (r2Patterns.any { it in normalized } || ">" in normalized) {
            return AiCommandRiskAssessment(
                command = command,
                risk = CommandRisk.R2,
                requiresUserConfirmation = true,
                blocked = false,
                reason = "涉及系统状态修改，必须由用户单独确认后方可执行。",
            )
        }
        return AiCommandRiskAssessment(
            command = command,
            risk = CommandRisk.R0,
            requiresUserConfirmation = false,
            blocked = false,
            reason = "只读查询命令。",
        )
    }

    fun buildStructuredDiagnosticContext(
        topics: List<BuiltInDiagnosticTopic>,
        measuredFacts: Map<BuiltInDiagnosticTopic, String>,
    ): String = buildString {
        appendLine("[实测只读数据（内置诊断引擎，不依赖 AI）]")
        if (topics.isEmpty()) {
            appendLine("未命中特定硬件主题，建议先在「性能监控」或「车机中心」执行只读采集。")
        } else {
            topics.forEach { topic ->
                val value = measuredFacts[topic] ?: "暂无实测值（请在连接设备后采集）"
                appendLine("- ${topic.name}: $value")
            }
        }
        append("[边界说明] AI 仅作分析与建议，禁止自动执行写入操作。")
    }
}

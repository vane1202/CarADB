package com.sky22333.skyadb.command

object CommandRegistry {
    private val androidPackageRegex = Regex("""^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$""")

    val specs: List<CommandSpec> = listOf(
        CommandSpec("DEV-01", "枚举 USB/ADB 设备", CommandRisk.R0, "usb.enumerate", "复用现有 USB 枚举"),
        CommandSpec("APP-01", "应用列表", CommandRisk.R0, "pm list packages", "列出已安装包"),
        CommandSpec("APP-02", "第三方应用列表", CommandRisk.R0, "pm list packages -3", "列出用户安装应用"),
        CommandSpec("APP-03", "停用应用列表", CommandRisk.R0, "pm list packages -d", "列出已停用应用"),
        CommandSpec("APP-04", "APK 路径查询", CommandRisk.R0, "pm path <package>", "读取 base/split 路径"),
        CommandSpec("APP-05", "应用详情读取", CommandRisk.R0, "dumpsys package <package>", "按需解析并脱敏"),
        CommandSpec("APP-06", "安装 APK", CommandRisk.R1, "adb.install", "用户选择 APK 并校验包名/SDK/ABI"),
        CommandSpec("APP-07", "同签名替换安装", CommandRisk.R1, "adb.install -r", "保留数据替换安装（不绕过签名）"),
        CommandSpec("APP-08", "停用普通用户应用", CommandRisk.R2, "pm disable-user --user <uid> <package>", "仅限已确认非核心第三方应用", defaultEnabled = false),
        CommandSpec("APP-09", "恢复应用启用状态", CommandRisk.R2, "pm enable --user <uid> <package>", "按原值快照恢复", defaultEnabled = false),
        CommandSpec("APP-10", "卸载普通用户应用", CommandRisk.R2, "adb.uninstall <package>", "需独立确认，禁止用于原厂包", defaultEnabled = false),
        CommandSpec("DISP-01", "读取 policy_control", CommandRisk.R0, "settings get global policy_control", "读取当前沉浸策略"),
        CommandSpec("DISP-02", "检查 global 键存在性", CommandRisk.R0, "settings list global", "主机侧仅提取 policy_control 键存在性"),
        CommandSpec("DISP-03", "查看窗口层级", CommandRisk.R0, "dumpsys window windows", "读取窗口与悬浮层"),
        CommandSpec("DISP-04", "查看显示规格", CommandRisk.R0, "wm size; wm density; dumpsys display", "读取多屏分辨率与密度"),
        CommandSpec("DISP-05", "查看前台任务", CommandRisk.R0, "dumpsys activity activities", "读取当前前台 Activity"),
        CommandSpec("DISP-06", "指定应用沉浸导航", CommandRisk.R2, "settings put global policy_control <merged>", "受控验证模式 + 差异预览 + 原值快照", defaultEnabled = false),
        CommandSpec("DISP-07", "恢复 policy_control 原值", CommandRisk.R2, "settings put global policy_control <original>", "原键存在时精确恢复", defaultEnabled = false),
        CommandSpec("DISP-08", "删除 policy_control 恢复缺失态", CommandRisk.R2, "settings delete global policy_control", "仅原键不存在时执行", defaultEnabled = false),
        CommandSpec("ANIM-01", "读取窗口动画缩放", CommandRisk.R0, "settings get global window_animation_scale", "读取原值"),
        CommandSpec("ANIM-02", "读取过渡动画缩放", CommandRisk.R0, "settings get global transition_animation_scale", "读取原值"),
        CommandSpec("ANIM-03", "读取动画时长缩放", CommandRisk.R0, "settings get global animator_duration_scale", "读取原值"),
        CommandSpec("ANIM-04", "动画三键事务调整", CommandRisk.R2, "settings put global <anim_key> <preset>", "仅限 0 / 0.5 / 1 预设", defaultEnabled = false),
        CommandSpec("ANIM-05", "动画三键事务恢复", CommandRisk.R2, "settings put/delete global <anim_key>", "按原值快照逐键恢复", defaultEnabled = false),
        CommandSpec("SYS-R3-UNINSTALL", "系统应用强制卸载", CommandRisk.R3, "pm uninstall --user 0", "本轮阻止执行", defaultEnabled = false),
        CommandSpec("SYS-R3-DEVICE-OWNER", "设置设备所有者", CommandRisk.R3, "dpm set-device-owner", "本轮阻止执行", defaultEnabled = false),
    )

    private val byId = specs.associateBy { it.id }

    fun find(id: String): CommandSpec? = byId[id]

    fun isValidAndroidPackage(packageName: String): Boolean {
        val trimmed = packageName.trim()
        if (trimmed == "*" || trimmed.equals("apps", ignoreCase = true)) return false
        return androidPackageRegex.matches(trimmed)
    }

    fun isSameSession(expected: CommandSessionContext?, current: CommandSessionContext?): Boolean {
        if (expected == null || current == null) return false
        return expected.sessionId == current.sessionId &&
            expected.deviceKey == current.deviceKey &&
            expected.userId == current.userId
    }
}

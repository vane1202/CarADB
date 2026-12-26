package com.sky22333.skyadb.vehicle.center

import com.sky22333.skyadb.model.AppInfo
import com.sky22333.skyadb.vehicle.VehicleParsers
import com.sky22333.skyadb.vehicle.library.CapabilityStatus

object VehicleCenterParsers {
    private val installerRegex = Regex("""installerPackageName=([^\s]+)""")
    private val versionNameRegex = Regex("""versionName=([^\s]+)""")
    private val windowHeaderRegex = Regex("""Window #\d+\s+Window\{[^\s]+\s+u\d+\s+([^}\s]+)\}:""")
    private val displayIdRegex = Regex("""mDisplayId=(\d+)""")
    private val packageRegex = Regex("""package=([a-zA-Z0-9_.-]+)""")
    private val typeRegex = Regex("""ty=([A-Z0-9_]+)""")
    private val frameRegex = Regex("""frame=\[([^\]]+)\]\[([^\]]+)\]""")
    private val vsysuiRegex = Regex("""mSystemUiVisibility=0x[0-9a-fA-F]+|vsysui=([^\n]+)""")
    private val resumedActivityRegex = Regex("""(?:mResumedActivity|mFocusedActivity):\s+ActivityRecord\{[^\s]+\s+u\d+\s+([^\s}]+)""")

    private data class AppRule(
        val keywords: List<String>,
        val protection: VehicleAppProtection,
        val purpose: String,
        val note: String,
    )

    private val appRules = listOf(
        AppRule(
            keywords = listOf("ecall", "emergency", "sos"),
            protection = VehicleAppProtection.PROTECTED_CORE,
            purpose = "紧急呼叫 / 安全救援",
            note = "涉及行车安全与法规要求，默认严格保护，禁止精简或停用。",
        ),
        AppRule(
            keywords = listOf("com.android.car", "com.chinatsp.settings"),
            protection = VehicleAppProtection.PROTECTED_CORE,
            purpose = "车载系统框架 / 原厂设置",
            note = "长安原厂车载服务与设置核心组件，默认严格保护，禁止停用或替换。",
        ),
        AppRule(
            keywords = listOf("cn.loopon.app.navi"),
            protection = VehicleAppProtection.PROTECTED_CORE,
            purpose = "原厂导航主页",
            note = "原厂 HOME 候选与核心导航组件，默认保护，防止失去原厂回退入口。",
        ),
        AppRule(
            keywords = listOf("spacecab", "eaglepilot", "blekey", "btkey"),
            protection = VehicleAppProtection.PROTECTED_CORE,
            purpose = "空调 / 智驾 / 蓝牙钥匙等原厂组件",
            note = "原厂车身与安全控制组件，默认严格保护。",
        ),
        AppRule(
            keywords = listOf("reverse", "rearcam", "avm", "surround", "360cam"),
            protection = VehicleAppProtection.PROTECTED_CORE,
            purpose = "倒车影像 / 全景环视",
            note = "核心驾驶辅助组件，默认严格保护，禁止停用或修改显示策略。",
        ),
        AppRule(
            keywords = listOf("hvac", "climate", "aircondition", "accontrol"),
            protection = VehicleAppProtection.PROTECTED_CORE,
            purpose = "空调与座舱控制",
            note = "车控联动组件，默认保护。",
        ),
        AppRule(
            keywords = listOf("canbus", "carsetting", "vehiclecontrol", "carctrl", "mcu"),
            protection = VehicleAppProtection.PROTECTED_CORE,
            purpose = "车辆控制 / CAN 总线服务",
            note = "底层车控与工程通信组件，默认保护。",
        ),
        AppRule(
            keywords = listOf("engineer", "factory", "engmode"),
            protection = VehicleAppProtection.PROTECTED_CORE,
            purpose = "工程模式 / 诊断入口",
            note = "维护与调试关键入口，默认保护，防止失去恢复通道。",
        ),
        AppRule(
            keywords = listOf("iflytek", "aispeech", "txz", "voice", "speech"),
            protection = VehicleAppProtection.PROTECTED_CORE,
            purpose = "原车语音交互",
            note = "高频语音与方向盘按键联动组件，默认保护。",
        ),
        AppRule(
            keywords = listOf("bluetooth", "btphone", "dialer"),
            protection = VehicleAppProtection.PROTECTED_CORE,
            purpose = "蓝牙 / 车载电话",
            note = "通话与音频路由核心组件，默认保护。",
        ),
        AppRule(
            keywords = listOf("systemui", "inputmethod", "launcher3", "packageinstaller"),
            protection = VehicleAppProtection.PROTECTED_CORE,
            purpose = "系统界面 / 输入法 / 安装器",
            note = "基础系统框架组件，默认保护。",
        ),
        AppRule(
            keywords = listOf("dudu", "carlauncher", "pudding"),
            protection = VehicleAppProtection.KNOWN_OPTIONAL,
            purpose = "第三方车机桌面",
            note = "可选桌面扩展；测试时建议保留原厂桌面回退路径。",
        ),
        AppRule(
            keywords = listOf("autonavi", "amap", "baidu.navi", "baidumap"),
            protection = VehicleAppProtection.KNOWN_OPTIONAL,
            purpose = "地图导航",
            note = "常用导航应用；精简或替换前需确认原车语音跳转依赖。",
        ),
        AppRule(
            keywords = listOf("qqmusic", "netease.cloudmusic", "kugou", "kuwo"),
            protection = VehicleAppProtection.KNOWN_OPTIONAL,
            purpose = "在线音乐媒体",
            note = "媒体娱乐应用；若出现弹窗裁切，先排查 DPI 与 policy_control。",
        ),
    )

    fun classifyApp(app: AppInfo): ClassifiedVehicleApp {
        val pkgLower = app.packageName.lowercase()
        val nameLower = app.label.lowercase()
        val matched = appRules.firstOrNull { rule ->
            rule.keywords.any { kw -> kw in pkgLower || kw in nameLower }
        }
        return when {
            matched != null -> ClassifiedVehicleApp(
                packageName = app.packageName,
                appName = app.label,
                enabled = app.enabled,
                isSystemApp = app.isSystem,
                protection = matched.protection,
                purposeLabel = matched.purpose,
                evidenceStatus = if (matched.protection == VehicleAppProtection.PROTECTED_CORE) {
                    CapabilityStatus.OBSERVED
                } else {
                    CapabilityStatus.REPORTED
                },
                evidenceNote = matched.note,
            )
            app.packageName == "android" || app.packageName.startsWith("com.android.") -> ClassifiedVehicleApp(
                packageName = app.packageName,
                appName = app.label,
                enabled = app.enabled,
                isSystemApp = app.isSystem,
                protection = VehicleAppProtection.PROTECTED_CORE,
                purposeLabel = "Android 系统核心组件",
                evidenceStatus = CapabilityStatus.OBSERVED,
                evidenceNote = "系统底层包，默认保护。",
            )
            else -> ClassifiedVehicleApp(
                packageName = app.packageName,
                appName = app.label,
                enabled = app.enabled,
                isSystemApp = app.isSystem,
                protection = VehicleAppProtection.UNKNOWN_PROTECTED,
                purposeLabel = "依赖不明组件",
                evidenceStatus = CapabilityStatus.UNKNOWN,
                evidenceNote = "用途与车辆依赖关系尚未核验，默认保护，不得自动精简。",
            )
        }
    }

    fun parsePermissionHelper(
        displayName: String,
        packageName: String,
        installed: Boolean,
        dumpsysPackageOutput: String?,
        psOutput: String?,
    ): PermissionHelperStatus {
        if (!installed) {
            return PermissionHelperStatus(
                displayName = displayName,
                packageName = packageName,
                installed = false,
                installerSource = null,
                versionName = null,
                serviceRunning = false,
                verifiedForManualEntry = false,
                statusNote = "未安装该包，不提供入口。",
            )
        }
        val dump = dumpsysPackageOutput.orEmpty()
        val installer = installerRegex.find(dump)?.groupValues?.getOrNull(1)?.takeUnless { it == "null" }
        val versionName = versionNameRegex.find(dump)?.groupValues?.getOrNull(1)
        val running = psOutput.orEmpty().lineSequence().any { packageName in it }
        val hasSource = !installer.isNullOrBlank() || dump.contains("codePath=")
        val verified = hasSource && running
        val note = when {
            verified -> "已确认包名、来源（${installer ?: "系统/本地"}）及运行服务，可手动打开。"
            hasSource -> "已确认包名与来源（${installer ?: "系统/本地"}），但后台服务未运行，暂不提供自动入口。"
            else -> "未能确认安装来源与服务状态，按安全规则不提供入口。"
        }
        return PermissionHelperStatus(
            displayName = displayName,
            packageName = packageName,
            installed = true,
            installerSource = installer,
            versionName = versionName,
            serviceRunning = running,
            verifiedForManualEntry = verified,
            statusNote = note,
        )
    }

    fun parseSettingValue(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return null
        return trimmed
    }

    fun buildDisplayDiagnostics(
        windowAnim: String?,
        transitionAnim: String?,
        animatorDuration: String?,
        policyControl: String?,
        wmSizeOutput: String?,
        wmDensityOutput: String?,
        sampledAtMillis: Long,
    ): DisplayPolicyDiagnostics {
        val size = wmSizeOutput?.let(VehicleParsers::size)
        val density = wmDensityOutput?.let(VehicleParsers::density)
        val policy = parseSettingValue(policyControl)
        val warnings = mutableListOf<String>()
        if (policy != null && policy.contains("immersive", ignoreCase = true)) {
            warnings += "检测到全局/局部沉浸策略（$policy），可能导致应用设置弹窗裁切或偏移，排查根因前切勿盲目覆盖。"
        }
        if (size?.physical != null && size.overridden != null && size.physical != size.overridden) {
            warnings += "屏幕分辨率存在覆盖值（物理 ${size.physical} vs 覆盖 ${size.overridden}），可能影响第三方应用布局。"
        }
        if (density?.physical != null && density.overridden != null && density.physical != density.overridden) {
            warnings += "屏幕 DPI 存在覆盖值（物理 ${density.physical} vs 覆盖 ${density.overridden}）。"
        }
        return DisplayPolicyDiagnostics(
            windowAnimationScale = parseSettingValue(windowAnim),
            transitionAnimationScale = parseSettingValue(transitionAnim),
            animatorDurationScale = parseSettingValue(animatorDuration),
            policyControl = policy,
            physicalSize = size?.physical,
            overrideSize = size?.overridden,
            physicalDensity = density?.physical,
            overrideDensity = density?.overridden,
            warnings = warnings,
            sampledAtMillis = sampledAtMillis,
        )
    }

    fun parsePermissionPosture(
        idOutput: String?,
        debuggable: String?,
        buildType: String?,
        buildTags: String?,
        adbSecure: String?,
        selinuxMode: String?,
        suLsOutput: String?,
        sampledAtMillis: Long,
    ): PermissionPosture {
        val suPresent = when {
            suLsOutput == null -> null
            suLsOutput.contains("No such file", ignoreCase = true) -> false
            suLsOutput.contains("/system/xbin/su") || suLsOutput.contains("/system/bin/su") -> true
            else -> false
        }
        return PermissionPosture(
            shellIdentity = parseSettingValue(idOutput),
            debuggable = parseSettingValue(debuggable),
            buildType = parseSettingValue(buildType),
            buildTags = parseSettingValue(buildTags),
            adbSecure = parseSettingValue(adbSecure),
            selinuxMode = parseSettingValue(selinuxMode),
            suBinaryPresent = suPresent,
            sampledAtMillis = sampledAtMillis,
        )
    }

    fun parseLauncherDisplayDiagnostics(
        resolveHomeOutput: String?,
        queryHomeOutput: String?,
        dumpsysWindowsOutput: String?,
        dumpsysActivitiesOutput: String?,
        sampledAtMillis: Long,
    ): LauncherDisplayDiagnostics {
        val resolvedHome = resolveHomeOutput?.lineSequence()
            ?.map(String::trim)
            ?.lastOrNull { it.contains('/') && !it.startsWith("priority", ignoreCase = true) }
        val homeCandidates = queryHomeOutput?.lineSequence()
            ?.map(String::trim)
            ?.filter { it.contains('/') && !it.startsWith("Activity", ignoreCase = true) }
            ?.distinct()
            ?.toList()
            .orEmpty()
        val foreground = resumedActivityRegex.find(dumpsysActivitiesOutput.orEmpty())
            ?.groupValues?.getOrNull(1)

        val windowsText = dumpsysWindowsOutput.orEmpty()
        val blocks = windowsText.split(Regex("""(?=Window #\d+\s+Window\{)"""))
            .filter { it.trimStart().startsWith("Window #") }

        val parsedWindows = blocks.mapNotNull { block ->
            val name = windowHeaderRegex.find(block)?.groupValues?.getOrNull(1) ?: return@mapNotNull null
            val pkg = packageRegex.find(block)?.groupValues?.getOrNull(1)
                ?: name.substringBefore('/').takeIf { '.' in it }
            val displayId = displayIdRegex.find(block)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val winType = typeRegex.find(block)?.groupValues?.getOrNull(1)
            val frameMatch = frameRegex.find(block)
            val frame = frameMatch?.let { "[${it.groupValues[1]}][${it.groupValues[2]}]" }
            val visible = when {
                "isVisible=true" in block || "mHasSurface=true" in block -> true
                "isVisible=false" in block -> false
                else -> null
            }
            val isOverlay = winType == "APPLICATION_OVERLAY" ||
                "TopRightStatusBar" in name ||
                "ShieldSwipe" in name ||
                "mSwipeView" in name
            WindowLayerInfo(
                windowName = name,
                packageName = pkg,
                displayId = displayId,
                frame = frame,
                windowType = winType,
                isOverlay = isOverlay,
                isVisible = visible,
            )
        }

        val overlayWindows = parsedWindows.filter { it.isOverlay }
        val mainWindow = parsedWindows.firstOrNull { !it.isOverlay && it.windowType == "BASE_APPLICATION" }
            ?: parsedWindows.firstOrNull { !it.isOverlay }
        val immersiveFlags = vsysuiRegex.find(windowsText)?.value?.trim()
        val mainSize = mainWindow?.frame?.let { frame ->
            val nums = Regex("""\d+""").findAll(frame).mapNotNull { it.value.toIntOrNull() }.toList()
            if (nums.size == 4) "${nums[2] - nums[0]}x${nums[3] - nums[1]}" else null
        }
        val mainFullscreen = immersiveFlags?.contains("IMMERSIVE", ignoreCase = true) == true ||
            immersiveFlags?.contains("FULLSCREEN", ignoreCase = true) == true

        return LauncherDisplayDiagnostics(
            resolvedHome = resolvedHome,
            homeCandidates = homeCandidates,
            foregroundActivity = foreground,
            mainWindowSize = mainSize,
            mainWindowFullscreen = mainFullscreen,
            immersiveFlags = immersiveFlags,
            overlayWindows = overlayWindows,
            visualOverlayReviewPending = overlayWindows.isNotEmpty(),
            sampledAtMillis = sampledAtMillis,
        )
    }
}

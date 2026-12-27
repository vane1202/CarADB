package com.sky22333.skyadb.vehicle.center

import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.vehicle.VehicleParsers
import com.sky22333.skyadb.vehicle.library.ConnectedDeviceIdentity
import com.sky22333.skyadb.vehicle.library.VehicleLibraryMatcher
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleMatchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class VehicleCenterProber(
    private val adbRepository: AdbRepository,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) {
    private val hardwareProber = HardwareExtendedProber(adbRepository, clockMillis)
    private val knownHelpers = listOf(
        "权限狗 (PermissionDog)" to "com.web1n.permissiondog",
        "AppOps" to "rikka.appops",
        "Shizuku" to "moe.shizuku.privileged.api",
        "Scene5 (只读检测·不执行 up.sh)" to "com.omarea.vtools",
        "小黑屋 (只读检测·不执行 demon.sh)" to "web1n.stopapp",
    )

    suspend fun probe(
        sessionId: String?,
        libraryProfiles: List<VehicleLibraryProfile>,
    ): VehicleCenterSnapshot = withContext(Dispatchers.IO) {
        val warnings = mutableListOf<String>()

        val manufacturer = readProp("ro.product.manufacturer")
        val model = readProp("ro.product.model")
        val device = readProp("ro.product.device")
        val androidRelease = readProp("ro.build.version.release")
        val sdk = readProp("ro.build.version.sdk")?.toIntOrNull()
        val boardPlatform = readProp("ro.board.platform")
        val hardware = readProp("ro.hardware")

        val userCount = when (val usersRes = adbRepository.listUsers()) {
            is AdbOperationResult.Success -> usersRes.data.size
            is AdbOperationResult.Failure -> null
        }

        val match = VehicleLibraryMatcher.match(
            connected = ConnectedDeviceIdentity(
                manufacturer = manufacturer,
                model = model,
                device = device,
                androidRelease = androidRelease,
                sdk = sdk,
            ),
            profiles = libraryProfiles,
        )
        val matchedCandidate = when (match) {
            is VehicleMatchResult.Matched -> match.candidate
            is VehicleMatchResult.PossibleMatches -> match.candidates.firstOrNull()
            else -> null
        }

        val capabilityNotes = buildList {
            if (sdk != null) {
                if (sdk >= 30) add("API $sdk：支持现代权限与作用域存储隔离。")
                else if (sdk >= 26) add("API $sdk：支持运行时权限与 AppOps，车机固件可能定制后台策略。")
                else add("API $sdk：较旧 Android 版本，部分现代命令可能受限。")
            }
            if ((userCount ?: 0) > 1) {
                add("检测到 $userCount 个系统用户，应用管理与权限操作需区分用户上下文。")
            }
            if (!boardPlatform.isNullOrBlank()) {
                add("主板平台：$boardPlatform（硬件：${hardware ?: "未提供"}）")
            }
        }

        val probe = FirmwareCapabilityProbe(
            manufacturer = manufacturer,
            model = model,
            device = device,
            androidRelease = androidRelease,
            sdk = sdk,
            boardPlatform = boardPlatform,
            hardware = hardware,
            userCount = userCount,
            matchedProfileId = matchedCandidate?.profile?.id,
            matchedProfileTitle = matchedCandidate?.profile?.displayTitle,
            matchKind = matchedCandidate?.kind,
            capabilityNotes = capabilityNotes,
        )

        val appsResult = adbRepository.listPackages()
        val apps = when (appsResult) {
            is AdbOperationResult.Success -> appsResult.data
            is AdbOperationResult.Failure -> {
                warnings += "应用列表读取失败：${appsResult.message}"
                emptyList()
            }
        }
        val classifiedApps = apps.map(VehicleCenterParsers::classifyApp)
            .sortedWith(compareBy<ClassifiedVehicleApp> { it.protection }.thenBy { it.packageName })

        val installedPkgSet = apps.map { it.packageName }.toSet()
        val psOutput = readShellOutput("ps -A")
        val permissionHelpers = knownHelpers.map { (displayName, pkg) ->
            val installed = pkg in installedPkgSet
            val dump = if (installed) readShellOutput("dumpsys package $pkg") else null
            VehicleCenterParsers.parsePermissionHelper(
                displayName = displayName,
                packageName = pkg,
                installed = installed,
                dumpsysPackageOutput = dump,
                psOutput = psOutput,
            )
        }

        val diagTime = clockMillis()
        val permissionPosture = VehicleCenterParsers.parsePermissionPosture(
            idOutput = readShellOutput("id"),
            debuggable = readProp("ro.debuggable"),
            buildType = readProp("ro.build.type"),
            buildTags = readProp("ro.build.tags"),
            adbSecure = readProp("ro.adb.secure"),
            selinuxMode = readShellOutput("getenforce"),
            suLsOutput = readShellOutput("ls /system/xbin/su"),
            sampledAtMillis = diagTime,
        )

        val launcherDiagnostics = VehicleCenterParsers.parseLauncherDisplayDiagnostics(
            resolveHomeOutput = readShellOutput("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"),
            queryHomeOutput = readShellOutput("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME"),
            dumpsysWindowsOutput = readShellOutput("dumpsys window windows"),
            dumpsysActivitiesOutput = readShellOutput("dumpsys activity activities"),
            sampledAtMillis = diagTime,
        )

        val windowAnim = readShellOutput("settings get global window_animation_scale")
        val transitionAnim = readShellOutput("settings get global transition_animation_scale")
        val animatorDuration = readShellOutput("settings get global animator_duration_scale")
        val policyControlRaw = readShellOutput("settings get global policy_control")
        val globalListRaw = readShellOutput("settings list global")
        val keyPresence = PolicyControlEngine.hasPolicyControlKey(globalListRaw)
        val parsedPolicy = PolicyControlEngine.parse(policyControlRaw, keyPresence)
        val deviceKey = listOfNotNull(manufacturer, model, device).joinToString("|").ifBlank { "unknown" }

        val policySnapshot = PolicyControlSnapshot(
            sessionId = sessionId.orEmpty(),
            deviceKey = deviceKey,
            rawValue = policyControlRaw?.trim(),
            keyPresence = keyPresence,
            parsed = parsedPolicy,
            capturedAtMillis = diagTime,
        )

        val animationSnapshot = AnimationScaleSnapshot(
            windowScale = VehicleCenterParsers.parseSettingValue(windowAnim),
            transitionScale = VehicleCenterParsers.parseSettingValue(transitionAnim),
            animatorScale = VehicleCenterParsers.parseSettingValue(animatorDuration),
            capturedAtMillis = diagTime,
        )

        val displayDiagnostics = VehicleCenterParsers.buildDisplayDiagnostics(
            windowAnim = windowAnim,
            transitionAnim = transitionAnim,
            animatorDuration = animatorDuration,
            policyControl = policyControlRaw,
            wmSizeOutput = readShellOutput("wm size"),
            wmDensityOutput = readShellOutput("wm density"),
            sampledAtMillis = diagTime,
        )

        val extendedHardware = hardwareProber.probe()

        VehicleCenterSnapshot(
            sessionId = sessionId,
            sampledAtMillis = clockMillis(),
            probe = probe,
            extendedHardware = extendedHardware,
            permissionPosture = permissionPosture,
            launcherDiagnostics = launcherDiagnostics,
            policySnapshot = policySnapshot,
            animationSnapshot = animationSnapshot,
            classifiedApps = classifiedApps,
            permissionHelpers = permissionHelpers,
            displayDiagnostics = displayDiagnostics,
            warnings = warnings,
        )
    }

    private suspend fun readProp(name: String): String? =
        readShellOutput("getprop $name")?.let(VehicleParsers::property)

    private suspend fun readShellOutput(command: String): String? {
        return when (val res = adbRepository.runShell(command, timeoutMillis = 4_000)) {
            is AdbOperationResult.Success -> if (res.data.exitCode == 0) res.data.output else null
            is AdbOperationResult.Failure -> null
        }
    }
}

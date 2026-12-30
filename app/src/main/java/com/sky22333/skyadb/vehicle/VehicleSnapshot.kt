package com.sky22333.skyadb.vehicle

enum class VehicleQuery(val command: String) {
    MANUFACTURER("getprop ro.product.manufacturer"),
    MODEL("getprop ro.product.model"),
    DEVICE("getprop ro.product.device"),
    ANDROID_VERSION("getprop ro.build.version.release"),
    SDK("getprop ro.build.version.sdk"),
    ABI_LIST("getprop ro.product.cpu.abilist"),
    BOARD_PLATFORM("getprop ro.board.platform"),
    HARDWARE("getprop ro.hardware"),
    CPU_PRESENT("cat /sys/devices/system/cpu/present"),
    MEMORY("cat /proc/meminfo"),
    STORAGE("df -k /data"),
    SIZE("wm size"),
    DENSITY("wm density"),
    CURRENT_USER("am get-current-user"),
    DISABLED_PACKAGES("pm list packages -d"),
    POLICY_CONTROL("settings get global policy_control"),
}

enum class VehicleError { DENIED, TIMEOUT, FAILED, INVALID, UNAVAILABLE }

enum class VehicleProfile { H6, H6_UNVERIFIED, GENERIC }

object VehicleMatcher {
    fun match(manufacturer: String?, model: String?, device: String?, sdk: Int?): VehicleProfile {
        val h6 = manufacturer?.trim().equals("Great_Wall", ignoreCase = true) &&
            model?.trim().equals("Motors-CQ9056", ignoreCase = true) &&
            device?.trim().equals("g6sa", ignoreCase = true)
        return when {
            !h6 -> VehicleProfile.GENERIC
            sdk == 27 -> VehicleProfile.H6
            else -> VehicleProfile.H6_UNVERIFIED
        }
    }
}

data class DataStorage(val totalKiB: Long, val usedKiB: Long, val availableKiB: Long)

data class VehicleSnapshot(
    val manufacturer: String? = null,
    val model: String? = null,
    val device: String? = null,
    val androidVersion: String? = null,
    val sdk: Int? = null,
    val abiList: String? = null,
    val boardPlatform: String? = null,
    val hardware: String? = null,
    val presentCores: Int? = null,
    val memoryTotal: String? = null,
    val memoryAvailable: String? = null,
    val storage: DataStorage? = null,
    val physicalSize: String? = null,
    val overrideSize: String? = null,
    val physicalDensity: Int? = null,
    val overrideDensity: Int? = null,
    val currentUser: Int? = null,
    val disabledPackageCount: Int? = null,
    val policyControl: String? = null,
    val capturedAtMillis: Long = 0,
    val elapsedMillis: Long = 0,
    val sessionId: Long? = null,
    // Other fields come directly from their corresponding fixed query.
    val fromDeviceInfo: Set<VehicleQuery> = emptySet(),
    val errors: Map<VehicleQuery, VehicleError> = emptyMap(),
) {
    val profile = VehicleMatcher.match(manufacturer, model, device, sdk)

    /** Only typed metrics and strictly formatted numbers leave the detail view. */
    fun redactedSummary(): String = buildList {
        add("profile=$profile")
        androidVersion?.takeIf { it.matches(Regex("""[0-9]{1,2}(?:\.[0-9]{1,2}){0,2}""")) }
            ?.let { add("Android=$it") }
        sdk?.let { add("SDK=$it") }
        presentCores?.let { add("cpu.present=$it") }
        storage?.let { add("data.total=${it.totalKiB} KiB") }
        val size = Regex("[1-9][0-9]{0,4}x[1-9][0-9]{0,4}")
        physicalSize?.takeIf(size::matches)?.let { add("size=$it") }
        overrideSize?.takeIf(size::matches)?.let { add("size.override=$it") }
        physicalDensity?.let { add("density=$it dpi") }
        overrideDensity?.let { add("density.override=$it dpi") }
        disabledPackageCount?.let { add("packages.disabled=$it") }
        errors.forEach { (field, error) -> add("$field=$error") }
    }.joinToString("\n")
}

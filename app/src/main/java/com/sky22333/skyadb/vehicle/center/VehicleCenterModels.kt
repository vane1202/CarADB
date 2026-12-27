package com.sky22333.skyadb.vehicle.center

import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.VehicleMatchKind

enum class VehicleAppProtection {
    PROTECTED_CORE,
    KNOWN_OPTIONAL,
    UNKNOWN_PROTECTED,
}

enum class VehicleAppFilter {
    ALL,
    PROTECTED_CORE,
    KNOWN_OPTIONAL,
    UNKNOWN_PROTECTED,
}

data class ClassifiedVehicleApp(
    val packageName: String,
    val appName: String,
    val enabled: Boolean,
    val isSystemApp: Boolean,
    val protection: VehicleAppProtection,
    val purposeLabel: String,
    val evidenceStatus: CapabilityStatus,
    val evidenceNote: String,
)

data class PermissionHelperStatus(
    val displayName: String,
    val packageName: String,
    val installed: Boolean,
    val installerSource: String?,
    val versionName: String?,
    val serviceRunning: Boolean,
    val verifiedForManualEntry: Boolean,
    val statusNote: String,
)

data class DisplayPolicyDiagnostics(
    val windowAnimationScale: String?,
    val transitionAnimationScale: String?,
    val animatorDurationScale: String?,
    val policyControl: String?,
    val physicalSize: String?,
    val overrideSize: String?,
    val physicalDensity: Int?,
    val overrideDensity: Int?,
    val warnings: List<String>,
    val sampledAtMillis: Long,
)

data class FirmwareCapabilityProbe(
    val manufacturer: String?,
    val model: String?,
    val device: String?,
    val androidRelease: String?,
    val sdk: Int?,
    val boardPlatform: String?,
    val hardware: String?,
    val userCount: Int?,
    val matchedProfileId: String?,
    val matchedProfileTitle: String?,
    val matchKind: VehicleMatchKind?,
    val capabilityNotes: List<String>,
)

data class PermissionPosture(
    val shellIdentity: String?,
    val debuggable: String?,
    val buildType: String?,
    val buildTags: String?,
    val adbSecure: String?,
    val selinuxMode: String?,
    val suBinaryPresent: Boolean?,
    val sampledAtMillis: Long,
)

data class WindowLayerInfo(
    val windowName: String,
    val packageName: String?,
    val displayId: Int?,
    val frame: String?,
    val windowType: String?,
    val isOverlay: Boolean,
    val isVisible: Boolean?,
)

data class LauncherDisplayDiagnostics(
    val resolvedHome: String?,
    val homeCandidates: List<String>,
    val foregroundActivity: String?,
    val mainWindowSize: String?,
    val mainWindowFullscreen: Boolean,
    val immersiveFlags: String?,
    val overlayWindows: List<WindowLayerInfo>,
    val visualOverlayReviewPending: Boolean,
    val sampledAtMillis: Long,
)

data class VehicleCenterSnapshot(
    val sessionId: String?,
    val sampledAtMillis: Long,
    val probe: FirmwareCapabilityProbe,
    val extendedHardware: ExtendedHardwareDiagnostics,
    val permissionPosture: PermissionPosture,
    val launcherDiagnostics: LauncherDisplayDiagnostics,
    val policySnapshot: PolicyControlSnapshot,
    val animationSnapshot: AnimationScaleSnapshot,
    val classifiedApps: List<ClassifiedVehicleApp>,
    val permissionHelpers: List<PermissionHelperStatus>,
    val displayDiagnostics: DisplayPolicyDiagnostics,
    val warnings: List<String> = emptyList(),
)

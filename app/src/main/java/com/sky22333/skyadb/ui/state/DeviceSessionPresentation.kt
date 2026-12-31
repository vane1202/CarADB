package com.sky22333.skyadb.ui.state

import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.model.AdbLinkKind
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.vehicle.VehicleProfile
import com.sky22333.skyadb.vehicle.VehicleReadPhase
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.library.ConnectedDeviceIdentity
import com.sky22333.skyadb.vehicle.library.VehicleLibraryMatcher
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleMatchKind
import com.sky22333.skyadb.vehicle.library.VehicleMatchResult

/**
 * Axis 1: Transport/session connection state, strictly independent from vehicle match & probe read.
 */
enum class ConnectionStatusKind {
    DISCONNECTED,
    CONNECTING,
    AUTH_FAILED,
    LOST_OR_DISCONNECTED,
    CONNECTED_ADB,
    CONNECTED_FASTBOOT,
}

enum class TransportLinkKind {
    NONE,
    USB_ADB,
    USB_FASTBOOT,
    WIFI_ADB,
}

/**
 * Axis 2: Vehicle profile identification state.
 * Possible matches and legacy H6 clues are never promoted to confirmed matches.
 */
enum class VehicleMatchStatusKind {
    NONE,
    CATALOG_LOADING,
    PENDING_IDENTITY,
    MATCHED_EXACT,
    MATCHED_FIRMWARE_UNVERIFIED,
    POSSIBLE_CANDIDATES,
    UNMATCHED,
}

data class VehicleCandidateSummary(
    val profileId: String,
    val profileTitle: String,
)

data class VehicleMatchPresentation(
    val kind: VehicleMatchStatusKind = VehicleMatchStatusKind.NONE,
    val confirmedProfileId: String? = null,
    val confirmedProfileTitle: String? = null,
    val candidates: List<VehicleCandidateSummary> = emptyList(),
    val hasLegacyH6Clue: Boolean = false,
) {
    val isConfirmedMatch: Boolean
        get() = kind == VehicleMatchStatusKind.MATCHED_EXACT ||
            kind == VehicleMatchStatusKind.MATCHED_FIRMWARE_UNVERIFIED
}

/**
 * Axis 3: Session-scoped read-only probe state.
 */
enum class VehicleReadStatusKind {
    NOT_CONNECTED,
    IDLE,
    REFRESHING,
    READY_SUCCESS,
    READY_PARTIAL,
    READY_NO_VALID_FIELDS,
    FAILED,
}

data class VehicleReadPresentation(
    val kind: VehicleReadStatusKind = VehicleReadStatusKind.NOT_CONNECTED,
    val activeSessionId: Long? = null,
    val snapshot: VehicleSnapshot? = null,
    val capturedAtMillis: Long? = null,
    val lastSuccessfulAtMillis: Long? = null,
    val failedAtMillis: Long? = null,
    val failureReason: String? = null,
    val succeededFieldCount: Int = 0,
    val failedFieldCount: Int = 0,
) {
    val hasLiveData: Boolean
        get() = kind == VehicleReadStatusKind.READY_SUCCESS ||
            kind == VehicleReadStatusKind.READY_PARTIAL

    val hasHistoricalSuccess: Boolean
        get() = lastSuccessfulAtMillis != null && lastSuccessfulAtMillis > 0L &&
            (kind == VehicleReadStatusKind.REFRESHING || kind == VehicleReadStatusKind.FAILED)
}

data class DeviceSessionPresentation(
    val connectionKind: ConnectionStatusKind = ConnectionStatusKind.DISCONNECTED,
    val linkKind: TransportLinkKind = TransportLinkKind.NONE,
    val deviceDisplayName: String? = null,
    val match: VehicleMatchPresentation = VehicleMatchPresentation(),
    val read: VehicleReadPresentation = VehicleReadPresentation(),
) {
    val isConnected: Boolean
        get() = connectionKind == ConnectionStatusKind.CONNECTED_ADB ||
            connectionKind == ConnectionStatusKind.CONNECTED_FASTBOOT

    val isAdbConnected: Boolean
        get() = connectionKind == ConnectionStatusKind.CONNECTED_ADB

    val isFastboot: Boolean
        get() = connectionKind == ConnectionStatusKind.CONNECTED_FASTBOOT

    val allowsAdbActions: Boolean
        get() = isAdbConnected

    val allowsRebootControl: Boolean
        get() = isConnected
}

object DeviceSessionPresentationMapper {
    private val placeholderValues = setOf("unknown", "未知", "n/a", "null", "none", "-", "--", "—")

    private fun clean(value: String?): String? {
        val trimmed = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
        return if (trimmed.lowercase() in placeholderValues) null else trimmed
    }

    fun formatValueOrDash(value: String?): String {
        val cleaned = clean(value)
        return cleaned ?: "—"
    }

    fun formatIntOrDash(value: Int?): String = value?.toString() ?: "—"

    fun formatLongOrDash(value: Long?): String = value?.toString() ?: "—"

    fun resolveLinkKind(
        sessionKind: AdbSessionKind,
        fallbackLinkKind: AdbLinkKind? = null,
    ): TransportLinkKind = when (sessionKind) {
        AdbSessionKind.UsbAdb -> TransportLinkKind.USB_ADB
        AdbSessionKind.UsbFastboot -> TransportLinkKind.USB_FASTBOOT
        AdbSessionKind.Wifi -> TransportLinkKind.WIFI_ADB
        AdbSessionKind.None -> when (fallbackLinkKind) {
            AdbLinkKind.UsbOtg -> TransportLinkKind.USB_ADB
            AdbLinkKind.Wifi -> TransportLinkKind.WIFI_ADB
            null -> TransportLinkKind.NONE
        }
    }

    fun resolveConnectionKind(
        isConnecting: Boolean,
        isAuthFailed: Boolean,
        isLostOrDisconnected: Boolean,
        connectionState: ConnectionState,
        sessionKind: AdbSessionKind,
    ): ConnectionStatusKind = when {
        sessionKind == AdbSessionKind.UsbFastboot && connectionState == ConnectionState.Connected ->
            ConnectionStatusKind.CONNECTED_FASTBOOT
        connectionState == ConnectionState.Connected ->
            ConnectionStatusKind.CONNECTED_ADB
        isConnecting -> ConnectionStatusKind.CONNECTING
        isAuthFailed -> ConnectionStatusKind.AUTH_FAILED
        isLostOrDisconnected -> ConnectionStatusKind.LOST_OR_DISCONNECTED
        else -> ConnectionStatusKind.DISCONNECTED
    }

    fun resolveRead(
        isAdbConnected: Boolean,
        activeSessionId: Long?,
        readState: VehicleReadState?,
        snapshot: VehicleSnapshot?,
    ): VehicleReadPresentation {
        if (!isAdbConnected || activeSessionId == null) {
            return VehicleReadPresentation(kind = VehicleReadStatusKind.NOT_CONNECTED)
        }

        val matchingState = readState?.takeIf { it.sessionId == activeSessionId }
        if (matchingState != null) {
            val sameSessionPrevAt = matchingState.lastSuccessfulSnapshot
                ?.takeIf { it.sessionId == activeSessionId }
                ?.let { prev -> matchingState.lastSuccessfulAtMillis ?: prev.capturedAtMillis.takeIf { it > 0L } }

            when (matchingState.phase) {
                VehicleReadPhase.REFRESHING -> return VehicleReadPresentation(
                    kind = VehicleReadStatusKind.REFRESHING,
                    activeSessionId = activeSessionId,
                    snapshot = matchingState.lastSuccessfulSnapshot?.takeIf { it.sessionId == activeSessionId },
                    lastSuccessfulAtMillis = sameSessionPrevAt,
                )
                VehicleReadPhase.FAILED -> return VehicleReadPresentation(
                    kind = VehicleReadStatusKind.FAILED,
                    activeSessionId = activeSessionId,
                    snapshot = matchingState.lastSuccessfulSnapshot?.takeIf { it.sessionId == activeSessionId },
                    lastSuccessfulAtMillis = sameSessionPrevAt,
                    failedAtMillis = matchingState.failedAtMillis,
                    failureReason = matchingState.failureReason,
                )
                VehicleReadPhase.READY -> {
                    val liveSnap = matchingState.latestSnapshot?.takeIf { it.sessionId == activeSessionId }
                        ?: return VehicleReadPresentation(
                            kind = VehicleReadStatusKind.IDLE,
                            activeSessionId = activeSessionId,
                        )
                    return classifySnapshot(activeSessionId, liveSnap)
                }
                VehicleReadPhase.IDLE -> {
                    // Fall through to check direct same-session snapshot if provided by a caller/test.
                }
            }
        }

        val validSnapshot = snapshot?.takeIf {
            it.sessionId == activeSessionId || (it.sessionId == 0L && readState == null)
        }
        return if (validSnapshot != null) {
            classifySnapshot(activeSessionId, validSnapshot)
        } else {
            VehicleReadPresentation(
                kind = VehicleReadStatusKind.IDLE,
                activeSessionId = activeSessionId,
            )
        }
    }

    fun resolveMatch(
        isAdbConnected: Boolean,
        catalogLoaded: Boolean,
        profiles: List<VehicleLibraryProfile>,
        deviceInfo: DeviceInfo?,
        snapshot: VehicleSnapshot?,
        activeSessionId: Long?,
    ): VehicleMatchPresentation {
        if (!isAdbConnected) {
            return VehicleMatchPresentation(kind = VehicleMatchStatusKind.NONE)
        }

        val sessionSnap = snapshot?.takeIf {
            activeSessionId == null || it.sessionId == activeSessionId || it.sessionId == 0L
        }
        val legacyH6Clue = sessionSnap?.profile == VehicleProfile.H6 ||
            sessionSnap?.profile == VehicleProfile.H6_UNVERIFIED

        val manufacturer = clean(sessionSnap?.manufacturer) ?: clean(deviceInfo?.manufacturer)
        val model = clean(sessionSnap?.model) ?: clean(deviceInfo?.model)
        val device = clean(sessionSnap?.device) ?: clean(deviceInfo?.device)
        val brand = clean(deviceInfo?.brand)
        val androidRelease = clean(sessionSnap?.androidVersion) ?: clean(deviceInfo?.androidVersion)
        val sdk = sessionSnap?.sdk ?: clean(deviceInfo?.sdk)?.toIntOrNull()

        val hasIdentity = manufacturer != null || model != null || device != null || brand != null

        if (!catalogLoaded) {
            // Catalog not loaded yet: never fake CA-0001 or claim confirmed match.
            return VehicleMatchPresentation(
                kind = VehicleMatchStatusKind.CATALOG_LOADING,
                hasLegacyH6Clue = legacyH6Clue,
            )
        }

        if (!hasIdentity) {
            return VehicleMatchPresentation(
                kind = if (legacyH6Clue) {
                    VehicleMatchStatusKind.POSSIBLE_CANDIDATES
                } else {
                    VehicleMatchStatusKind.PENDING_IDENTITY
                },
                hasLegacyH6Clue = legacyH6Clue,
            )
        }

        val identity = ConnectedDeviceIdentity(
            brand = brand,
            manufacturer = manufacturer,
            model = model,
            device = device,
            androidRelease = androidRelease,
            sdk = sdk,
        )

        return when (val result = VehicleLibraryMatcher.match(identity, profiles)) {
            is VehicleMatchResult.Matched -> VehicleMatchPresentation(
                kind = if (result.candidate.kind == VehicleMatchKind.EXACT) {
                    VehicleMatchStatusKind.MATCHED_EXACT
                } else {
                    VehicleMatchStatusKind.MATCHED_FIRMWARE_UNVERIFIED
                },
                confirmedProfileId = result.candidate.profile.id,
                confirmedProfileTitle = result.candidate.profile.displayTitle,
                hasLegacyH6Clue = legacyH6Clue,
            )
            is VehicleMatchResult.PossibleMatches -> VehicleMatchPresentation(
                kind = VehicleMatchStatusKind.POSSIBLE_CANDIDATES,
                candidates = result.candidates.map {
                    VehicleCandidateSummary(
                        profileId = it.profile.id,
                        profileTitle = it.profile.displayTitle,
                    )
                },
                hasLegacyH6Clue = legacyH6Clue,
            )
            VehicleMatchResult.UnknownDevice -> {
                if (legacyH6Clue) {
                    VehicleMatchPresentation(
                        kind = VehicleMatchStatusKind.POSSIBLE_CANDIDATES,
                        candidates = emptyList(),
                        hasLegacyH6Clue = true,
                    )
                } else {
                    VehicleMatchPresentation(kind = VehicleMatchStatusKind.UNMATCHED)
                }
            }
            VehicleMatchResult.Disconnected -> VehicleMatchPresentation(kind = VehicleMatchStatusKind.NONE)
        }
    }

    fun resolveDisplayName(
        isConnected: Boolean,
        connectedDeviceName: String?,
        deviceInfo: DeviceInfo?,
        snapshot: VehicleSnapshot?,
        activeSessionId: Long?,
        fastbootProduct: String? = null,
        isFastboot: Boolean = false,
    ): String? {
        if (!isConnected) return null
        if (isFastboot) {
            return clean(fastbootProduct) ?: clean(connectedDeviceName)
        }
        val sessionSnap = snapshot?.takeIf {
            activeSessionId == null || it.sessionId == activeSessionId || it.sessionId == 0L
        }
        val mfr = clean(sessionSnap?.manufacturer) ?: clean(deviceInfo?.manufacturer)
        val mdl = clean(sessionSnap?.model) ?: clean(deviceInfo?.model)
        val joined = listOfNotNull(mfr, mdl).distinct().joinToString(" ").takeIf(String::isNotBlank)
        return joined ?: clean(connectedDeviceName)
    }

    fun map(
        connectionKind: ConnectionStatusKind,
        sessionKind: AdbSessionKind,
        fallbackLinkKind: AdbLinkKind? = null,
        connectedDeviceName: String? = null,
        deviceInfo: DeviceInfo? = null,
        fastbootProduct: String? = null,
        activeSessionId: Long? = null,
        readState: VehicleReadState? = null,
        snapshot: VehicleSnapshot? = null,
        catalogLoaded: Boolean = false,
        profiles: List<VehicleLibraryProfile> = emptyList(),
    ): DeviceSessionPresentation {
        val isConnected = connectionKind == ConnectionStatusKind.CONNECTED_ADB ||
            connectionKind == ConnectionStatusKind.CONNECTED_FASTBOOT
        val isAdbConnected = connectionKind == ConnectionStatusKind.CONNECTED_ADB
        val isFastboot = connectionKind == ConnectionStatusKind.CONNECTED_FASTBOOT

        val linkKind = if (isConnected) {
            resolveLinkKind(sessionKind, fallbackLinkKind)
        } else {
            TransportLinkKind.NONE
        }

        val read = resolveRead(
            isAdbConnected = isAdbConnected,
            activeSessionId = activeSessionId,
            readState = readState,
            snapshot = snapshot,
        )

        val effectiveSnap = when (read.kind) {
            VehicleReadStatusKind.READY_SUCCESS,
            VehicleReadStatusKind.READY_PARTIAL,
            VehicleReadStatusKind.READY_NO_VALID_FIELDS,
            -> read.snapshot
            else -> snapshot?.takeIf { activeSessionId != null && it.sessionId == activeSessionId }
        }

        val match = resolveMatch(
            isAdbConnected = isAdbConnected,
            catalogLoaded = catalogLoaded,
            profiles = profiles,
            deviceInfo = deviceInfo,
            snapshot = effectiveSnap,
            activeSessionId = activeSessionId,
        )

        val displayName = resolveDisplayName(
            isConnected = isConnected,
            connectedDeviceName = connectedDeviceName,
            deviceInfo = deviceInfo,
            snapshot = effectiveSnap,
            activeSessionId = activeSessionId,
            fastbootProduct = fastbootProduct,
            isFastboot = isFastboot,
        )

        return DeviceSessionPresentation(
            connectionKind = connectionKind,
            linkKind = linkKind,
            deviceDisplayName = displayName,
            match = match,
            read = read,
        )
    }

    private fun classifySnapshot(
        activeSessionId: Long,
        snapshot: VehicleSnapshot,
    ): VehicleReadPresentation {
        val succeededCount = countReadableFields(snapshot)
        val failedCount = snapshot.errors.size
        val kind = when {
            succeededCount == 0 -> VehicleReadStatusKind.READY_NO_VALID_FIELDS
            failedCount > 0 -> VehicleReadStatusKind.READY_PARTIAL
            else -> VehicleReadStatusKind.READY_SUCCESS
        }
        return VehicleReadPresentation(
            kind = kind,
            activeSessionId = activeSessionId,
            snapshot = snapshot,
            capturedAtMillis = snapshot.capturedAtMillis.takeIf { it > 0L },
            lastSuccessfulAtMillis = if (succeededCount > 0) snapshot.capturedAtMillis.takeIf { it > 0L } else null,
            succeededFieldCount = succeededCount,
            failedFieldCount = failedCount,
        )
    }

    private fun countReadableFields(snapshot: VehicleSnapshot): Int {
        var count = 0
        if (clean(snapshot.manufacturer) != null) count++
        if (clean(snapshot.model) != null) count++
        if (clean(snapshot.device) != null) count++
        if (clean(snapshot.androidVersion) != null) count++
        if (snapshot.sdk != null) count++
        if (clean(snapshot.abiList) != null) count++
        if (clean(snapshot.boardPlatform) != null) count++
        if (clean(snapshot.hardware) != null) count++
        if (snapshot.presentCores != null) count++
        if (clean(snapshot.memoryTotal) != null) count++
        if (clean(snapshot.memoryAvailable) != null) count++
        if (snapshot.storage != null) count++
        if (clean(snapshot.physicalSize) != null) count++
        if (snapshot.physicalDensity != null) count++
        if (snapshot.currentUser != null) count++
        if (snapshot.disabledPackageCount != null) count++
        if (clean(snapshot.policyControl) != null) count++
        return count
    }
}

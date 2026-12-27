package com.sky22333.skyadb.vehicle

import com.sky22333.skyadb.model.DeviceInfo
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

object VehicleReader {
    private val denial = Regex(
        """permission deni(ed|al)|(?:^|\s)(?:java\.lang\.)?security\s*exception\b|operation not permitted""",
        RegexOption.IGNORE_CASE,
    )

    internal fun isDenied(text: String): Boolean = denial.containsMatchIn(text)

    /**
     * Optimized read path: reuses [VehicleStaticCache] for static device fields
     * (never across different [deviceKey]s/firmware/config and never for dynamic memory/storage/policy),
     * optionally merges `wm size` + `wm density` into a single shell call via [mergedDisplayQuery],
     * and allows deferring slow DISABLED_PACKAGES query unless [includeDisabledPackages] is true.
     */
    suspend fun readOptimized(
        info: DeviceInfo?,
        cache: VehicleStaticCache?,
        forceRefresh: Boolean = false,
        includeDisabledPackages: Boolean = true,
        onResult: (VehicleQuery, Long, VehicleError?) -> Unit = { _, _, _ -> },
        mergedDisplayQuery: (suspend (String) -> String?)? = null,
        query: suspend (VehicleQuery) -> String,
    ): VehicleSnapshot {
        val deviceKey = VehicleStaticCache.buildDeviceKey(info)

        if (forceRefresh && deviceKey != null) {
            cache?.invalidate(deviceKey, reason = "force_refresh")
        }
        val cached = if (!forceRefresh && deviceKey != null) cache?.get(deviceKey) else null
        if (deviceKey != null && cache != null) {
            if (cached != null) {
                VehicleCacheTelemetry.recordHit(cached.cachedAtMillis)
            } else {
                VehicleCacheTelemetry.recordMiss()
            }
        }

        var mergedDisplay: VehicleBatchQuery.DisplayBatchResult? = null
        val needDisplayMerge = mergedDisplayQuery != null &&
            (cached == null || cached.physicalSize == null || cached.physicalDensity == null)
        if (needDisplayMerge) {
            mergedDisplay = runCatching {
                mergedDisplayQuery?.invoke(VehicleBatchQuery.mergedDisplayCommand)
                    ?.let(VehicleBatchQuery::parseDisplayMerged)
            }.getOrNull()
        }

        val snapshot = read(info = info, onResult = onResult) { q ->
            when {
                q == VehicleQuery.DISABLED_PACKAGES && !includeDisabledPackages -> ""
                cached != null && q == VehicleQuery.ABI_LIST && cached.abiList != null -> cached.abiList
                cached != null && q == VehicleQuery.BOARD_PLATFORM && cached.boardPlatform != null -> cached.boardPlatform
                cached != null && q == VehicleQuery.HARDWARE && cached.hardware != null -> cached.hardware
                cached != null && q == VehicleQuery.SIZE && cached.physicalSize != null -> buildString {
                    append("Physical size: ").append(cached.physicalSize)
                    cached.overrideSize?.let { append("\nOverride size: ").append(it) }
                }
                cached != null && q == VehicleQuery.DENSITY && cached.physicalDensity != null -> buildString {
                    append("Physical density: ").append(cached.physicalDensity)
                    cached.overrideDensity?.let { append("\nOverride density: ").append(it) }
                }
                cached != null && q == VehicleQuery.DISABLED_PACKAGES && cached.disabledPackageCount != null ->
                    List(cached.disabledPackageCount) { "package:cached.pkg.$it" }.joinToString("\n")
                q == VehicleQuery.SIZE && mergedDisplay?.sizeOutput != null -> mergedDisplay.sizeOutput
                q == VehicleQuery.DENSITY && mergedDisplay?.densityOutput != null -> mergedDisplay.densityOutput
                else -> query(q)
            }
        }

        VehicleCacheTelemetry.recordCaptureTime(snapshot.capturedAtMillis)
        if (deviceKey != null && cache != null) {
            cache.put(
                VehicleStaticCache.Entry(
                    deviceKey = deviceKey,
                    configVersion = cache.currentConfigVersion(),
                    abiList = snapshot.abiList,
                    boardPlatform = snapshot.boardPlatform,
                    hardware = snapshot.hardware,
                    presentCores = snapshot.presentCores,
                    physicalSize = snapshot.physicalSize,
                    overrideSize = snapshot.overrideSize,
                    physicalDensity = snapshot.physicalDensity,
                    overrideDensity = snapshot.overrideDensity,
                    disabledPackageCount = if (includeDisabledPackages) {
                        snapshot.disabledPackageCount
                    } else {
                        cached?.disabledPackageCount
                    },
                    cachedAtMillis = snapshot.capturedAtMillis,
                ),
            )
        }
        return if (includeDisabledPackages) snapshot else snapshot.copy(disabledPackageCount = null)
    }

    /** The caller supplies the current session's read-only adapter. No shell text comes from the UI. */
    suspend fun read(
        info: DeviceInfo?,
        onResult: (VehicleQuery, Long, VehicleError?) -> Unit = { _, _, _ -> },
        query: suspend (VehicleQuery) -> String,
    ): VehicleSnapshot {
        val started = System.nanoTime()
        val reused = mutableSetOf<VehicleQuery>()
        val errors = mutableMapOf<VehicleQuery, VehicleError>()

        suspend fun <T : Any> field(
            source: VehicleQuery,
            cached: String? = null,
            parse: (String) -> T?,
        ): T? {
            currentCoroutineContext().ensureActive()
            cached?.trim()?.takeUnless(::isDenied)?.let(parse)?.let {
                reused += source
                return it
            }

            val fieldStart = System.nanoTime()
            fun finish(value: T?): T? {
                onResult(source, (System.nanoTime() - fieldStart) / 1_000_000, errors[source])
                return value
            }
            val text = try {
                query(source).trim()
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                errors[source] = when (error) {
                    is SocketTimeoutException, is TimeoutCancellationException -> VehicleError.TIMEOUT
                    is CancellationException -> throw error
                    is SecurityException -> VehicleError.DENIED
                    else -> VehicleError.FAILED
                }
                return finish(null)
            }

            when {
                text.isEmpty() && source != VehicleQuery.DISABLED_PACKAGES -> errors[source] = VehicleError.UNAVAILABLE
                isDenied(text) -> errors[source] = VehicleError.DENIED
                else -> {
                    val value = parse(text)
                    if (value == null) errors[source] = VehicleError.INVALID
                    return finish(value)
                }
            }
            return finish(null)
        }

        suspend fun property(source: VehicleQuery, cached: String? = null) =
            field(source, cached, VehicleParsers::property)

        val manufacturer = property(VehicleQuery.MANUFACTURER, info?.manufacturer)
        val model = property(VehicleQuery.MODEL, info?.model)
        val device = property(VehicleQuery.DEVICE, info?.device)
        val android = property(VehicleQuery.ANDROID_VERSION, info?.androidVersion)
        val sdk = field(VehicleQuery.SDK, info?.sdk) { it.toIntOrNull()?.takeIf { value -> value > 0 } }
        // DeviceInfo only contains a primary ABI and one unlabeled display size.
        val abiList = property(VehicleQuery.ABI_LIST)
        val platform = property(VehicleQuery.BOARD_PLATFORM)
        val hardware = property(VehicleQuery.HARDWARE)
        val cores = field(VehicleQuery.CPU_PRESENT, parse = VehicleParsers::presentCores)
        val memory = field(VehicleQuery.MEMORY, parse = VehicleParsers::memory)
        val storage = field(VehicleQuery.STORAGE, parse = VehicleParsers::storage)
        val size = field(VehicleQuery.SIZE, parse = VehicleParsers::size)
        val density = field(VehicleQuery.DENSITY, parse = VehicleParsers::density)
        val user = field(VehicleQuery.CURRENT_USER) { it.toIntOrNull()?.takeIf { value -> value >= 0 } }
        val disabled = field(VehicleQuery.DISABLED_PACKAGES, parse = VehicleParsers::disabledPackageCount)
        val policy = field(VehicleQuery.POLICY_CONTROL) { value ->
            value.takeIf { it.length <= 4096 && it.none(Char::isISOControl) }
        }
        currentCoroutineContext().ensureActive()
        return VehicleSnapshot(
            manufacturer = manufacturer,
            model = model,
            device = device,
            androidVersion = android,
            sdk = sdk,
            abiList = abiList,
            boardPlatform = platform,
            hardware = hardware,
            presentCores = cores,
            memoryTotal = memory?.total,
            memoryAvailable = memory?.available,
            storage = storage,
            physicalSize = size?.physical,
            overrideSize = size?.overridden,
            physicalDensity = density?.physical,
            overrideDensity = density?.overridden,
            currentUser = user,
            disabledPackageCount = disabled,
            policyControl = policy,
            capturedAtMillis = System.currentTimeMillis(),
            elapsedMillis = (System.nanoTime() - started) / 1_000_000,
            fromDeviceInfo = reused,
            errors = errors,
        )
    }
}

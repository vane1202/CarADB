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

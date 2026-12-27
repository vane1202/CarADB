package com.sky22333.skyadb.vehicle.center

import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.vehicle.VehicleParsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ExtendedHardwareDiagnostics(
    val onlineCores: Int?,
    val cpu0FreqKhz: Long?,
    val thermalCelsius: Double?,
    val uptimeFormatted: String?,
    val externalStorageLine: String?,
    val usbSystemState: String?,
    val sampledAtMillis: Long,
)

data class LargeFileEntry(
    val sizeLabel: String,
    val path: String,
)

object HardwareExtendedParsers {
    fun parseFreqKhz(raw: String?): Long? =
        raw?.trim()?.toLongOrNull()?.takeIf { it > 0L }

    fun parseThermalCelsius(raw: String?): Double? {
        val v = raw?.trim()?.toDoubleOrNull() ?: return null
        return if (v > 1000.0) v / 1000.0 else if (v in -40.0..150.0) v else null
    }

    fun parseUptimeSeconds(raw: String?): String? {
        val seconds = raw?.trim()?.split(Regex("""\s+"""))?.firstOrNull()?.toDoubleOrNull()?.toLong()
            ?: return null
        if (seconds < 0L) return null
        val hours = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return "${hours}h ${mins}m ${secs}s"
    }

    fun parseExternalStorageLine(dfOutput: String?): String? {
        if (dfOutput.isNullOrBlank()) return null
        return dfOutput.lineSequence()
            .map(String::trim)
            .firstOrNull { line ->
                line.endsWith("/sdcard") ||
                    line.endsWith("/storage/emulated") ||
                    line.contains("/storage/")
            }
    }

    fun parseLargeFiles(duOutput: String?, limit: Int = 15): List<LargeFileEntry> {
        if (duOutput.isNullOrBlank()) return emptyList()
        return duOutput.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .mapNotNull { line ->
                val parts = line.split(Regex("""\s+"""), limit = 2)
                if (parts.size < 2) null else LargeFileEntry(sizeLabel = parts[0], path = parts[1])
            }
            .take(limit)
            .toList()
    }
}

class HardwareExtendedProber(
    private val adbRepository: AdbRepository,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) {
    suspend fun probe(): ExtendedHardwareDiagnostics = withContext(Dispatchers.IO) {
        val onlineCores = read("/sys/devices/system/cpu/online")
            ?.let { VehicleParsers.presentCores(it) }
        val freq = HardwareExtendedParsers.parseFreqKhz(
            read("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq"),
        )
        val temp = HardwareExtendedParsers.parseThermalCelsius(
            read("/sys/class/thermal/thermal_zone0/temp"),
        )
        val uptime = HardwareExtendedParsers.parseUptimeSeconds(read("/proc/uptime"))
        val extStorage = HardwareExtendedParsers.parseExternalStorageLine(
            runCmd("df -h /sdcard"),
        )
        val usbState = runCmd("getprop sys.usb.state")?.trim()?.takeIf(String::isNotEmpty)
        ExtendedHardwareDiagnostics(
            onlineCores = onlineCores,
            cpu0FreqKhz = freq,
            thermalCelsius = temp,
            uptimeFormatted = uptime,
            externalStorageLine = extStorage,
            usbSystemState = usbState,
            sampledAtMillis = clockMillis(),
        )
    }

    suspend fun scanLargeFilesOnDemand(): List<LargeFileEntry> = withContext(Dispatchers.IO) {
        val out = runCmd("find /sdcard -maxdepth 3 -type f -size +50M -exec ls -lh {} + 2>/dev/null")
            ?: return@withContext emptyList()
        out.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .mapNotNull { line ->
                val cols = line.split(Regex("""\s+"""))
                if (cols.size >= 8) LargeFileEntry(sizeLabel = cols[4], path = cols.last()) else null
            }
            .take(15)
            .toList()
    }

    private suspend fun read(path: String): String? = runCmd("cat $path")

    private suspend fun runCmd(cmd: String): String? {
        return when (val res = adbRepository.runShell(cmd, timeoutMillis = 4_000)) {
            is AdbOperationResult.Success -> if (res.data.exitCode == 0) res.data.output else null
            is AdbOperationResult.Failure -> null
        }
    }
}

package com.sky22333.skyadb.vehicle

internal object VehicleParsers {
    private val cpuRange = Regex("""([0-9]+)(?:-([0-9]+))?""")
    private val memoryEntry = Regex("""(MemTotal|MemAvailable):\s*([0-9]+)\s*((?:[KMGT]i?)?B)""", RegexOption.IGNORE_CASE)
    private val capacityHeaders = setOf("1k-blocks", "1024-blocks", "k-blocks", "size")
    private val whitespace = Regex("""\s+""")
    private val sizeLine = Regex("""(Physical|Override) size:\s*([1-9][0-9]{0,4})\s*[xX]\s*([1-9][0-9]{0,4})""")
    private val densityLine = Regex("""(Physical|Override) density:\s*([1-9][0-9]{0,4})""")
    private val packageLine = Regex("""package:[a-zA-Z0-9_.]+""")

    fun property(text: String): String? = text.takeIf {
        it.isNotBlank() && it.length <= 256 && it.none(Char::isISOControl) &&
            !it.equals("unknown", ignoreCase = true) && it != "未知" && !it.equals("null", ignoreCase = true)
    }

    // Linux emits an ordered set. Count ranges without expanding untrusted endpoints.
    fun presentCores(text: String): Int? {
        var previous = -1
        var count = 0
        for (part in text.trim().split(',')) {
            val range = cpuRange.matchEntire(part.trim()) ?: return null
            val first = range.groupValues[1].toIntOrNull() ?: return null
            val last = range.groupValues[2].ifEmpty { range.groupValues[1] }.toIntOrNull() ?: return null
            if (first <= previous || last < first || last > 4095) return null
            count += last - first + 1
            previous = last
        }
        return count
    }

    data class Memory(val total: String?, val available: String?)

    fun memory(text: String): Memory? {
        var total: String? = null
        var available: String? = null
        for (line in text.lineSequence()) {
            val (key, amount, unit) = memoryEntry.matchEntire(line.trim())?.destructured ?: continue
            val value = amount.toLongOrNull() ?: continue
            if (key.equals("MemTotal", ignoreCase = true)) {
                if (value > 0) total = "$value $unit"
            } else {
                available = "$value $unit"
            }
        }
        return if (total != null || available != null) Memory(total, available) else null
    }

    fun storage(text: String): DataStorage? {
        val lines = text.lineSequence().map(String::trim).filter(String::isNotEmpty)
        val header = lines.firstOrNull { it.startsWith("Filesystem", ignoreCase = true) }
            ?.lowercase()?.split(whitespace) ?: return null
        val capacity = header.indexOfFirst { it in capacityHeaders }
        val used = header.indexOf("used")
        val available = header.indexOfFirst { it == "available" || it == "avail" || it == "free" }
        val mounted = header.indexOf("mounted")
        if (minOf(capacity, used, available, mounted) < 1) return null

        val row = lines.map { it.split(whitespace) }.firstOrNull { it.last() == "/data" } ?: return null
        // A long filesystem name may occupy a preceding line.
        val offset = row.lastIndex - mounted
        if (offset !in -1..0) return null
        fun read(index: Int) = row.getOrNull(index + offset)?.toLongOrNull()?.takeIf { it >= 0 }
        val totalKiB = read(capacity)?.takeIf { it > 0 } ?: return null
        val usedKiB = read(used)?.takeIf { it <= totalKiB } ?: return null
        val availableKiB = read(available)?.takeIf { it <= totalKiB } ?: return null
        return DataStorage(totalKiB, usedKiB, availableKiB)
    }

    data class Display<T>(val physical: T?, val overridden: T?)

    fun size(text: String) = display(text, sizeLine) { values -> "${values[2]}x${values[3]}" }

    fun density(text: String) = display(text, densityLine) { values -> values[2].toInt() }

    private fun <T> display(text: String, pattern: Regex, parse: (List<String>) -> T): Display<T>? {
        var physical: T? = null
        var overridden: T? = null
        for (line in text.lineSequence()) {
            val values = pattern.matchEntire(line.trim())?.groupValues ?: continue
            if (values[1] == "Physical") physical = parse(values) else overridden = parse(values)
        }
        return if (physical != null || overridden != null) Display(physical, overridden) else null
    }

    fun disabledPackageCount(text: String): Int? {
        var count = 0
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            if (!packageLine.matches(line.trim())) return null
            count++
        }
        return count
    }
}

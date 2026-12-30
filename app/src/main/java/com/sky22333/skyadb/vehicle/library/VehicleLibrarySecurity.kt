package com.sky22333.skyadb.vehicle.library

import com.sky22333.skyadb.vehicle.VehicleQuery
import java.net.URI

object ReadOnlyCommandAllowlist {
    private val allowedCommands: Set<String> = VehicleQuery.entries.map { it.command }.toSet()

    fun isAllowed(command: String): Boolean = command.trim() in allowedCommands

    fun filterAllowed(commands: List<String>): List<String> =
        commands.map(String::trim).filter(::isAllowed).distinct()
}

object VehicleLibraryValidator {
    private val controlChars = Regex("""[\u0000-\u001F\u007F]""")
    private val scriptBlock = Regex("""<script\b[^>]*>.*?</script>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val styleBlock = Regex("""<style\b[^>]*>.*?</style>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val htmlTag = Regex("""<[^>]+>""")
    private val jsScheme = Regex("""javascript\s*:""", RegexOption.IGNORE_CASE)

    private val ipv4Pattern = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")
    private val emailPattern = Regex("""\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b""")
    private val vinPattern = Regex("""\b[A-HJ-NPR-Z0-9]{17}\b""", RegexOption.IGNORE_CASE)
    private val longDigitsPattern = Regex("""\b\d{10,}\b""")
    private val secretKeywordPattern = Regex(
        """(?:api[_-]?key|secret|password|passwd|维护密码|密码|tuid|iccid|\bsk-[A-Za-z0-9_-]{8,})""",
        RegexOption.IGNORE_CASE,
    )

    // Guard against leaking maintenance dialer codes, secret formulas, or bypass credentials into built-in offline guides.
    private val forbiddenMaintenancePatterns = listOf(
        Regex("""adayo2002""", RegexOption.IGNORE_CASE),
        Regex("""@Fygw50\*"""),
        Regex("""\*#\*#\d+#\*#\*"""),
        Regex("""\*#\d{4,}#\*"""),
        Regex("""#\*\d{4,}"""),
        Regex("""802018"""),
        Regex("""0431CcHq""", RegexOption.IGNORE_CASE),
        Regex("""HS5@cchq""", RegexOption.IGNORE_CASE),
        Regex("""\*#34434ab|\*#4435ab|\*#1138ab|\*#1831aa""", RegexOption.IGNORE_CASE),
    )

    private val internalPlanningPattern = Regex("""替补|(?<![A-Za-z])[ABC]\s*批|候选替补""")

    private val vehicleSpecificSourceTerms = listOf(
        "吉利", "长安", "奇瑞", "哈弗", "星越", "博越", "星瑞", "逸动", "艾瑞泽", "瑞虎",
        "CS75", "CS55", "梧桐", "银河", "雄狮", "华阳", "安波福",
        "汽车之家", "新浪", "易车", "52pojie", "掘金", "博客园",
    )

    fun isSafeRelativeAssetPath(
        path: String,
        requiredPrefix: String,
        requiredExtension: String,
    ): Boolean {
        val trimmed = path.trim()
        if (trimmed.isEmpty()) return false
        if (controlChars.containsMatchIn(trimmed)) return false
        if (trimmed.startsWith("/") || trimmed.contains('\\') || trimmed.contains(':')) return false
        if (trimmed.contains("..")) return false
        if (!trimmed.startsWith(requiredPrefix)) return false
        if (!trimmed.endsWith(requiredExtension, ignoreCase = true)) return false
        val segments = trimmed.split('/')
        return segments.none { it.isBlank() || it == "." || it == ".." }
    }

    fun isSafeExternalHttpsUrl(url: String?): Boolean {
        val trimmed = url?.trim() ?: return false
        if (trimmed.isEmpty() || controlChars.containsMatchIn(trimmed)) return false
        if (trimmed.any(Char::isWhitespace)) return false
        return try {
            val uri = URI(trimmed)
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun sanitizeText(text: String): String {
        val withoutBlocks = text
            .replace(scriptBlock, "")
            .replace(styleBlock, "")
            .replace(htmlTag, "")
            .replace(jsScheme, "")
        return withoutBlocks.trim()
    }

    fun containsSensitiveData(text: String): Boolean {
        return ipv4Pattern.containsMatchIn(text) ||
            emailPattern.containsMatchIn(text) ||
            vinPattern.containsMatchIn(text) ||
            longDigitsPattern.containsMatchIn(text) ||
            secretKeywordPattern.containsMatchIn(text)
    }

    fun findForbiddenMaintenanceSecrets(text: String): List<String> {
        return forbiddenMaintenancePatterns.mapNotNull { pattern ->
            pattern.find(text)?.value
        }
    }

    fun findInternalPlanningTerms(text: String): List<String> {
        return internalPlanningPattern.findAll(text).map { it.value }.distinct().toList()
    }

    /**
     * Generic Android ADB documentation may only be cited as generic official_docs supporting
     * standard Android authorization/protocol, never disguised as vehicle-specific evidence.
     */
    fun isMisattributedGenericDocSource(ref: VehicleSourceRef): Boolean {
        val url = ref.url?.trim().orEmpty()
        if (!url.contains("developer.android.com", ignoreCase = true)) return false
        if (ref.type != "official_docs") return true
        val titleHasVehicleTerms = vehicleSpecificSourceTerms.any { term ->
            ref.title.contains(term, ignoreCase = true)
        }
        val provenHasVehicleTerms = vehicleSpecificSourceTerms.any { term ->
            ref.provenSteps.orEmpty().contains(term, ignoreCase = true)
        }
        return titleHasVehicleTerms || provenHasVehicleTerms
    }

    fun redactFeedbackNote(note: String, maxLength: Int = 200): String {
        return sanitizeText(note)
            .replace(ipv4Pattern, "[IP]")
            .replace(emailPattern, "[EMAIL]")
            .replace(vinPattern, "[VIN]")
            .replace(longDigitsPattern, "[NUM]")
            .replace(Regex("""\bsk-[A-Za-z0-9_-]{8,}""", RegexOption.IGNORE_CASE), "[KEY]")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(maxLength)
    }
}

/** Public vehicle technical metadata only. Excludes VIN, serial, TUID, ICCID, IP, account, API key, and passwords. */
fun VehicleLibraryProfile.publicTechSummary(): String = buildList {
    add("id=$id")
    add("title=${VehicleLibraryValidator.sanitizeText(displayTitle)}")
    add("brand=$brand")
    if (year.isNotBlank()) add("year=$year")
    if (trim.isNotBlank()) add("trim=$trim")
    platform?.takeIf(String::isNotBlank)?.let { add("platform=$it") }
    if (applicableVersions.isNotBlank()) add("applicableVersions=$applicableVersions")
    androidRelease?.takeIf(String::isNotBlank)?.let { add("android=$it") }
    sdk?.let { add("sdk=$it") }
    abi?.takeIf(String::isNotBlank)?.let { add("abi=$it") }
    manufacturer?.takeIf(String::isNotBlank)?.let { add("manufacturer=$it") }
    productModel?.takeIf(String::isNotBlank)?.let { add("productModel=$it") }
    device?.takeIf(String::isNotBlank)?.let { add("device=$it") }
    if (displayWidth != null && displayHeight != null) {
        add("display=${displayWidth}x$displayHeight")
    }
    densityDpi?.let { add("densityDpi=$it") }
    screenInches?.takeIf(String::isNotBlank)?.let { add("screenInches=$it") }
    totalStorageLabel?.takeIf(String::isNotBlank)?.let { add("totalStorage=$it") }
    dataPartitionLabel?.takeIf(String::isNotBlank)?.let { add("dataPartition=$it") }
    if (totalStorageLabel.isNullOrBlank() && dataPartitionLabel.isNullOrBlank()) {
        storageLabel?.takeIf(String::isNotBlank)?.let { add("storage=$it") }
    }
    add("usbEvidence=${usbEvidence.status.name.lowercase()}")
    add("wirelessEvidence=${wirelessEvidence.status.name.lowercase()}")
    firmwareIdentifiers.forEach { (key, value) ->
        add("$key=${VehicleLibraryValidator.redactFeedbackNote(value, 64)}")
    }
    if (lastUpdated.isNotBlank()) add("lastUpdated=$lastUpdated")
}.joinToString("\n")

fun buildRedactedFieldFeedback(
    profile: VehicleLibraryProfile,
    localRecords: List<LocalFieldTestRecord>,
): String = buildList {
    add("[CarADB 车型技术库脱敏反馈]")
    add(profile.publicTechSummary())
    add("contentVersion=${profile.contentVersion}")
    val records = localRecords.filter { it.profileId == profile.id }
    if (records.isEmpty()) {
        add("localRecords=0")
    } else {
        add("localRecords=${records.size}")
        records.forEach { record ->
            val cap = VehicleLibraryValidator.redactFeedbackNote(record.capabilityName, 40)
            val tool = VehicleLibraryValidator.redactFeedbackNote(record.toolVersion, 40)
            val note = VehicleLibraryValidator.redactFeedbackNote(record.note, 160)
            add("- capability=$cap | status=${record.status.name.lowercase()} | date=${record.date} | tool=$tool | note=$note")
        }
    }
}.joinToString("\n")

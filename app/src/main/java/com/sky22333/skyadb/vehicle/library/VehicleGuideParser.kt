package com.sky22333.skyadb.vehicle.library

object VehicleGuideParser {
    private val headingPattern = Regex("""^##\s+(.+)$""")
    private val bulletPattern = Regex("""^(?:[-*]|\d+\.)\s+(.+)$""")
    private val calloutPattern = Regex("""^>\s*(.+)$""")

    fun parse(rawMarkdown: String): VehicleGuideDocument {
        if (rawMarkdown.isBlank()) return VehicleGuideDocument()
        val sections = mutableListOf<VehicleGuideSection>()
        var currentTitle: String? = null
        val currentBlocks = mutableListOf<VehicleGuideBlock>()

        fun flush() {
            val title = currentTitle ?: return
            if (currentBlocks.isNotEmpty() || title.isNotBlank()) {
                sections += VehicleGuideSection(title = title, blocks = currentBlocks.toList())
            }
            currentBlocks.clear()
        }

        val cleaned = VehicleLibraryValidator.sanitizeText(
            rawMarkdown.replace("\r\n", "\n").replace('\r', '\n'),
        )
        cleaned.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach

            val headingMatch = headingPattern.matchEntire(line)
            if (headingMatch != null) {
                flush()
                currentTitle = headingMatch.groupValues[1].trim()
                return@forEach
            }

            if (currentTitle == null) {
                currentTitle = "说明"
            }

            val bulletMatch = bulletPattern.matchEntire(line)
            if (bulletMatch != null) {
                val text = bulletMatch.groupValues[1].replace("`", "").trim()
                if (text.isNotEmpty()) currentBlocks += VehicleGuideBlock.Bullet(text)
                return@forEach
            }

            val calloutMatch = calloutPattern.matchEntire(line)
            if (calloutMatch != null) {
                val text = calloutMatch.groupValues[1].replace("`", "").trim()
                if (text.isNotEmpty()) currentBlocks += VehicleGuideBlock.Callout(text)
                return@forEach
            }

            val paragraph = line.replace("`", "").trim()
            if (paragraph.isNotEmpty()) {
                currentBlocks += VehicleGuideBlock.Paragraph(paragraph)
            }
        }
        flush()
        return VehicleGuideDocument(sections = sections)
    }
}

package com.sky22333.skyadb.vehicle.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleGuideParserTest {
    @Test
    fun parsesSectionsAndStripsUnsafeHtml() {
        val raw = """
            ## 设备信息
            - 车型：测试
            > 注意提示
            <script>alert(1)</script><b>安全正文</b>

            ## 恢复
            1. 断开连接
        """.trimIndent()
        val doc = VehicleGuideParser.parse(raw)
        assertEquals(listOf("设备信息", "恢复"), doc.sections.map { it.title })
        val firstBlocks = doc.sections[0].blocks
        assertTrue(firstBlocks.any { it is VehicleGuideBlock.Bullet && it.text == "车型：测试" })
        assertTrue(firstBlocks.any { it is VehicleGuideBlock.Callout && it.text == "注意提示" })
        val serialized = doc.sections.flatMap { it.blocks }.toString()
        assertFalse(serialized.contains("script"))
        assertFalse(serialized.contains("alert"))
        assertTrue(serialized.contains("安全正文"))
    }

    @Test
    fun handlesBlankGuideGracefully() {
        assertTrue(VehicleGuideParser.parse("   ").sections.isEmpty())
    }
}

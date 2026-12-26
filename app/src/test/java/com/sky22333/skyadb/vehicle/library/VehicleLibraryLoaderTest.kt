package com.sky22333.skyadb.vehicle.library

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class DirAssetTextSource(private val root: File) : AssetTextSource {
    override fun openText(relativePath: String): String? {
        val file = File(root, relativePath)
        return if (file.isFile) file.readText(Charsets.UTF_8) else null
    }

    override fun exists(relativePath: String): Boolean = File(root, relativePath).isFile
}

private class MapAssetTextSource(private val files: Map<String, String>) : AssetTextSource {
    override fun openText(relativePath: String): String? = files[relativePath]
    override fun exists(relativePath: String): Boolean = files.containsKey(relativePath)
}

class VehicleLibraryLoaderTest {
    private fun realAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets/vehicle_library"),
            File("app/src/main/assets/vehicle_library"),
        )
        return candidates.first { it.isDirectory }
    }

    @Test
    fun loadsRealAssetsWithAccurateEvidenceAndNoPrivacyLeaks() {
        val root = realAssetsDir()
        val result = VehicleLibraryLoader(DirAssetTextSource(root)).load()
        assertTrue("Expected zero warnings for built-in assets, got: ${result.warnings}", result.warnings.isEmpty())
        assertEquals(listOf("CA-0001", "CA-0002"), result.profiles.map { it.id })

        val h6 = result.profiles.first { it.id == "CA-0001" }
        assertEquals("8.1.0", h6.androidRelease)
        assertEquals(27, h6.sdk)
        assertEquals("Great_Wall", h6.manufacturer)
        assertEquals("Motors-CQ9056", h6.productModel)
        assertEquals("g6sa", h6.device)
        assertEquals(1920, h6.displayWidth)
        assertEquals(720, h6.displayHeight)
        assertEquals(160, h6.densityDpi)
        assertEquals(7, h6.quickSteps.size)

        val h6Usb = h6.capabilities.first { it.id == "usb_adb_readonly" }
        assertEquals(CapabilityStatus.VERIFIED, h6Usb.status)
        assertTrue(h6Usb.tool.orEmpty().contains("CarADB V0.1.1"))
        assertTrue(h6Usb.tool.orEmpty().contains("mon231"))
        assertTrue(h6Usb.note.orEmpty().contains("5,954,664 KiB"))
        assertTrue(h6.cpu.orEmpty().contains("6"))
        assertTrue(h6.storageLabel.orEmpty().contains("5,954,664 KiB"))
        assertEquals(CapabilityStatus.UNKNOWN, h6.capabilities.first { it.id == "live_wallpaper" }.status)
        assertEquals(CapabilityStatus.UNKNOWN, h6.capabilities.first { it.id == "write_and_recovery" }.status)
        assertEquals(CapabilityStatus.UNKNOWN, h6.capabilities.first { it.id == "wireless_adb" }.status)

        val x5 = result.profiles.first { it.id == "CA-0002" }
        assertEquals("OnStyle 5.2.0", x5.platform)
        assertEquals("9.0", x5.androidRelease)
        assertEquals(28, x5.sdk)
        assertEquals(1920, x5.displayWidth)
        assertEquals(720, x5.displayHeight)
        assertEquals(160, x5.densityDpi)
        assertNull(x5.manufacturer)
        assertEquals("C_2025082210", x5.firmwareIdentifiers["导航版本（非整机固件）"])
        assertEquals("SWC.2509.2617B3164", x5.firmwareIdentifiers["主机固件"])
        assertEquals(7, x5.quickSteps.size)
        assertEquals(CapabilityStatus.OBSERVED, x5.capabilities.first { it.id == "system_info" }.status)
        assertEquals(CapabilityStatus.OBSERVED, x5.capabilities.first { it.id == "stock_file_manager" }.status)
        assertEquals(CapabilityStatus.OBSERVED, x5.capabilities.first { it.id == "screen_off_preset_wallpaper" }.status)
        assertEquals(CapabilityStatus.OBSERVED, x5.capabilities.first { it.id == "factory_mode" }.status)
        assertEquals(CapabilityStatus.OBSERVED, x5.capabilities.first { it.id == "apk_install" }.status)
        assertEquals(CapabilityStatus.VERIFIED, x5.capabilities.first { it.id == "usb_adb" }.status)
        assertEquals(CapabilityStatus.VERIFIED, x5.capabilities.first { it.id == "sfcar_main_window" }.status)
        assertEquals(CapabilityStatus.UNKNOWN, x5.capabilities.first { it.id == "live_wallpaper" }.status)

        // Ensure all built-in guides have 6 required sections.
        assertEquals(6, result.guides["CA-0001"]?.sections?.size)
        assertEquals(6, result.guides["CA-0002"]?.sections?.size)

        // Ensure no HTML/JS, IPv4, email, or secret tokens in built-in assets or public summaries.
        val ipv4 = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")
        val email = Regex("""\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b""")
        root.walkTopDown().filter { it.isFile }.forEach { file ->
            val content = file.readText(Charsets.UTF_8)
            assertFalse("Unexpected <script in ${file.name}", content.contains("<script", ignoreCase = true))
            assertFalse("Unexpected javascript: in ${file.name}", content.contains("javascript:", ignoreCase = true))
            assertFalse("Unexpected IPv4 in ${file.name}", ipv4.containsMatchIn(content))
            assertFalse("Unexpected email in ${file.name}", email.containsMatchIn(content))
            assertFalse("Unexpected sk- key in ${file.name}", content.contains("sk-"))
        }

        val h6Summary = h6.publicTechSummary()
        assertTrue(h6Summary.contains("CA-0001"))
        assertTrue(h6Summary.contains("android=8.1.0"))
        assertFalse(h6Summary.contains("VIN", ignoreCase = true))
        assertFalse(h6Summary.contains("TUID", ignoreCase = true))
        assertFalse(h6Summary.contains("ICCID", ignoreCase = true))
    }

    @Test
    fun degradesGracefullyWhenOneProfileIsCorruptedOrUnsafe() {
        val source = MapAssetTextSource(
            mapOf(
                "manifest.json" to """
                    {
                      "schemaVersion": 1,
                      "contentVersion": "1",
                      "profiles": [
                        "../escape.json",
                        "profiles/broken.json",
                        "profiles/missing.json",
                        "profiles/ok.json"
                      ]
                    }
                """.trimIndent(),
                "profiles/broken.json" to "{not-valid-json",
                "profiles/ok.json" to """
                    {
                      "schemaVersion": 1,
                      "contentVersion": "1",
                      "id": "CA-9999",
                      "displayTitle": "测试车型 <script>alert(1)</script>",
                      "guidePath": "guides/missing.md",
                      "readOnlyQueryCommands": [
                        "getprop ro.product.model",
                        "pm uninstall com.example.app"
                      ],
                      "quickSteps": [
                        {
                          "id": "s1",
                          "stepNumber": 1,
                          "title": "检查",
                          "imageAssetPath": "images/missing.png"
                        }
                      ],
                      "sources": [
                        { "title": "Bad", "url": "javascript:alert(1)" },
                        { "title": "Http", "url": "http://example.com" },
                        { "title": "Good", "url": "https://example.com/doc" }
                      ]
                    }
                """.trimIndent(),
            ),
        )

        val result = VehicleLibraryLoader(source).load()
        assertEquals(1, result.profiles.size)
        val profile = result.profiles.single()
        assertEquals("CA-9999", profile.id)
        assertEquals("测试车型", profile.displayTitle)
        assertEquals(listOf("getprop ro.product.model"), profile.readOnlyQueryCommands)
        assertNull(profile.quickSteps.single().imageAssetPath)
        assertNull(profile.sources[0].url)
        assertNull(profile.sources[1].url)
        assertEquals("https://example.com/doc", profile.sources[2].url)
        assertNotNull(result.guides["CA-9999"])
        assertTrue(result.guides["CA-9999"]!!.sections.isEmpty())
        assertTrue(result.warnings.size >= 5)
    }

    @Test
    fun returnsEmptyResultWithWarningWhenManifestMissing() {
        val result = VehicleLibraryLoader(MapAssetTextSource(emptyMap())).load()
        assertTrue(result.profiles.isEmpty())
        assertTrue(result.warnings.isNotEmpty())
    }
}

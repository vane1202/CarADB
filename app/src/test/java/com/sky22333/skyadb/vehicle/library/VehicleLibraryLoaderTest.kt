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
    fun loadsAllBuiltInV2AssetsWithAccurateEvidenceAndNoSecrets() {
        val root = realAssetsDir()
        val result = VehicleLibraryLoader(DirAssetTextSource(root)).load()
        assertTrue("Expected zero warnings for built-in assets, got: ${result.warnings}", result.warnings.isEmpty())
        assertEquals(
            listOf(
                "CA-0001", "CA-0002", "CA-0003", "CA-0004", "CA-0005",
                "CA-0006", "CA-0007", "CA-0008", "CA-0009", "CA-0010", "CA-0011",
            ),
            result.profiles.map { it.id },
        )

        // Every profile must have unique step IDs across quickSteps + wirelessGuide, and a readable guide.
        result.profiles.forEach { profile ->
            val allStepIds = profile.quickSteps.map { it.id } + profile.wirelessGuide?.steps.orEmpty().map { it.id }
            assertEquals("Duplicate step IDs in ${profile.id}", allStepIds.size, allStepIds.toSet().size)
            assertNotNull("Missing guide for ${profile.id}", result.guides[profile.id])
            assertTrue("Empty guide sections for ${profile.id}", result.guides[profile.id]!!.sections.isNotEmpty())
            assertNotNull("Missing persistent recoveryGuide for ${profile.id}", profile.recoveryGuide)
            assertTrue("Recovery steps empty for ${profile.id}", profile.recoveryGuide!!.steps.isNotEmpty())
            assertTrue("Sources empty for ${profile.id}", profile.sources.isNotEmpty())
            if (profile.completeness == ProfileCompleteness.INCOMPLETE) {
                assertTrue("Incomplete profile ${profile.id} must declare missingGaps", profile.missingGaps.isNotEmpty())
            } else {
                val visible = VehicleLibraryStateCodec.visibleSteps(profile, VehicleLibraryStateCodec.defaultBranches(profile))
                assertEquals("Actionable profile ${profile.id} should have 7 visible steps", 7, visible.size)
            }
        }

        // Preserve CA-0001 verified field baseline & separated storage.
        val h6 = result.profiles.first { it.id == "CA-0001" }
        assertEquals("8.1.0", h6.androidRelease)
        assertEquals(27, h6.sdk)
        assertEquals("Great_Wall", h6.manufacturer)
        assertEquals("Motors-CQ9056", h6.productModel)
        assertEquals("g6sa", h6.device)
        assertEquals(1920, h6.displayWidth)
        assertEquals(720, h6.displayHeight)
        assertEquals(160, h6.densityDpi)
        assertEquals(CapabilityStatus.VERIFIED, h6.usbEvidence.status)
        assertEquals(CapabilityStatus.UNKNOWN, h6.wirelessEvidence.status)
        assertNotNull(h6.totalStorageLabel)
        assertTrue(h6.dataPartitionLabel.orEmpty().contains("5,954,664 KiB"))
        assertTrue(h6.cpu.orEmpty().contains("6"))
        assertEquals(7, VehicleLibraryStateCodec.visibleSteps(h6, mapOf("entry_path" to "dudu_installed")).size)
        assertEquals(7, VehicleLibraryStateCodec.visibleSteps(h6, mapOf("entry_path" to "stock_authorized")).size)

        val h6Usb = h6.capabilities.first { it.id == "usb_adb_readonly" }
        assertEquals(CapabilityStatus.VERIFIED, h6Usb.status)
        assertTrue(h6Usb.tool.orEmpty().contains("CarADB V0.1.1"))
        assertTrue(h6Usb.tool.orEmpty().contains("mon231"))
        assertEquals(CapabilityStatus.UNKNOWN, h6.capabilities.first { it.id == "live_wallpaper" }.status)
        assertEquals(CapabilityStatus.UNKNOWN, h6.capabilities.first { it.id == "write_and_recovery" }.status)
        assertEquals(CapabilityStatus.UNKNOWN, h6.capabilities.first { it.id == "wireless_adb" }.status)

        // Preserve CA-0002 verified field baseline & separated storage (32 GB vs /data 8,449,184 KiB).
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
        assertTrue(x5.totalStorageLabel.orEmpty().contains("32 GB"))
        assertTrue(x5.dataPartitionLabel.orEmpty().contains("8,449,184 KiB"))
        assertEquals(CapabilityStatus.VERIFIED, x5.usbEvidence.status)
        assertEquals(CapabilityStatus.UNKNOWN, x5.wirelessEvidence.status)
        assertEquals(7, x5.quickSteps.size)

        // Ensure NONE of the newly researched community models are falsely upgraded to CarADB VERIFIED.
        val newModels = result.profiles.filter { it.id !in setOf("CA-0001", "CA-0002") }
        assertEquals(9, newModels.size)
        newModels.forEach { profile ->
            assertFalse("${profile.id} USB must not be VERIFIED", profile.usbEvidence.status == CapabilityStatus.VERIFIED)
            assertFalse("${profile.id} Wireless must not be VERIFIED", profile.wirelessEvidence.status == CapabilityStatus.VERIFIED)
        }

        // Verify incomplete models are honestly flagged.
        assertEquals(
            setOf("CA-0005", "CA-0007", "CA-0009"),
            result.profiles.filter { it.completeness == ProfileCompleteness.INCOMPLETE }.map { it.id }.toSet(),
        )
        // Verify CA-0010 is strictly separated from CA-0001 and has vendor branches.
        val h6Gen3 = result.profiles.first { it.id == "CA-0010" }
        assertEquals("9.0", h6Gen3.androidRelease)
        assertEquals(7, VehicleLibraryStateCodec.visibleSteps(h6Gen3, mapOf("vendor_unit" to "adayo_100a")).size)
        assertEquals(7, VehicleLibraryStateCodec.visibleSteps(h6Gen3, mapOf("vendor_unit" to "aptiv_403a")).size)
        assertNotNull(h6Gen3.wirelessGuide)

        // Strict audit: no HTML/JS, IPv4, email, API keys, or forbidden maintenance passwords/dialer codes in built-in text assets.
        val ipv4 = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")
        val email = Regex("""\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b""")
        root.walkTopDown()
            .filter { it.isFile && (it.extension == "json" || it.extension == "md") }
            .forEach { file ->
                val content = file.readText(Charsets.UTF_8)
                assertFalse("Unexpected <script in ${file.name}", content.contains("<script", ignoreCase = true))
                assertFalse("Unexpected javascript: in ${file.name}", content.contains("javascript:", ignoreCase = true))
                assertFalse("Unexpected IPv4 in ${file.name}", ipv4.containsMatchIn(content))
                assertFalse("Unexpected email in ${file.name}", email.containsMatchIn(content))
                assertFalse("Unexpected sk- key in ${file.name}", content.contains("sk-"))
                val forbidden = VehicleLibraryValidator.findForbiddenMaintenanceSecrets(content)
                assertTrue(
                    "Forbidden maintenance code/formula found in ${file.name}: $forbidden",
                    forbidden.isEmpty(),
                )
            }

        val h6Summary = h6.publicTechSummary()
        assertTrue(h6Summary.contains("CA-0001"))
        assertTrue(h6Summary.contains("android=8.1.0"))
        assertTrue(h6Summary.contains("dataPartition="))
        assertFalse(h6Summary.contains("VIN", ignoreCase = true))
        assertFalse(h6Summary.contains("TUID", ignoreCase = true))
        assertFalse(h6Summary.contains("ICCID", ignoreCase = true))
    }

    @Test
    fun degradesGracefullyWhenOneProfileIsCorruptedOrHasDuplicateStepsOrMissingImage() {
        val source = MapAssetTextSource(
            mapOf(
                "manifest.json" to """
                    {
                      "schemaVersion": 2,
                      "contentVersion": "2",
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
                      "schemaVersion": 2,
                      "contentVersion": "2",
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
                        },
                        {
                          "id": "s1",
                          "stepNumber": 2,
                          "title": "重复步骤应忽略"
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
        assertEquals(1, profile.quickSteps.size)
        assertNull(profile.quickSteps.single().imageAssetPath)
        assertNull(profile.sources[0].url)
        assertNull(profile.sources[1].url)
        assertEquals("https://example.com/doc", profile.sources[2].url)
        assertNotNull(result.guides["CA-9999"])
        assertTrue(result.guides["CA-9999"]!!.sections.isEmpty())
        assertTrue(result.warnings.size >= 6)
    }

    @Test
    fun returnsEmptyResultWithWarningWhenManifestMissing() {
        val result = VehicleLibraryLoader(MapAssetTextSource(emptyMap())).load()
        assertTrue(result.profiles.isEmpty())
        assertTrue(result.warnings.isNotEmpty())
    }
}

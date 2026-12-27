package com.sky22333.skyadb.vehicle

import com.sky22333.skyadb.ai.AiDiagnosticRouter
import com.sky22333.skyadb.ai.BuiltInDiagnosticTopic
import com.sky22333.skyadb.command.CommandRisk
import com.sky22333.skyadb.vehicle.launchers.CarLauncherCatalogLoader
import com.sky22333.skyadb.vehicle.launchers.LauncherSortMode
import com.sky22333.skyadb.vehicle.library.AssetTextSource
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLoader
import com.sky22333.skyadb.vehicle.library.VehicleSolutionStatus
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class DirAssetSource(private val root: File) : AssetTextSource {
    override fun openText(relativePath: String): String? {
        val file = File(root, relativePath)
        return if (file.isFile) file.readText(Charsets.UTF_8) else null
    }

    override fun exists(relativePath: String): Boolean = File(root, relativePath).isFile
}

class Phase4AiAndLaunchersTest {
    private fun realAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets/vehicle_library"),
            File("app/src/main/assets/vehicle_library"),
        )
        return candidates.first { it.isDirectory }
    }

    @Test
    fun routesBuiltInDiagnosticsAndBlocksHighRiskAiShell() {
        val topics = AiDiagnosticRouter.routeBuiltInCapabilities("H6 车机最近内存不够，CPU 卡顿，QQ音乐全屏弹窗偏左")
        assertTrue(BuiltInDiagnosticTopic.MEMORY in topics)
        assertTrue(BuiltInDiagnosticTopic.CPU in topics)
        assertTrue(BuiltInDiagnosticTopic.DISPLAY in topics)

        val r0 = AiDiagnosticRouter.classifyShellRisk("cat /proc/meminfo")
        assertEquals(CommandRisk.R0, r0.risk)
        assertFalse(r0.requiresUserConfirmation)
        assertFalse(r0.blocked)

        val r2 = AiDiagnosticRouter.classifyShellRisk("settings put global policy_control immersive.navigation=com.sfcar.launcher")
        assertEquals(CommandRisk.R2, r2.risk)
        assertTrue(r2.requiresUserConfirmation)
        assertFalse(r2.blocked)

        val r3 = AiDiagnosticRouter.classifyShellRisk("pm uninstall --user 0 com.android.systemui")
        assertEquals(CommandRisk.R3, r3.risk)
        assertTrue(r3.blocked)
    }

    @Test
    fun loadsH6SolutionStatusesAndExactly6LaunchersExcludingNiSA() {
        val root = realAssetsDir()
        val lib = VehicleLibraryLoader(DirAssetSource(root)).load()
        val h6 = lib.profiles.first { it.id == "CA-0001" }
        assertTrue(h6.generationNote.orEmpty().contains("Android 8.1"))
        assertTrue(h6.solutionItems.any { it.status == VehicleSolutionStatus.VERIFIED_SUCCESS })
        assertTrue(h6.solutionItems.any { it.status == VehicleSolutionStatus.NOT_APPLICABLE })
        assertTrue(h6.solutionItems.any { it.status == VehicleSolutionStatus.HISTORICAL })

        val catalog = CarLauncherCatalogLoader.load(DirAssetSource(root))
        assertEquals(6, catalog.launchers.size)
        assertFalse(catalog.launchers.any { it.name.contains("NiSA", ignoreCase = true) })
        assertTrue(catalog.reserveNotes.contains("NiSA"))
        catalog.launchers.forEach { item ->
            assertTrue("Missing preview path for ${item.id}", item.previewAssetPath.isNotBlank())
            assertTrue("Missing preview file for ${item.id}", File(root, item.previewAssetPath).isFile)
        }

        val lightSorted = CarLauncherCatalogLoader.filterAndSort(catalog.launchers, targetSdk = 27, sortMode = LauncherSortMode.LIGHTWEIGHT)
        assertEquals("Kesh Car", lightSorted.first().name)
    }
}

package com.sky22333.skyadb.apps

import com.sky22333.skyadb.model.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppInspectHelpersTest {
    @Test
    fun formatsApkSizeAcrossUnits() {
        assertEquals("", AppInspectHelpers.formatApkSize(null))
        assertEquals("", AppInspectHelpers.formatApkSize(-1L))
        assertEquals("512 B", AppInspectHelpers.formatApkSize(512L))
        assertEquals("2.0 KB", AppInspectHelpers.formatApkSize(2048L))
        assertEquals("12.5 MB", AppInspectHelpers.formatApkSize((12.5 * 1024 * 1024).toLong()))
        assertEquals("1.25 GB", AppInspectHelpers.formatApkSize((1.25 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun parsesUsersFromPmListUsersOutput() {
        val output = """
            Users:
            	UserInfo{0:Owner:c13} running
            	UserInfo{10:Driver:10}
            	UserInfo{0:Owner:c13} running
            Malformed line
        """.trimIndent()
        val users = AppInspectHelpers.parseUsers(output)
        assertEquals(2, users.size)
        assertEquals(0, users[0].id)
        assertEquals("Owner", users[0].name)
        assertTrue(users[0].running)
        assertEquals(10, users[1].id)
        assertEquals("Driver", users[1].name)
    }

    @Test
    fun filtersByTypeEnabledStateAndQuery() {
        val apps = listOf(
            AppInfo("com.example.enabled", "Enabled User", isSystem = false, enabled = true),
            AppInfo("com.example.disabled", "Disabled User", isSystem = false, enabled = false),
            AppInfo("com.android.settings", "Settings", isSystem = true, enabled = true),
            AppInfo("com.vendor.disabled", "Vendor Disabled", isSystem = true, enabled = false),
        )
        assertEquals(4, AppInspectHelpers.filterApps(apps, "", null, AppEnabledFilter.All).size)
        assertEquals(
            listOf("com.example.enabled", "com.android.settings"),
            AppInspectHelpers.filterApps(apps, "", null, AppEnabledFilter.Enabled).map { it.packageName },
        )
        assertEquals(
            listOf("com.example.disabled", "com.vendor.disabled"),
            AppInspectHelpers.filterApps(apps, "", null, AppEnabledFilter.Disabled).map { it.packageName },
        )
        assertEquals(
            listOf("com.example.disabled"),
            AppInspectHelpers.filterApps(apps, "disabled", false, AppEnabledFilter.Disabled).map { it.packageName },
        )
    }
}

package com.sky22333.skyadb.apps

import com.sky22333.skyadb.model.AppInfo
import com.sky22333.skyadb.model.DeviceUser
import java.util.Locale

enum class AppEnabledFilter {
    All,
    Enabled,
    Disabled,
}

object AppInspectHelpers {
    private val userLinePattern = Regex("""UserInfo\{(\d+):([^:}]+):[^}]*\}(?:\s*(running))?""", RegexOption.IGNORE_CASE)

    fun formatApkSize(bytes: Long?): String {
        if (bytes == null || bytes < 0L) return ""
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun parseUsers(output: String): List<DeviceUser> {
        return output.lineSequence()
            .mapNotNull { line ->
                val match = userLinePattern.find(line) ?: return@mapNotNull null
                val id = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                val name = match.groupValues[2].trim().ifEmpty { "User $id" }
                val running = match.groupValues[3].equals("running", ignoreCase = true)
                DeviceUser(id = id, name = name, running = running)
            }
            .distinctBy { it.id }
            .sortedBy { it.id }
            .toList()
    }

    fun filterApps(
        apps: List<AppInfo>,
        query: String,
        isSystemFilter: Boolean?,
        enabledFilter: AppEnabledFilter,
    ): List<AppInfo> {
        val trimmed = query.trim()
        return apps.filter { app ->
            val matchesType = isSystemFilter == null || app.isSystem == isSystemFilter
            val matchesEnabled = when (enabledFilter) {
                AppEnabledFilter.All -> true
                AppEnabledFilter.Enabled -> app.enabled
                AppEnabledFilter.Disabled -> !app.enabled
            }
            val matchesQuery = trimmed.isEmpty() ||
                app.packageName.contains(trimmed, ignoreCase = true) ||
                app.label.contains(trimmed, ignoreCase = true)
            matchesType && matchesEnabled && matchesQuery
        }
    }
}

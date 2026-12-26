package com.sky22333.skyadb.model

data class AppInfo(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val enabled: Boolean = true,
    val apkSizeBytes: Long? = null,
    val minSdkVersion: Int? = null,
    val versionName: String? = null,
)

data class DeviceUser(
    val id: Int,
    val name: String,
    val running: Boolean = false,
)

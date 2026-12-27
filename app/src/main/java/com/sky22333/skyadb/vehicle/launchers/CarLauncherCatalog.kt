package com.sky22333.skyadb.vehicle.launchers

import com.sky22333.skyadb.vehicle.library.AssetTextSource
import com.sky22333.skyadb.vehicle.library.VehicleLibraryValidator
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CarLauncherResource(
    val id: String = "",
    val name: String = "",
    val repo: String = "",
    val previewAssetPath: String = "",
    val recommendOrder: Int = 0,
    val recommendTag: String = "",
    val minAndroid: String = "",
    val minSdk: Int = 1,
    val sizeLabel: String = "",
    val sizeKb: Int = 0,
    val license: String = "",
    val stars: Int = 0,
    val updatedAt: String = "",
    val compatibilityStatus: String = "理论兼容",
    val summary: String = "",
    val homepageUrl: String = "",
    val releasesUrl: String = "",
    val screenshotSourceNote: String = "",
    val compatibilityNote: String = "",
)

@Serializable
data class CarLauncherCatalog(
    val schemaVersion: Int = 1,
    val updatedAt: String = "",
    val reserveNotes: String = "",
    val launchers: List<CarLauncherResource> = emptyList(),
)

enum class LauncherSortMode {
    RECOMMENDED,
    LIGHTWEIGHT,
    MIN_ANDROID,
}

object CarLauncherCatalogLoader {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    fun load(source: AssetTextSource): CarLauncherCatalog {
        val raw = source.openText("launchers.json") ?: return CarLauncherCatalog()
        val decoded = runCatching { json.decodeFromString(CarLauncherCatalog.serializer(), raw) }
            .getOrElse { return CarLauncherCatalog() }
        return decoded.copy(
            launchers = decoded.launchers.map { item ->
                val safePreview = item.previewAssetPath.takeIf {
                    VehicleLibraryValidator.isSafeRelativeAssetPath(it, "launcher_previews/", ".png") ||
                        VehicleLibraryValidator.isSafeRelativeAssetPath(it, "launcher_previews/", ".webp") ||
                        VehicleLibraryValidator.isSafeRelativeAssetPath(it, "launcher_previews/", ".jpg")
                }.orEmpty()
                item.copy(
                    previewAssetPath = safePreview,
                    homepageUrl = item.homepageUrl.takeIf(VehicleLibraryValidator::isSafeExternalHttpsUrl).orEmpty(),
                    releasesUrl = item.releasesUrl.takeIf(VehicleLibraryValidator::isSafeExternalHttpsUrl).orEmpty(),
                )
            },
        )
    }

    fun filterAndSort(
        items: List<CarLauncherResource>,
        targetSdk: Int?,
        sortMode: LauncherSortMode,
    ): List<CarLauncherResource> {
        val filtered = if (targetSdk != null && targetSdk > 0) {
            items.filter { it.minSdk <= targetSdk }
        } else {
            items
        }
        return when (sortMode) {
            LauncherSortMode.RECOMMENDED -> filtered.sortedBy { it.recommendOrder }
            LauncherSortMode.LIGHTWEIGHT -> filtered.sortedBy { it.sizeKb }
            LauncherSortMode.MIN_ANDROID -> filtered.sortedBy { it.minSdk }
        }
    }
}

package com.sky22333.skyadb.vehicle.library

object VehicleLibraryFilterEngine {
    fun filter(
        profiles: List<VehicleLibraryProfile>,
        query: String,
        brandFilter: VehicleBrandFilter,
        statusFilter: VehicleStatusFilter,
        favoritesOnly: Boolean,
        favoriteIds: Set<String>,
    ): List<VehicleLibraryProfile> {
        val tokens = query.trim().lowercase().split(Regex("""\s+""")).filter(String::isNotEmpty)
        return profiles.filter { profile ->
            matchesBrand(profile, brandFilter) &&
                matchesStatus(profile, statusFilter) &&
                (!favoritesOnly || profile.id in favoriteIds) &&
                matchesTokens(profile, tokens)
        }
    }

    fun hasVerifiedAccess(profile: VehicleLibraryProfile): Boolean {
        return profile.capabilities.any { cap ->
            cap.status == CapabilityStatus.VERIFIED &&
                (cap.id.contains("adb", ignoreCase = true) || cap.id.contains("access", ignoreCase = true))
        }
    }

    fun hasDocumentedContent(profile: VehicleLibraryProfile): Boolean {
        return profile.sources.isNotEmpty() || !profile.guidePath.isNullOrBlank() || profile.quickSteps.isNotEmpty()
    }

    private fun matchesBrand(profile: VehicleLibraryProfile, filter: VehicleBrandFilter): Boolean {
        val isHaval = profile.brand.contains("哈弗") || profile.brandEn.equals("Haval", ignoreCase = true)
        val isChangan = profile.brand.contains("长安") || profile.brandEn.equals("Changan", ignoreCase = true)
        return when (filter) {
            VehicleBrandFilter.ALL -> true
            VehicleBrandFilter.HAVAL -> isHaval
            VehicleBrandFilter.CHANGAN -> isChangan
            VehicleBrandFilter.OTHER_UNLISTED -> !isHaval && !isChangan
        }
    }

    private fun matchesStatus(profile: VehicleLibraryProfile, filter: VehicleStatusFilter): Boolean {
        return when (filter) {
            VehicleStatusFilter.ALL -> true
            VehicleStatusFilter.VERIFIED_ACCESS -> hasVerifiedAccess(profile)
            VehicleStatusFilter.DOCUMENTED -> hasDocumentedContent(profile)
            VehicleStatusFilter.PENDING_VERIFICATION -> !hasVerifiedAccess(profile)
        }
    }

    private fun matchesTokens(profile: VehicleLibraryProfile, tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return true
        val haystack = buildString {
            append(profile.id).append(' ')
            append(profile.brand).append(' ')
            append(profile.brandEn.orEmpty()).append(' ')
            append(profile.model).append(' ')
            append(profile.year).append(' ')
            append(profile.trim).append(' ')
            append(profile.displayTitle).append(' ')
            append(profile.platform.orEmpty()).append(' ')
            append(profile.androidRelease.orEmpty()).append(' ')
            append(profile.sdk?.toString().orEmpty()).append(' ')
            append(profile.manufacturer.orEmpty()).append(' ')
            append(profile.productModel.orEmpty()).append(' ')
            append(profile.device.orEmpty()).append(' ')
            append(profile.usbHintName.orEmpty()).append(' ')
            append(profile.storageLabel.orEmpty()).append(' ')
            profile.aliases.forEach { append(it).append(' ') }
            profile.firmwareIdentifiers.forEach { (k, v) -> append(k).append(' ').append(v).append(' ') }
        }.lowercase()
        return tokens.all { token -> haystack.contains(token) }
    }
}

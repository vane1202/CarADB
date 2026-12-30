package com.sky22333.skyadb.vehicle.library

object VehicleLibraryFilterEngine {
    fun availableBrands(profiles: List<VehicleLibraryProfile>): List<String> {
        return profiles
            .map { it.brand.trim() }
            .filter(String::isNotEmpty)
            .distinct()
    }

    fun filter(
        profiles: List<VehicleLibraryProfile>,
        query: String,
        brandSelection: VehicleBrandSelection,
        statusFilter: VehicleStatusFilter,
        favoritesOnly: Boolean,
        favoriteIds: Set<String>,
    ): List<VehicleLibraryProfile> {
        val tokens = query.trim().lowercase().split(Regex("""\s+""")).filter(String::isNotEmpty)
        return profiles.filter { profile ->
            matchesBrand(profile, brandSelection) &&
                matchesStatus(profile, statusFilter) &&
                (!favoritesOnly || profile.id in favoriteIds) &&
                matchesTokens(profile, tokens)
        }
    }

    fun hasVerifiedAccess(profile: VehicleLibraryProfile): Boolean {
        if (profile.usbEvidence.status == CapabilityStatus.VERIFIED ||
            profile.wirelessEvidence.status == CapabilityStatus.VERIFIED
        ) {
            return true
        }
        return profile.capabilities.any { cap ->
            cap.status == CapabilityStatus.VERIFIED &&
                (cap.id.contains("adb", ignoreCase = true) || cap.id.contains("access", ignoreCase = true))
        }
    }

    fun hasDocumentedContent(profile: VehicleLibraryProfile): Boolean {
        return profile.completeness == ProfileCompleteness.ACTIONABLE &&
            (profile.sources.isNotEmpty() || !profile.guidePath.isNullOrBlank() || profile.quickSteps.isNotEmpty())
    }

    private fun matchesBrand(profile: VehicleLibraryProfile, selection: VehicleBrandSelection): Boolean {
        return when (selection) {
            VehicleBrandSelection.All -> true
            is VehicleBrandSelection.Brand -> profile.brand.equals(selection.name, ignoreCase = true) ||
                profile.brandEn.equals(selection.name, ignoreCase = true)
            VehicleBrandSelection.Unlisted -> false
        }
    }

    private fun matchesStatus(profile: VehicleLibraryProfile, filter: VehicleStatusFilter): Boolean {
        return when (filter) {
            VehicleStatusFilter.ALL -> true
            VehicleStatusFilter.VERIFIED_ACCESS -> hasVerifiedAccess(profile)
            VehicleStatusFilter.DOCUMENTED -> hasDocumentedContent(profile)
            VehicleStatusFilter.INCOMPLETE -> profile.completeness == ProfileCompleteness.INCOMPLETE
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
            append(profile.applicableVersions).append(' ')
            append(profile.androidRelease.orEmpty()).append(' ')
            append(profile.sdk?.toString().orEmpty()).append(' ')
            append(profile.manufacturer.orEmpty()).append(' ')
            append(profile.productModel.orEmpty()).append(' ')
            append(profile.device.orEmpty()).append(' ')
            append(profile.usbHintName.orEmpty()).append(' ')
            append(profile.totalStorageLabel.orEmpty()).append(' ')
            append(profile.dataPartitionLabel.orEmpty()).append(' ')
            append(profile.storageLabel.orEmpty()).append(' ')
            profile.aliases.forEach { append(it).append(' ') }
            profile.firmwareIdentifiers.forEach { (k, v) -> append(k).append(' ').append(v).append(' ') }
        }.lowercase()
        return tokens.all { token -> haystack.contains(token) }
    }
}

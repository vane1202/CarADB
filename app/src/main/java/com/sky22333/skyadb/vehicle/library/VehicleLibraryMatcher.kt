package com.sky22333.skyadb.vehicle.library

object VehicleLibraryMatcher {
    private val placeholderValues = setOf("unknown", "未知", "n/a", "null", "none", "-")

    private fun normalize(value: String?): String? {
        val trimmed = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
        return if (trimmed.lowercase() in placeholderValues) null else trimmed
    }

    fun match(
        connected: ConnectedDeviceIdentity?,
        profiles: List<VehicleLibraryProfile>,
    ): VehicleMatchResult {
        if (connected == null) return VehicleMatchResult.Disconnected

        val manufacturer = normalize(connected.manufacturer)
        val model = normalize(connected.model)
        val device = normalize(connected.device)
        val brand = normalize(connected.brand)
        val sdk = connected.sdk?.takeIf { it > 0 }

        if (manufacturer == null && model == null && device == null && brand == null) {
            return VehicleMatchResult.UnknownDevice
        }

        val exactCandidates = mutableListOf<VehicleMatchCandidate>()
        val possibleCandidates = mutableListOf<VehicleMatchCandidate>()

        profiles.forEach { profile ->
            val pMan = normalize(profile.manufacturer)
            val pModel = normalize(profile.productModel)
            val pDevice = normalize(profile.device)

            val manExact = pMan != null && manufacturer != null && manufacturer.equals(pMan, ignoreCase = true)
            val modelExact = pModel != null && model != null && model.equals(pModel, ignoreCase = true)
            val deviceExact = pDevice != null && device != null && device.equals(pDevice, ignoreCase = true)

            if (pMan != null && pModel != null && pDevice != null && manExact && modelExact && deviceExact) {
                val matchedFields = mutableListOf("manufacturer", "model", "device")
                val kind = if (sdk != null && profile.sdk != null && sdk == profile.sdk) {
                    matchedFields += "sdk"
                    VehicleMatchKind.EXACT
                } else {
                    VehicleMatchKind.EXACT_FIRMWARE_UNVERIFIED
                }
                exactCandidates += VehicleMatchCandidate(profile, kind, matchedFields)
                return@forEach
            }

            // Partial matching never relies on Android version/SDK alone.
            val partialFields = mutableListOf<String>()
            if (manExact) partialFields += "manufacturer"
            if (modelExact) partialFields += "model"
            if (deviceExact) partialFields += "device"
            if (brand != null) {
                val brandHit = brand.equals(profile.brand, ignoreCase = true) ||
                    (profile.brandEn != null && brand.equals(profile.brandEn, ignoreCase = true)) ||
                    (pMan != null && brand.equals(pMan, ignoreCase = true))
                if (brandHit) partialFields += "brand"
            }

            if (partialFields.isNotEmpty()) {
                possibleCandidates += VehicleMatchCandidate(
                    profile = profile,
                    kind = VehicleMatchKind.POSSIBLE,
                    matchedFields = partialFields,
                )
            }
        }

        return when {
            exactCandidates.isNotEmpty() -> {
                val best = exactCandidates.firstOrNull { it.kind == VehicleMatchKind.EXACT }
                    ?: exactCandidates.first()
                VehicleMatchResult.Matched(best)
            }
            possibleCandidates.isNotEmpty() -> VehicleMatchResult.PossibleMatches(
                possibleCandidates.sortedByDescending { it.matchedFields.size },
            )
            else -> VehicleMatchResult.UnknownDevice
        }
    }
}

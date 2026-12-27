package com.sky22333.skyadb.command

enum class CommandRisk {
    R0,
    R1,
    R2,
    R3,
}

data class CommandSpec(
    val id: String,
    val title: String,
    val risk: CommandRisk,
    val template: String,
    val description: String,
    val defaultEnabled: Boolean = true,
)

data class CommandSessionContext(
    val sessionId: String,
    val deviceKey: String,
    val userId: Int,
    val matchedProfileId: String? = null,
)

enum class VerificationStatus {
    NOT_TESTED,
    PASSED,
    FAILED,
    CONFLICT,
}

data class OperationJournalEntry(
    val id: String,
    val timestampMillis: Long,
    val commandId: String,
    val risk: CommandRisk,
    val sessionId: String,
    val deviceKey: String,
    val targetSummary: String,
    val previousValue: String?,
    val expectedValue: String?,
    val actualValue: String?,
    val exitCode: Int?,
    val verificationStatus: VerificationStatus,
    val note: String = "",
)

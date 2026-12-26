package com.sky22333.skyadb.ui

import android.provider.MediaStore
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.MainActivity
import com.sky22333.skyadb.R
import com.sky22333.skyadb.diagnostics.*
import com.sky22333.skyadb.i18n.appString
import com.sky22333.skyadb.vehicle.*
import java.net.SocketTimeoutException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@SdkSuppress(minSdkVersion = 29)
class TrialReportTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun oneTapSavesOnlyApprovedFields() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val resolver = AppServices.context.contentResolver
            val downloads = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            fun lastId() = resolver.query(downloads, arrayOf("_id"), "_display_name LIKE ? AND is_pending = 0",
                arrayOf("CarADB-%.txt"), "_id DESC")!!.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
            val before = lastId()
            UsbDiagnostics(UsbStage.Handshake).failure(SocketTimeoutException("secret-token 192.0.2.1"))
            TrialLog.record(TrialEvent.SNAPSHOT, snapshot = VehicleSnapshot(
                manufacturer = "Great_Wall", model = "Motors-CQ9056", device = "g6sa", sdk = 27,
                hardware = "secret-serial", policyControl = "account@example.invalid",
                errors = mapOf(VehicleQuery.STORAGE to VehicleError.DENIED),
            ))
            compose.onNodeWithText(appString(R.string.trial_export)).performScrollTo().performClick()
            compose.waitUntil(10000) { lastId() > before }
            val file = android.content.ContentUris.withAppendedId(downloads, lastId())
            val report = resolver.openInputStream(file)!!.bufferedReader().use { reader -> reader.readText() }
            assertTrue(report.contains("profile=H6"))
            assertTrue(report.contains("STORAGE=DENIED"))
            assertTrue(report.contains("超时"))
            for (secret in listOf("secret-token", "192.0.2.1", "secret-serial", "account@example.invalid", "Motors-CQ9056")) {
                assertFalse(report.contains(secret))
            }
        }
    }
}

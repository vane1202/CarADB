package com.sky22333.skyadb.diagnostics

import android.content.ContentValues
import android.app.Application
import androidx.core.database.sqlite.transaction
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.sky22333.skyadb.BuildConfig
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.VehicleQuery
import com.sky22333.skyadb.vehicle.VehicleError
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class TrialEvent(val label: String) {
    START("应用进程启动"), FOREGROUND("进入前台"), BACKGROUND("离开前台"),
    ATTACH("USB 插入"), SCAN("枚举 USB ADB 接口"), ASK("申请平板 USB 权限"),
    GRANTED("已允许 USB 访问"), DENIED("拒绝 USB 访问"), DETACH("USB 拔出"),
    CONNECT("尝试 USB 连接"), CONNECTED("USB ADB 连接成功"), WIFI("尝试无线连接"),
    WIFI_OK("无线连接成功"), WIFI_FAIL("无线连接失败"), CANCEL("连接取消"),
    DISCONNECT("连接结束"), LOST("连接丢失"), MANUAL("点击断开"),
    STAGE("USB 阶段开始"), OK("阶段完成"), FAILED("失败"), TIMEOUT("超时"),
    AUTO("自动采集开始"), REFRESH("按需读取或刷新"), SNAPSHOT("采集完成"),
    READ_FAILED("采集失败"), STOP("采集取消"), COPY("复制脱敏摘要"),
    QUERY("查询开始"), RESULT("查询结果"),
}

internal data class TrialStatus(val count: Int = 0, val recent: List<String> = emptyList(), val failed: Boolean = false)

internal object TrialLog {
    private const val LIMIT = 3000
    private val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val state = MutableStateFlow(TrialStatus())
    val status = state.asStateFlow()
    @Volatile
    private var clearEpoch: Long = 0L
    private lateinit var app: Application
    private val db by lazy {
        SQLiteDatabase.openOrCreateDatabase(File(app.noBackupFilesDir, "car-trial.db"), null).apply {
            execSQL("CREATE TABLE IF NOT EXISTS events(id INTEGER PRIMARY KEY, entry TEXT NOT NULL)")
        }
    }

    fun initialize(application: Application) {
        app = application
        record(TrialEvent.START)
    }

    // Only fixed event names, typed numbers and the allowlisted snapshot can reach storage.
    fun record(
        event: TrialEvent,
        stage: UsbStage? = null,
        millis: Long? = null,
        count: Int? = null,
        snapshot: VehicleSnapshot? = null,
        field: VehicleQuery? = null,
        error: VehicleError? = null,
    ) {
        if (!BuildConfig.DEBUG || !::app.isInitialized) return
        val time = System.currentTimeMillis()
        val capturedEpoch = clearEpoch
        scope.launch {
            if (capturedEpoch != clearEpoch) return@launch
            try {
                val entry = buildString {
                    append(SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date(time)))
                    append("  ").append(event.label)
                    stage?.let { append(" · ").append(app.getString(it.title)) }
                    field?.let { append(" · ").append(it.name) }
                    if (event == TrialEvent.RESULT) append("  ").append(error?.name ?: "OK")
                    millis?.let { append("  ").append(it).append(" ms") }
                    count?.let { append("  ×").append(it) }
                    if (event == TrialEvent.START) append("  Android SDK ").append(Build.VERSION.SDK_INT)
                    snapshot?.let {
                        append("  复用字段=").append(it.fromDeviceInfo.joinToString { source -> source.name })
                        append("\n  ").append(it.redactedSummary().replace("\n", "\n  "))
                    }
                }
                db.transaction {
                    execSQL("INSERT INTO events(entry) VALUES (?)", arrayOf(entry))
                    execSQL("DELETE FROM events WHERE id <= (SELECT MAX(id) FROM events) - $LIMIT")
                }
                val size = db.compileStatement("SELECT COUNT(*) FROM events").use { it.simpleQueryForLong().toInt() }
                val recent = db.rawQuery("SELECT entry FROM events ORDER BY id DESC LIMIT 5", null).use { rows ->
                    buildList { while (rows.moveToNext()) add(rows.getString(0).substringBefore('\n')) }
                }
                state.value = TrialStatus(size, recent, state.value.failed)
            } catch (_: Exception) {
                state.value = state.value.copy(failed = true)
            }
        }
    }

    fun filename() = "CarADB-" + SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date()) + ".txt"

    suspend fun readAllEntries(): List<String> {
        if (!BuildConfig.DEBUG || !::app.isInitialized) return emptyList()
        return withContext(dispatcher) {
            db.rawQuery("SELECT entry FROM events ORDER BY id", null).use { rows ->
                buildList { while (rows.moveToNext()) add(rows.getString(0)) }
            }
        }
    }

    suspend fun verifyPersistedCount(): Int {
        if (!BuildConfig.DEBUG || !::app.isInitialized) return 0
        return withContext(dispatcher) {
            db.compileStatement("SELECT COUNT(*) FROM events").use { it.simpleQueryForLong().toInt() }
        }
    }

    /** Clears persisted field-test logs behind queued writes without touching keys, configs, or exported files. */
    suspend fun clear(): Int {
        clearEpoch++
        if (!BuildConfig.DEBUG || !::app.isInitialized) {
            state.value = TrialStatus(0, emptyList(), false)
            return 0
        }
        return withContext(dispatcher) {
            var deleted = 0
            db.transaction {
                deleted = db.delete("events", null, null)
            }
            state.value = TrialStatus(count = 0, recent = emptyList(), failed = false)
            deleted
        }
    }

    // Ordered behind queued writes. No system log, raw exception or shell transcript is exported.
    suspend fun export(destination: Uri? = null): String = withContext(dispatcher) {
        val name = filename()
        val resolver = app.contentResolver
        val cache = com.sky22333.skyadb.vehicle.VehicleCacheTelemetry.metrics.value
        val sessionId = ReportContextTracker.currentSessionId() ?: "none"
        val captureTime = cache.lastCapturedAtMillis?.let {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(it))
        } ?: "未采集"
        val report = buildString {
            appendLine("CarADB ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE} · ${BuildConfig.GIT_COMMIT}) | 实车测试记录 | 脱敏版")
            appendLine("会话ID=$sessionId | 缓存命中=${cache.hits} hits/${cache.misses} misses/${cache.invalidations} invalidations | 数据采集时间=$captureTime")
            appendLine("本地时间按记录顺序排列，最多保留最近 $LIMIT 条。每次进程启动另起一段。")
            appendLine("profile=H6 表示三项身份匹配且 SDK 27。H6_UNVERIFIED 表示固件未验证。")
            appendLine("GENERIC 表示通用设备。DENIED=拒绝，TIMEOUT=超时，UNAVAILABLE=未提供。")
            if (state.value.failed) appendLine("注意：本进程出现过记录写入失败，时间线可能不完整。")
            db.rawQuery("SELECT entry FROM events ORDER BY id", null).use { rows ->
                check(rows.count > 0)
                appendLine("共 ${rows.count} 条")
                while (rows.moveToNext()) appendLine(rows.getString(0))
            }
        }
        val uri = destination ?: if (Build.VERSION.SDK_INT >= 29) {
            checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }))
        } else error("Choose a destination")
        try {
            checkNotNull(resolver.openOutputStream(uri, "wt")).bufferedWriter(Charsets.UTF_8).use { it.write(report) }
            if (destination == null && Build.VERSION.SDK_INT >= 29) {
                check(resolver.update(uri, ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }, null, null) == 1)
            }
            name
        } catch (error: Exception) {
            if (destination == null) runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }
}

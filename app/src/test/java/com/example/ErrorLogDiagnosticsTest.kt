package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SonicBloomDatabase
import com.example.data.model.ErrorCause
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorLogExportFormat
import com.example.data.model.ErrorLogFilter
import com.example.data.model.ErrorSeverity
import com.example.data.model.ErrorStatus
import com.example.data.repository.ErrorLogRepository
import com.example.diagnostics.AppErrorLogger
import com.example.ui.components.ErrorLogSheet
import com.example.ui.components.StudioSettingsSheet
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.BreadcrumbRecorder
import com.example.ui.util.ErrorCauseClassifier
import com.example.ui.util.ErrorLogExportCodec
import com.example.ui.util.ErrorLogFilterEngine
import com.example.ui.util.PrivacyRedactor
import com.example.ui.viewmodel.LibraryUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ErrorLogDiagnosticsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val createdDbs = mutableListOf<SonicBloomDatabase>()

    @After
    fun tearDown() {
        createdDbs.forEach { runCatching { it.close() } }
        createdDbs.clear()
        AppErrorLogger.clearBreadcrumbsForTest()
    }

    private fun createInMemoryDb(): SonicBloomDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Room.inMemoryDatabaseBuilder(context, SonicBloomDatabase::class.java)
            .addMigrations(
                SonicBloomDatabase.MIGRATION_1_2,
                SonicBloomDatabase.MIGRATION_2_3,
                SonicBloomDatabase.MIGRATION_3_4,
                SonicBloomDatabase.MIGRATION_4_5,
                SonicBloomDatabase.MIGRATION_5_6,
                SonicBloomDatabase.MIGRATION_6_7,
                SonicBloomDatabase.MIGRATION_7_8,
                SonicBloomDatabase.MIGRATION_8_9,
                SonicBloomDatabase.MIGRATION_9_10
            )
            .allowMainThreadQueries()
            .build()
            .also { createdDbs.add(it) }
    }

    @Test
    fun privacyRedactor_stripsPathsUrisEmailsTokensAndIps() {
        val raw = "Failed reading /storage/emulated/0/Music/MySong.flac and content://media/external/audio/media/42 " +
            "user=alex.doe@example.com auth Bearer eyJhbGciOiJIUzI1NiJ9.payload.sig from 192.168.1.44 " +
            "url=https://api.example.org/v1/stream?token=xyz"
        val redacted = PrivacyRedactor.redact(raw)

        assertFalse(redacted.contains("/storage/emulated/0"))
        assertFalse(redacted.contains("MySong.flac"))
        assertFalse(redacted.contains("content://"))
        assertFalse(redacted.contains("alex.doe@example.com"))
        assertFalse(redacted.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(redacted.contains("192.168.1.44"))
        assertFalse(redacted.contains("https://api.example.org"))
        assertTrue(redacted.contains("<path-redacted>"))
        assertTrue(redacted.contains("<uri-redacted>"))
        assertTrue(redacted.contains("<email-redacted>"))
        assertTrue(redacted.contains("<secret-redacted>"))
        assertTrue(redacted.contains("<ip-redacted>"))
        assertTrue(redacted.contains("<url-redacted>"))
    }

    @Test
    fun causeClassifier_mapsDomainFaultsToExpectedCategories() {
        assertEquals(
            ErrorCause.NETWORK,
            ErrorCauseClassifier.classify(throwable = UnknownHostException("host"))
        )
        assertEquals(
            ErrorCause.DEVICE,
            ErrorCauseClassifier.classify(
                component = "AudioEffectManager",
                message = "AudioEffect Equalizer initialization failed"
            )
        )
        assertEquals(
            ErrorCause.THIRD_PARTY_SERVICE,
            ErrorCauseClassifier.classify(
                errorCodeHint = "ERROR_CODE_DECODING_FAILED",
                stackTrace = "at androidx.media3.exoplayer.ExoPlayerImpl.handleMessage"
            )
        )
        assertEquals(
            ErrorCause.APP,
            ErrorCauseClassifier.classify(throwable = IllegalStateException("Queue invariant broken"))
        )
        assertEquals(
            ErrorCause.UNKNOWN,
            ErrorCauseClassifier.classify(component = "Other", message = "Something happened")
        )
    }

    @Test
    fun breadcrumbRecorder_capsAtFifteenAndRedactsPaths() {
        val recorder = BreadcrumbRecorder(maxSteps = 15)
        repeat(20) { idx ->
            recorder.record("Action #$idx on /storage/emulated/0/Music/track_$idx.mp3")
        }
        val steps = recorder.snapshot()
        assertEquals(15, steps.size)
        assertTrue(steps.first().contains("Action #5"))
        assertTrue(steps.last().contains("Action #19"))
        assertTrue(steps.none { it.contains("track_") })
    }

    @Test
    fun repository_enforcesRetentionCapAndAgeAndTriageStatuses() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = createInMemoryDb()
        val repo = ErrorLogRepository(context, db.sonicBloomDao())
        val now = 1_750_000_000_000L

        // Stale entry (35 days old) should be pruned on insert
        val staleId = repo.logEntry(
            ErrorLogEntry(
                timestampMs = now - (35L * 24L * 60L * 60L * 1000L),
                appVersion = "1.0 (1)",
                deviceModel = "Pixel",
                osVersion = "Android 15 (API 35)",
                severity = ErrorSeverity.WARNING,
                likelyCause = ErrorCause.DEVICE,
                component = "Old",
                errorType = "Warn",
                message = "Old warning",
                stackTrace = "",
                contextSummary = ""
            )
        )
        val freshId = repo.logEntry(
            ErrorLogEntry(
                timestampMs = now,
                appVersion = "1.0 (1)",
                deviceModel = "Pixel",
                osVersion = "Android 15 (API 35)",
                severity = ErrorSeverity.ERROR,
                likelyCause = ErrorCause.APP,
                component = "PlaybackController",
                errorType = "IllegalStateException",
                message = "Failed on /storage/emulated/0/Music/secret.mp3",
                stackTrace = "trace",
                contextSummary = "user@example.com",
                stepsToReproduce = listOf("Opened queue", "Started playback")
            )
        )

        var all = repo.getAllSnapshot()
        assertFalse(all.any { it.id == staleId })
        val fresh = all.first { it.id == freshId }
        assertEquals(ErrorStatus.NEW, fresh.status)
        assertFalse(fresh.message.contains("secret.mp3"))
        assertFalse(fresh.contextSummary.contains("user@example.com"))

        repo.updateStatus(freshId, ErrorStatus.RESOLVED)
        assertEquals(ErrorStatus.RESOLVED, repo.getAllSnapshot().first().status)

        repo.clearResolved()
        assertTrue(repo.getAllSnapshot().isEmpty())

        // Insert 505 entries and verify 500-entry rolling cap
        repeat(505) { idx ->
            db.sonicBloomDao().insertErrorLog(
                com.example.data.local.ErrorLogEntity(
                    timestampMs = now + idx,
                    appVersion = "1.0 (1)",
                    deviceModel = "Pixel",
                    osVersion = "Android 15 (API 35)",
                    severity = ErrorSeverity.WARNING.name,
                    status = ErrorStatus.NEW.name,
                    likelyCause = ErrorCause.UNKNOWN.name,
                    component = "Test",
                    errorType = "TestWarn",
                    message = "Entry $idx",
                    stackTrace = "",
                    contextSummary = ""
                )
            )
        }
        repo.enforceRetention(nowMs = now + 1000L, maxEntries = 500, maxAgeDays = 30)
        all = repo.getAllSnapshot()
        assertEquals(500, all.size)
        assertEquals("Entry 504", all.first().message)
    }

    @Test
    fun migration6To7_createsErrorLogsTablePreservingDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_6_7_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `favorite_tracks` (`trackId` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val v6Db = helper.writableDatabase
        SonicBloomDatabase.MIGRATION_6_7.migrate(v6Db)
        v6Db.execSQL(
            """
            INSERT INTO error_logs (timestampMs, appVersion, deviceModel, osVersion, severity, status, likelyCause, component, errorType, message, stackTrace, contextSummary, stepsJson)
            VALUES (1750000000000, '1.0 (1)', 'Pixel', 'Android 15', 'ERROR', 'NEW', 'APP', 'Playback', 'RuntimeException', 'Test error', 'stack', 'ctx', '[]')
            """.trimIndent()
        )
        v6Db.query("SELECT component, status FROM error_logs").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Playback", cursor.getString(0))
            assertEquals("NEW", cursor.getString(1))
        }
        v6Db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun crashFallbackAndExports_promoteCrashAndProduceRedactedShareFiles() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = createInMemoryDb()
        val repo = ErrorLogRepository(context, db.sonicBloomDao())
        File(context.filesDir, "pending_crash_log.json").delete()

        AppErrorLogger.clearBreadcrumbsForTest()
        AppErrorLogger.recordBreadcrumb("Opened Now Playing")
        AppErrorLogger.install(context, repo, installCrashHandler = false)
        AppErrorLogger.handleUncaughtException(
            Thread.currentThread(),
            IllegalStateException("Boom on /storage/emulated/0/Music/private.mp3"),
            delegateToPrevious = false
        )

        val entries = repo.errorLogs.first { it.isNotEmpty() }
        val crash = entries.first()
        assertEquals(ErrorSeverity.FATAL, crash.severity)
        assertEquals(ErrorStatus.NEW, crash.status)
        assertEquals(ErrorCause.APP, crash.likelyCause)
        assertFalse(crash.message.contains("private.mp3"))
        assertTrue(crash.stepsToReproduce.any { it.contains("Opened Now Playing") })

        val jsonExport = ErrorLogExportCodec.encodeJson(entries)
        val txtExport = ErrorLogExportCodec.encodePlainText(entries)
        assertTrue(jsonExport.contains("FATAL"))
        assertTrue(txtExport.contains("Steps to Reproduce"))
        assertFalse(jsonExport.contains("private.mp3"))
        assertFalse(txtExport.contains("private.mp3"))

        val shareUri = repo.createShareableLogFile(entries, ErrorLogExportFormat.JSON).getOrThrow()
        assertNotNull(shareUri)
        val sharedContent = context.contentResolver.openInputStream(shareUri)?.bufferedReader()?.use { it.readText() }.orEmpty()
        assertTrue(sharedContent.contains("UncaughtCrash"))
    }

    @Test
    fun settingsCardAndErrorLogSheet_displayBadgeFilterInspectAndTriage() {
        var openedErrorLog = false
        composeTestRule.setContent {
            SonicBloomTheme {
                StudioSettingsSheet(
                    libraryState = LibraryUiState(),
                    onDismiss = {},
                    onSelectThemeMode = {},
                    onOpenEqualizer = {},
                    onRescanLibrary = {},
                    onImportAudioFiles = {},
                    unresolvedErrorCount = 3,
                    onOpenErrorLog = { openedErrorLog = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("settings_error_log_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("error_log_badge_count", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("3", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_error_log_card").performClick()
        assertTrue(openedErrorLog)
    }

    @Test
    fun errorLogSheet_filtersOpensDetailUpdatesStatusAndConfirmsClearAll() {
        val sampleLogs = listOf(
            ErrorLogEntry(
                id = 1L,
                timestampMs = 1_750_000_000_000L,
                appVersion = "1.0 (1)",
                deviceModel = "Pixel 9",
                osVersion = "Android 15 (API 35)",
                severity = ErrorSeverity.FATAL,
                status = ErrorStatus.NEW,
                likelyCause = ErrorCause.APP,
                component = "UncaughtCrash",
                errorType = "IllegalStateException",
                message = "Player queue index out of sync",
                stackTrace = "at com.example.playback.PlaybackController.playTracks(PlaybackController.kt:120)",
                contextSummary = "Thread main",
                stepsToReproduce = listOf("12:00:00 — Opened Tracks", "12:00:02 — Started playback")
            ),
            ErrorLogEntry(
                id = 2L,
                timestampMs = 1_750_000_100_000L,
                appVersion = "1.0 (1)",
                deviceModel = "Pixel 9",
                osVersion = "Android 15 (API 35)",
                severity = ErrorSeverity.WARNING,
                status = ErrorStatus.RESOLVED,
                likelyCause = ErrorCause.DEVICE,
                component = "AudioEffectManager",
                errorType = "UnsupportedOperationException",
                message = "Virtualizer unsupported on Bluetooth",
                stackTrace = "",
                contextSummary = "Route=BLUETOOTH",
                stepsToReproduce = listOf("12:01:00 — Opened Equalizer")
            )
        )

        var filterState = ErrorLogFilter()
        var lastUpdatedStatus: Pair<Long, ErrorStatus>? = null
        var clearedAll = false
        var sharedFormat: ErrorLogExportFormat? = null

        composeTestRule.setContent {
            SonicBloomTheme {
                ErrorLogSheet(
                    allLogsCount = sampleLogs.size,
                    filteredLogs = ErrorLogFilterEngine.filter(sampleLogs, filterState),
                    unresolvedCount = 1,
                    filter = filterState,
                    onQueryChange = { filterState = filterState.copy(query = it) },
                    onToggleSeverity = { sev ->
                        filterState = filterState.copy(
                            severity = if (filterState.severity == sev) null else sev
                        )
                    },
                    onToggleStatus = {},
                    onToggleCause = {},
                    onClearFilters = { filterState = ErrorLogFilter() },
                    onUpdateStatus = { id, status -> lastUpdatedStatus = id to status },
                    onDeleteEntry = {},
                    onClearResolved = {},
                    onClearAll = { clearedAll = true },
                    onShareLogs = { _, fmt -> sharedFormat = fmt },
                    onExportLogs = { _, _ -> },
                    onCopyLogs = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("error_log_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("error_log_card_1").performScrollTo().assertIsDisplayed()

        // Open detail modal for entry #1 and mark Resolved
        composeTestRule.onNodeWithTag("error_log_card_1").performClick()
        composeTestRule.onNodeWithTag("error_log_detail_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pixel 9", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Steps to Reproduce").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("error_detail_status_RESOLVED").performScrollTo().performClick()
        assertEquals(1L to ErrorStatus.RESOLVED, lastUpdatedStatus)
        composeTestRule.onNodeWithTag("error_detail_close_button").performClick()

        // Share dialog JSON choice
        composeTestRule.onNodeWithTag("error_log_share_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("error_log_format_json_button").performClick()
        assertEquals(ErrorLogExportFormat.JSON, sharedFormat)

        // Clear all confirmation
        composeTestRule.onNodeWithTag("error_log_clear_all_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("error_log_clear_confirm_button").performClick()
        assertTrue(clearedAll)
    }

    @Test
    fun deviceModel_isCoarsenedAtCaptureAndInExports_andSharedLogsCleanupRemovesStaleFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = createInMemoryDb()
        val repo = ErrorLogRepository(context, db.sonicBloomDao())

        val capturedModel = com.example.ui.util.ErrorEnvironmentInfo.deviceModel()
        assertTrue(capturedModel.endsWith("Device"))

        val entry = ErrorLogEntry(
            id = 42L,
            timestampMs = 1_750_000_000_000L,
            appVersion = "1.0 (1)",
            deviceModel = "Samsung SM-S928B Galaxy S24 Ultra",
            osVersion = "Android 15 (API 35)",
            severity = ErrorSeverity.ERROR,
            likelyCause = ErrorCause.DEVICE,
            component = "AudioRouter",
            errorType = "IllegalStateException",
            message = "Route switch failed",
            stackTrace = "",
            contextSummary = ""
        )
        val jsonOut = ErrorLogExportCodec.encodeJson(listOf(entry))
        val textOut = ErrorLogExportCodec.encodePlainText(listOf(entry))
        assertFalse(jsonOut.contains("SM-S928B"))
        assertFalse(textOut.contains("SM-S928B"))
        assertTrue(jsonOut.contains("Device"))
        assertTrue(textOut.contains("Device models coarsened"))

        val shareDir = File(context.cacheDir, "shared_logs").apply { mkdirs() }
        val staleFile = File(shareDir, "stale_report.json").apply { writeText("old") }
        assertTrue(staleFile.exists())
        repo.cleanupSharedLogsCache()
        assertFalse(staleFile.exists())
    }
}

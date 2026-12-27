package com.example

import android.appwidget.AppWidgetManager
import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.core.net.toUri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesRepository
import com.example.data.local.SonicBloomDatabase
import com.example.data.repository.SafImporter
import com.example.data.repository.WaveformPreIndexWorker
import com.example.diagnostics.AppErrorLogger
import com.example.playback.PlaybackController
import com.example.playback.SonicBloomPlaybackService
import com.example.widget.SonicBloomWidgetProvider
import com.example.widget.WidgetLayoutTier
import com.example.widget.WidgetRenderSignature
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CodeReviewRemediationP1P2Test {

    private lateinit var context: Context
    private val createdDbs = mutableListOf<SonicBloomDatabase>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SonicBloomWidgetProvider.clearRenderCacheForTest()
    }

    @After
    fun tearDown() {
        createdDbs.forEach { runCatching { it.close() } }
        createdDbs.clear()
        SonicBloomWidgetProvider.clearRenderCacheForTest()
        AppErrorLogger.clearBreadcrumbsForTest()
    }

    private fun createInMemoryDb(): SonicBloomDatabase {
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
    fun safImporter_handlesSecurityExceptionOnPersistablePermission_andCountsNonPersistable() = runBlocking {
        val db = createInMemoryDb()
        val throwingResolver = object : ContentResolver(context) {
            override fun takePersistableUriPermission(uri: Uri, modeFlags: Int) {
                throw SecurityException("Mock persistable permission denied for $uri")
            }
        }
        val wrappedContext = object : ContextWrapper(context) {
            override fun getContentResolver(): ContentResolver = throwingResolver
        }
        val importer = SafImporter(
            context = wrappedContext,
            dao = db.sonicBloomDao(),
            artCacheDirProvider = { File(context.cacheDir, "test_art").apply { mkdirs() } },
            onArtCacheChanged = {}
        )

        val result = importer.importAudioUris(listOf("content://mock.provider/audio/123".toUri()))
        assertEquals(1, result.nonPersistableCount)
    }

    @Test
    fun waveformPreIndexWorker_enforcesChargingAndBatteryNotLowConstraints() {
        val request = WaveformPreIndexWorker.buildWorkRequest()
        assertTrue(request.workSpec.constraints.requiresCharging())
        assertTrue(request.workSpec.constraints.requiresBatteryNotLow())
    }

    @Test
    fun playbackController_positionTicksUpdateMiniPlayerWithoutMutatingHeaderState() {
        val db = createInMemoryDb()
        val prefs = PreferencesRepository(context)
        val repo = com.example.data.repository.MusicLibraryRepository(context, db.sonicBloomDao(), db)
        val controller = PlaybackController(context, repo, prefs)

        controller.updatePositionForTesting(positionMs = 1_000L, durationMs = 180_000L)
        val headerAfterDurationInit = controller.headerState.value
        assertEquals(1_000L, controller.miniPlayerState.value.positionMs)

        controller.updatePositionForTesting(positionMs = 45_000L, durationMs = 180_000L)
        assertEquals(45_000L, controller.miniPlayerState.value.positionMs)
        assertSame(headerAfterDurationInit, controller.headerState.value)
    }

    @Test
    fun widgetProvider_sizesArtByTierAndAppliesPartialRemoteViews() {
        assertEquals(96, SonicBloomWidgetProvider.targetArtworkSizePx(WidgetLayoutTier.COMPACT))
        assertEquals(128, SonicBloomWidgetProvider.targetArtworkSizePx(WidgetLayoutTier.STANDARD))
        assertEquals(192, SonicBloomWidgetProvider.targetArtworkSizePx(WidgetLayoutTier.EXPANDED))

        val artFile = File(context.cacheDir, "widget_test_art.png")
        val largeBmp = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.MAGENTA)
        }
        FileOutputStream(artFile).use { out ->
            largeBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        largeBmp.recycle()

        val compactBmp = SonicBloomWidgetProvider.decodeWidgetArtwork(
            context = context,
            artUriString = artFile.absolutePath,
            targetMaxDimPx = SonicBloomWidgetProvider.targetArtworkSizePx(WidgetLayoutTier.COMPACT)
        )
        val expandedBmp = SonicBloomWidgetProvider.decodeWidgetArtwork(
            context = context,
            artUriString = artFile.absolutePath,
            targetMaxDimPx = SonicBloomWidgetProvider.targetArtworkSizePx(WidgetLayoutTier.EXPANDED)
        )
        assertNotNull(compactBmp)
        assertNotNull(expandedBmp)
        assertTrue(compactBmp!!.width <= 96)
        assertTrue(expandedBmp!!.width <= 192)
        assertTrue(expandedBmp.width > compactBmp.width)
        compactBmp.recycle()
        expandedBmp.recycle()
        artFile.delete()

        val partialViews = SonicBloomWidgetProvider.buildPartialRemoteViews(
            context = context,
            isPlaying = true,
            isFavorite = true,
            positionMs = 60_000L,
            durationMs = 120_000L,
            layoutTier = WidgetLayoutTier.STANDARD
        )
        val parent = FrameLayout(context)
        val inflated = partialViews.apply(context, parent)
        val progressBar = inflated.findViewById<ProgressBar>(R.id.widget_progress)
        assertEquals(View.VISIBLE, progressBar.visibility)
        assertEquals(500, progressBar.progress)

        val manager = AppWidgetManager.getInstance(context)
        val widgetId = 77
        val opts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 72)
        }
        manager.updateAppWidgetOptions(widgetId, opts)

        SonicBloomWidgetProvider.applyWidgetUpdates(
            context = context,
            title = "Midnight Glow",
            artist = "Sonic Artist",
            artUri = null,
            isPlaying = false,
            isFavorite = false,
            positionMs = 0L,
            durationMs = 120_000L,
            manager = manager,
            widgetIdsOverride = intArrayOf(widgetId)
        )
        val expectedSig = WidgetRenderSignature(
            tier = WidgetLayoutTier.STANDARD,
            title = "Midnight Glow",
            artist = "Sonic Artist",
            artUri = null
        )
        assertEquals(expectedSig, SonicBloomWidgetProvider.cachedRenderSignatureForTest(widgetId))

        // Second call with identical metadata/tier reuses signature via partial update path
        SonicBloomWidgetProvider.applyWidgetUpdates(
            context = context,
            title = "Midnight Glow",
            artist = "Sonic Artist",
            artUri = null,
            isPlaying = true,
            isFavorite = true,
            positionMs = 60_000L,
            durationMs = 120_000L,
            manager = manager,
            widgetIdsOverride = intArrayOf(widgetId)
        )
        assertEquals(expectedSig, SonicBloomWidgetProvider.cachedRenderSignatureForTest(widgetId))
    }

    @Test
    fun playbackService_callerValidation_permitsSelfAndSystemControllersAndRejectsUntrusted() {
        val selfPkg = "com.sonicbloom.player"
        assertTrue(
            SonicBloomPlaybackService.isTrustedControllerCaller(
                isPlatformTrusted = false,
                controllerPackage = selfPkg,
                selfPackage = selfPkg
            )
        )
        assertTrue(
            SonicBloomPlaybackService.isTrustedControllerCaller(
                isPlatformTrusted = false,
                controllerPackage = "com.android.systemui",
                selfPackage = selfPkg
            )
        )
        assertTrue(
            SonicBloomPlaybackService.isTrustedControllerCaller(
                isPlatformTrusted = true,
                controllerPackage = "com.google.android.wearable.app",
                selfPackage = selfPkg
            )
        )
        assertFalse(
            SonicBloomPlaybackService.isTrustedControllerCaller(
                isPlatformTrusted = false,
                controllerPackage = "com.untrusted.thirdparty",
                selfPackage = selfPkg
            )
        )
        assertFalse(
            SonicBloomPlaybackService.isTrustedControllerCaller(
                isPlatformTrusted = false,
                controllerPackage = null,
                selfPackage = selfPkg
            )
        )
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    @Test
    fun application_imageLoaderConfiguresBoundedDiskCacheDirectory() {
        val app = context.applicationContext as? SonicBloomApplication
        if (app != null) {
            val loader = app.newImageLoader()
            assertNotNull(loader.memoryCache)
            val diskCache = loader.diskCache
            assertNotNull(diskCache)
            assertEquals(SonicBloomApplication.COIL_DISK_CACHE_DIR, diskCache!!.directory.toFile().name)
            assertEquals(48L * 1024L * 1024L, diskCache.maxSize)
        }
    }
}

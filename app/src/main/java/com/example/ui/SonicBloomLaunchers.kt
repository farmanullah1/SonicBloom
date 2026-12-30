package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.example.data.model.AudioTrack
import com.example.data.model.ErrorLogEntry
import com.example.data.model.ErrorLogExportFormat
import com.example.ui.util.PendingMediaStoreWriteAction
import com.example.ui.viewmodel.SonicBloomViewModel

@Stable
internal class SonicBloomLaunchers(
    val audioPermission: String,
    val hasAudioPermission: () -> Boolean,
    val launchPermission: () -> Unit,
    val openAppSettings: () -> Unit,
    val launchImport: () -> Unit,
    val launchImportFolder: () -> Unit = {},
    val launchLyricsImport: () -> Unit,
    val launchM3uImport: () -> Unit,
    val launchM3uExport: (String, List<AudioTrack>) -> Unit,
    val launchPhotoPickerForTrack: (AudioTrack) -> Unit,
    val launchJsonBackupExport: () -> Unit,
    val launchJsonBackupImport: () -> Unit,
    val launchLrcExport: (String, String) -> Unit,
    val launchErrorLogExport: (List<ErrorLogEntry>, ErrorLogExportFormat) -> Unit,
    val launchMediaStoreDelete: (IntentSender, Int) -> Unit,
    val launchAutoEqImport: () -> Unit = {},
    val launchMediaStoreWrite: (IntentSender, PendingMediaStoreWriteAction) -> Unit = { _, _ -> },
    val launchSidecarLrcFolderPicker: (AudioTrack, String) -> Unit = { _, _ -> },
    val launchThemePresetExport: () -> Unit = {},
    val launchThemePresetImport: () -> Unit = {},
    val launchCueImport: () -> Unit = {},
    val launchEqPresetJsonImport: () -> Unit = {}
)

@Composable
internal fun rememberSonicBloomLaunchers(
    context: Context,
    viewModel: SonicBloomViewModel,
    hasCurrentTrack: () -> Boolean
): SonicBloomLaunchers {
    var pendingExportPayload by remember { mutableStateOf<Pair<String, List<AudioTrack>>?>(null) }
    var pendingLyricsExportPayload by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingSidecarLrcPayload by remember { mutableStateOf<Pair<AudioTrack, String>?>(null) }
    var pendingErrorLogExportPayload by remember {
        mutableStateOf<Pair<List<ErrorLogEntry>, ErrorLogExportFormat>?>(null)
    }
    var pendingCustomArtTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var pendingMediaStoreDeleteCount by remember { mutableIntStateOf(0) }
    var pendingMediaStoreWriteAction by remember { mutableStateOf<PendingMediaStoreWriteAction?>(null) }

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            viewModel.onPermissionUpdated(granted, userInitiated = true)
            if (granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasNotif = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasNotif) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    )

    val safImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.importAudioFiles(uris, playImmediately = !hasCurrentTrack())
            }
        }
    )

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { treeUri ->
            if (treeUri != null) {
                viewModel.importAudioFolder(treeUri, playImmediately = !hasCurrentTrack())
            }
        }
    )

    val lyricsImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importLyricsForCurrentTrack(uri)
            }
        }
    )

    val m3uImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importPlaylistM3u(uri, fallbackName = "Imported Mix")
            }
        }
    )

    val m3uExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
        onResult = { uri ->
            val payload = pendingExportPayload
            pendingExportPayload = null
            if (uri != null && payload != null) {
                viewModel.exportTracksM3u(payload.first, payload.second, uri)
            }
        }
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            val targets = pendingCustomArtTracks
            pendingCustomArtTracks = emptyList()
            if (uri != null && targets.isNotEmpty()) {
                viewModel.applyCustomArtworkForTracks(targets, uri)
            }
        }
    )

    val jsonBackupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            if (uri != null) {
                viewModel.exportLibraryBackupJson(uri)
            }
        }
    )

    val jsonBackupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.inspectLibraryBackupJson(uri)
            }
        }
    )

    val lrcExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
        onResult = { uri ->
            val payload = pendingLyricsExportPayload
            pendingLyricsExportPayload = null
            if (uri != null && payload != null) {
                viewModel.exportLyricsToUri(payload.second, uri)
            }
        }
    )

    val errorLogJsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            val payload = pendingErrorLogExportPayload
            pendingErrorLogExportPayload = null
            if (uri != null && payload != null) {
                viewModel.exportErrorLogsToUri(payload.first, payload.second, uri)
            }
        }
    )

    val errorLogTextExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
        onResult = { uri ->
            val payload = pendingErrorLogExportPayload
            pendingErrorLogExportPayload = null
            if (uri != null && payload != null) {
                viewModel.exportErrorLogsToUri(payload.first, payload.second, uri)
            }
        }
    )

    val mediaStoreDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
        onResult = { result ->
            val count = pendingMediaStoreDeleteCount
            pendingMediaStoreDeleteCount = 0
            if (result.resultCode == Activity.RESULT_OK && count > 0) {
                viewModel.onMediaStoreDuplicatesDeleted(count)
            }
        }
    )

    val autoEqImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importAutoEqProfile(uri)
            }
        }
    )

    val mediaStoreWriteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
        onResult = { result ->
            val pendingAction = pendingMediaStoreWriteAction
            pendingMediaStoreWriteAction = null
            if (result.resultCode == Activity.RESULT_OK && pendingAction != null) {
                viewModel.executePendingMediaStoreWrite(pendingAction)
            }
        }
    )

    val sidecarLrcTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { treeUri ->
            val payload = pendingSidecarLrcPayload
            pendingSidecarLrcPayload = null
            if (treeUri != null && payload != null) {
                viewModel.saveSidecarLrcIntoFolder(treeUri, payload.first, payload.second)
            }
        }
    )

    val themePresetExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            if (uri != null) {
                viewModel.exportThemePresetJson(uri, "SonicBloom Studio Theme")
            }
        }
    )

    val themePresetImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importThemePresetJson(uri)
            }
        }
    )

    val cueImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importCueChaptersForCurrentTrack(uri)
            }
        }
    )

    val eqPresetJsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importEqPresetJson(uri)
            }
        }
    )

    return remember(context, viewModel, audioPermission) {
        SonicBloomLaunchers(
            audioPermission = audioPermission,
            hasAudioPermission = {
                ContextCompat.checkSelfPermission(
                    context,
                    audioPermission
                ) == PackageManager.PERMISSION_GRANTED
            },
            launchPermission = {
                audioPermissionLauncher.launch(audioPermission)
            },
            openAppSettings = {
                runCatching {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            },
            launchImport = {
                runCatching { safImportLauncher.launch(arrayOf("audio/*")) }
                    .onFailure { viewModel.rescanLibrary(showFeedback = false) }
            },
            launchImportFolder = {
                runCatching { safFolderLauncher.launch(null) }
                    .onFailure { viewModel.rescanLibrary(showFeedback = false) }
            },
            launchLyricsImport = {
                runCatching { lyricsImportLauncher.launch(arrayOf("*/*")) }
                    .onFailure {
                        viewModel.reportUiMessage("No file picker available to import lyrics.", isError = true)
                    }
            },
            launchM3uImport = {
                runCatching {
                    m3uImportLauncher.launch(
                        arrayOf(
                            "audio/x-mpegurl",
                            "audio/mpegurl",
                            "application/vnd.apple.mpegurl",
                            "*/*"
                        )
                    )
                }.onFailure {
                    viewModel.reportUiMessage("No file picker available to import playlists.", isError = true)
                }
            },
            launchM3uExport = { name, tracks ->
                if (tracks.isNotEmpty()) {
                    pendingExportPayload = name to tracks
                    val sanitized = name.replace(Regex("[^A-Za-z0-9_\\- ]"), "")
                        .trim()
                        .ifEmpty { "playlist" }
                    runCatching { m3uExportLauncher.launch("$sanitized.m3u") }
                        .onFailure {
                            pendingExportPayload = null
                            viewModel.reportUiMessage("Could not open save dialog for playlist.", isError = true)
                        }
                }
            },
            launchPhotoPickerForTrack = { track ->
                pendingCustomArtTracks = listOf(track)
                runCatching {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }.onFailure {
                    pendingCustomArtTracks = emptyList()
                    viewModel.reportUiMessage("Photo picker is unavailable on this device.", isError = true)
                }
            },
            launchJsonBackupExport = {
                runCatching { jsonBackupExportLauncher.launch("sonicbloom_backup.json") }
                    .onFailure {
                        viewModel.reportUiMessage("Could not open backup export dialog.", isError = true)
                    }
            },
            launchJsonBackupImport = {
                runCatching { jsonBackupImportLauncher.launch(arrayOf("application/json", "*/*")) }
                    .onFailure {
                        viewModel.reportUiMessage("Could not open backup file picker.", isError = true)
                    }
            },
            launchLrcExport = { title, rawLrc ->
                pendingLyricsExportPayload = title to rawLrc
                val sanitized = title.replace(Regex("[^A-Za-z0-9_\\- ]"), "")
                    .trim()
                    .ifEmpty { "lyrics" }
                runCatching { lrcExportLauncher.launch("$sanitized.lrc") }
                    .onFailure {
                        pendingLyricsExportPayload = null
                        viewModel.reportUiMessage("Could not open save dialog for lyrics.", isError = true)
                    }
            },
            launchErrorLogExport = { entries, format ->
                pendingErrorLogExportPayload = entries to format
                val fileName = "sonicbloom_diagnostics.${format.extension}"
                runCatching {
                    when (format) {
                        ErrorLogExportFormat.JSON -> errorLogJsonExportLauncher.launch(fileName)
                        ErrorLogExportFormat.TEXT -> errorLogTextExportLauncher.launch(fileName)
                    }
                }.onFailure {
                    pendingErrorLogExportPayload = null
                    viewModel.reportUiMessage("Could not open save dialog for diagnostics.", isError = true)
                }
            },
            launchMediaStoreDelete = { intentSender, count ->
                pendingMediaStoreDeleteCount = count
                runCatching {
                    mediaStoreDeleteLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                }.onFailure {
                    pendingMediaStoreDeleteCount = 0
                    viewModel.reportUiMessage("Could not launch system confirmation dialog.", isError = true)
                }
            },
            launchAutoEqImport = {
                runCatching { autoEqImportLauncher.launch(arrayOf("text/plain", "*/*")) }
                    .onFailure {
                        viewModel.reportUiMessage("No file picker available to import AutoEq profiles.", isError = true)
                    }
            },
            launchMediaStoreWrite = { intentSender, action ->
                pendingMediaStoreWriteAction = action
                runCatching {
                    mediaStoreWriteLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                }.onFailure {
                    pendingMediaStoreWriteAction = null
                    viewModel.reportUiMessage("Could not launch file write approval dialog.", isError = true)
                }
            },
            launchSidecarLrcFolderPicker = { track, rawLrc ->
                pendingSidecarLrcPayload = track to rawLrc
                runCatching {
                    sidecarLrcTreeLauncher.launch(null)
                }.onFailure {
                    pendingSidecarLrcPayload = null
                    viewModel.reportUiMessage("No folder picker available to save sidecar .lrc.", isError = true)
                }
            },
            launchThemePresetExport = {
                runCatching { themePresetExportLauncher.launch("sonicbloom_theme_preset.json") }
                    .onFailure {
                        viewModel.reportUiMessage("Could not open theme preset export dialog.", isError = true)
                    }
            },
            launchThemePresetImport = {
                runCatching { themePresetImportLauncher.launch(arrayOf("application/json", "*/*")) }
                    .onFailure {
                        viewModel.reportUiMessage("Could not open theme preset file picker.", isError = true)
                    }
            },
            launchCueImport = {
                runCatching { cueImportLauncher.launch(arrayOf("text/plain", "*/*")) }
                    .onFailure {
                        viewModel.reportUiMessage("No file picker available to import .cue chapters.", isError = true)
                    }
            },
            launchEqPresetJsonImport = {
                runCatching { eqPresetJsonImportLauncher.launch(arrayOf("application/json", "*/*")) }
                    .onFailure {
                        viewModel.reportUiMessage("No file picker available to import EQ JSON presets.", isError = true)
                    }
            }
        )
    }
}

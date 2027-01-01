package com.cinewave.player

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Rational
import android.view.OrientationEventListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.cinewave.player.audio.AudioOutputMonitor
import com.cinewave.player.audio.SpatialAudioController
import com.cinewave.player.data.model.AudioSettings
import com.cinewave.player.data.model.DecoderSettings
import com.cinewave.player.data.model.OnlineSubtitleItem
import com.cinewave.player.data.model.OrientationMode
import com.cinewave.player.data.model.SubtitleSettings
import com.cinewave.player.data.model.VideoItem
import com.cinewave.player.data.repository.SubtitleApiResult
import com.cinewave.player.player.CineWavePlayerManager
import com.cinewave.player.ui.screens.LibraryScreen
import com.cinewave.player.ui.screens.PlayerScreen
import com.cinewave.player.ui.screens.SettingsScreen
import com.cinewave.player.ui.theme.CineWaveTheme
import com.cinewave.player.util.DetectedOrientation
import com.cinewave.player.util.OrientationHelper
import kotlinx.coroutines.launch

private enum class AppRoute { LIBRARY, PLAYER, SETTINGS }

class MainActivity : ComponentActivity() {

    private var externalVideoUri by mutableStateOf<Uri?>(null)
    private var isInPip by mutableStateOf(false)
    private var currentRoute by mutableStateOf(AppRoute.LIBRARY)
    private var sensorSuggestedOrientation by mutableStateOf<DetectedOrientation?>(null)

    private var orientationListener: OrientationEventListener? = null
    private var lastCandidateOrientation: DetectedOrientation? = null
    private var candidateSinceMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        handleIncomingIntent(intent)
        setupSensorOrientationListener()

        setContent {
            CineWaveTheme {
                CineWaveRoot(
                    externalVideoUri = externalVideoUri,
                    onConsumeExternalUri = { externalVideoUri = null },
                    isInPipMode = isInPip,
                    sensorSuggestedOrientation = sensorSuggestedOrientation,
                    onRouteChanged = { route ->
                        currentRoute = route
                        updateImmersiveBars(route == AppRoute.PLAYER)
                        if (route == AppRoute.PLAYER) {
                            orientationListener?.enable()
                        } else {
                            orientationListener?.disable()
                            sensorSuggestedOrientation = null
                        }
                    },
                    onApplyOrientation = { mode, videoW, videoH ->
                        requestedOrientation = OrientationHelper.resolveActivityOrientation(mode, videoW, videoH)
                    },
                    onRotateRequested = {
                        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                        val nextMode = OrientationHelper.toggledOrientationMode(isLandscape)
                        requestedOrientation = OrientationHelper.resolveActivityOrientation(nextMode, 0, 0)
                        nextMode
                    },
                    onEnterPipRequested = { enterPipSafe() }
                )
            }
        }
    }

    private fun setupSensorOrientationListener() {
        val listener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (currentRoute != AppRoute.PLAYER) return
                val detected = OrientationHelper.classifySensorAngle(orientation) ?: return
                val now = SystemClock.elapsedRealtime()
                if (detected != lastCandidateOrientation) {
                    lastCandidateOrientation = detected
                    candidateSinceMs = now
                } else if (now - candidateSinceMs >= 550L && sensorSuggestedOrientation != detected) {
                    sensorSuggestedOrientation = detected
                }
            }
        }
        if (listener.canDetectOrientation()) {
            orientationListener = listener
        }
    }

    override fun onResume() {
        super.onResume()
        if (currentRoute == AppRoute.PLAYER) {
            orientationListener?.enable()
        }
    }

    override fun onPause() {
        orientationListener?.disable()
        super.onPause()
    }

    override fun onDestroy() {
        orientationListener?.disable()
        orientationListener = null
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            externalVideoUri = intent.data
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (currentRoute == AppRoute.PLAYER) {
            enterPipSafe()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPip = isInPictureInPictureMode
    }

    private fun enterPipSafe() {
        if (packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    private fun updateImmersiveBars(immersive: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (immersive) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

@Composable
private fun CineWaveRoot(
    externalVideoUri: Uri?,
    onConsumeExternalUri: () -> Unit,
    isInPipMode: Boolean,
    sensorSuggestedOrientation: DetectedOrientation?,
    onRouteChanged: (AppRoute) -> Unit,
    onApplyOrientation: (OrientationMode, Int, Int) -> Unit,
    onRotateRequested: () -> OrientationMode,
    onEnterPipRequested: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext as CineWaveApp
    val scope = rememberCoroutineScope()

    val audioSettings by app.settingsRepository.audioSettings.collectAsState(initial = AudioSettings())
    val subtitleSettings by app.settingsRepository.subtitleSettings.collectAsState(initial = SubtitleSettings())
    val decoderSettings by app.settingsRepository.decoderSettings.collectAsState(initial = DecoderSettings())
    val resumePositions by app.settingsRepository.resumePositions.collectAsState(initial = emptyMap())
    val safFolders by app.settingsRepository.safFolders.collectAsState(initial = emptySet())
    val recentUris by app.settingsRepository.recentUris.collectAsState(initial = emptyList())

    val audioMonitor = remember { AudioOutputMonitor(context) }
    DisposableEffect(Unit) {
        audioMonitor.start()
        onDispose { audioMonitor.stop() }
    }
    val capabilities by audioMonitor.report.collectAsState()
    val supportedCodecs = remember { SpatialAudioController.scanSupportedCodecs() }

    var route by remember { mutableStateOf(AppRoute.LIBRARY) }
    var activeOrientationMode by remember(decoderSettings.defaultOrientationMode) {
        mutableStateOf(decoderSettings.defaultOrientationMode)
    }
    var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var isLoadingVideos by remember { mutableStateOf(false) }
    var activeVideo by remember { mutableStateOf<VideoItem?>(null) }

    // Online subtitle state
    var onlineSubtitles by remember { mutableStateOf<List<OnlineSubtitleItem>>(emptyList()) }
    var isSearchingSubtitles by remember { mutableStateOf(false) }
    var downloadingSubId by remember { mutableStateOf<Long?>(null) }
    var subtitleSearchStatus by remember { mutableStateOf<String?>(null) }
    var loginStatus by remember { mutableStateOf<String?>(null) }

    // Storage permission helper
    val requiredPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, requiredPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val refreshLibrary: () -> Unit = {
        scope.launch {
            isLoadingVideos = true
            videos = app.videoRepository.loadAllVideos(resumePositions, safFolders)
            isLoadingVideos = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        refreshLibrary()
    }

    // Player manager lifecycle
    val playerManager = remember { CineWavePlayerManager(context) }
    DisposableEffect(Unit) {
        onDispose { playerManager.release() }
    }

    // Sync route changes to MainActivity immersive bars / PiP
    LaunchedEffect(route) {
        onRouteChanged(route)
    }

    // Re-route live whenever a USB DAC connects/disconnects or routing/bit-perfect settings change
    LaunchedEffect(
        capabilities.usbDacConnected,
        capabilities.usbDacName,
        audioSettings.audioOutputRouting,
        audioSettings.dacBitPerfectMode,
        audioSettings.dacAutoBypassOnConnect,
        audioSettings.dacFloatOutputEnabled
    ) {
        playerManager.applyAudioSettings(audioSettings)
        playerManager.applyAudioOutputRouting(
            settings = audioSettings,
            audioMonitor = audioMonitor,
            announceChange = route == AppRoute.PLAYER
        )
    }

    // Initial library scan & refresh whenever SAF folders change
    LaunchedEffect(hasPermission, safFolders) {
        if (hasPermission || safFolders.isNotEmpty()) {
            refreshLibrary()
        }
    }

    val openVideoItem: (VideoItem) -> Unit = { item ->
        activeVideo = item
        onlineSubtitles = emptyList()
        subtitleSearchStatus = null
        activeOrientationMode = decoderSettings.defaultOrientationMode
        route = AppRoute.PLAYER
        scope.launch {
            val uri = Uri.parse(item.uriString)
            val sidecars = app.videoRepository.findLocalSidecarSubtitles(uri, item.fileName, safFolders)
            val resumePos = if (decoderSettings.autoResumePlayback && !item.isWatched) {
                resumePositions[item.uriString] ?: item.lastPositionMs
            } else 0L
            playerManager.applyAudioSettings(audioSettings)
            playerManager.applyAudioOutputRouting(audioSettings, audioMonitor, announceChange = true)
            playerManager.applySubtitleTiming(subtitleSettings)
            playerManager.openMedia(
                uri = uri,
                title = item.title,
                startPositionMs = resumePos,
                initialSidecars = sidecars,
                videoDecoderPref = decoderSettings.videoDecoderMode,
                audioDecoderPref = decoderSettings.audioDecoderMode
            )
        }
    }

    val openArbitraryUri: (Uri) -> Unit = { uri ->
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val name = app.videoRepository.resolveDisplayName(uri)
        val size = app.videoRepository.resolveFileSize(uri)
        val item = VideoItem(
            id = "ext_${uri.toString().hashCode()}",
            uriString = uri.toString(),
            title = name.substringBeforeLast('.'),
            fileName = name,
            folderName = "Opened File",
            folderPath = "External",
            durationMs = 0L,
            sizeBytes = size,
            width = 0,
            height = 0,
            mimeType = context.contentResolver.getType(uri) ?: "video/*",
            dateModifiedSec = System.currentTimeMillis() / 1000L,
            lastPositionMs = resumePositions[uri.toString()] ?: 0L,
            isFromSaf = true
        )
        openVideoItem(item)
    }

    // Handle external ACTION_VIEW video intents
    LaunchedEffect(externalVideoUri) {
        externalVideoUri?.let { uri ->
            openArbitraryUri(uri)
            onConsumeExternalUri()
        }
    }

    // SAF Single File Picker
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { openArbitraryUri(it) }
    }

    // SAF Folder Picker
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        treeUri?.let { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            scope.launch {
                app.settingsRepository.addSafFolder(uri.toString())
            }
        }
    }

    // SAF Subtitle File Picker
    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { subUri ->
        subUri?.let { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val label = app.videoRepository.resolveDisplayName(uri)
            playerManager.attachSidecarSubtitle(uri, label)
        }
    }

    when (route) {
        AppRoute.LIBRARY -> {
            val folders = remember(videos) { app.videoRepository.groupByFolder(videos) }
            LibraryScreen(
                videos = videos,
                folders = folders,
                recentUris = recentUris,
                audioSettings = audioSettings,
                hasStoragePermission = hasPermission,
                isLoading = isLoadingVideos,
                loadThumbnail = { item -> app.videoRepository.loadThumbnail(item) },
                onRequestPermission = { permissionLauncher.launch(requiredPermission) },
                onRefresh = refreshLibrary,
                onOpenVideo = openVideoItem,
                onPickSingleFile = {
                    filePickerLauncher.launch(
                        arrayOf("video/*", "application/x-matroska", "application/mkv", "application/ogg", "application/vnd.rn-realmedia", "*/*")
                    )
                },
                onAddFolder = { folderPickerLauncher.launch(null) },
                onOpenSettings = { route = AppRoute.SETTINGS }
            )
        }

        AppRoute.SETTINGS -> {
            SettingsScreen(
                audioSettings = audioSettings,
                decoderSettings = decoderSettings,
                capabilities = capabilities,
                codecs = supportedCodecs,
                onAudioSettingsChanged = { s ->
                    scope.launch { app.settingsRepository.saveAudioSettings(s) }
                },
                onDecoderSettingsChanged = { s ->
                    scope.launch { app.settingsRepository.saveDecoderSettings(s) }
                },
                onOpenSubtitlesLogin = { apiKey, user, pass ->
                    scope.launch {
                        loginStatus = "Signing in..."
                        when (val res = app.openSubtitlesRepository.login(apiKey, user, pass)) {
                            is SubtitleApiResult.Success -> {
                                app.settingsRepository.saveDecoderSettings(
                                    decoderSettings.copy(
                                        openSubtitlesApiKey = apiKey,
                                        openSubtitlesUsername = user,
                                        openSubtitlesJwtToken = res.value
                                    )
                                )
                                loginStatus = "Signed in successfully!"
                            }
                            is SubtitleApiResult.MissingApiKey -> loginStatus = res.message
                            is SubtitleApiResult.RateLimited -> loginStatus = res.message
                            is SubtitleApiResult.Error -> loginStatus = res.message
                        }
                    }
                },
                loginStatus = loginStatus,
                onBack = { route = AppRoute.LIBRARY }
            )
        }

        AppRoute.PLAYER -> {
            val video = activeVideo ?: run {
                route = AppRoute.LIBRARY
                return
            }
            val currentIndex = videos.indexOfFirst { it.uriString == video.uriString }
            val hasPrev = currentIndex > 0
            val hasNext = currentIndex >= 0 && currentIndex < videos.lastIndex

            PlayerScreen(
                video = video,
                playerManager = playerManager,
                audioSettings = audioSettings,
                subtitleSettings = subtitleSettings,
                decoderSettings = decoderSettings,
                capabilities = capabilities,
                onlineSubtitles = onlineSubtitles,
                isSearchingSubtitles = isSearchingSubtitles,
                downloadingSubtitleId = downloadingSubId,
                subtitleSearchStatus = subtitleSearchStatus,
                isInPipMode = isInPipMode,
                hasPrevious = hasPrev,
                hasNext = hasNext,
                orientationMode = activeOrientationMode,
                sensorSuggestedOrientation = sensorSuggestedOrientation,
                onOrientationModeChanged = { newMode ->
                    activeOrientationMode = newMode
                    scope.launch {
                        app.settingsRepository.saveDecoderSettings(
                            decoderSettings.copy(
                                defaultOrientationMode = newMode,
                                autoRotateLandscape = newMode != OrientationMode.PORTRAIT
                            )
                        )
                    }
                },
                onApplyOrientation = onApplyOrientation,
                onAudioSettingsChanged = { s ->
                    playerManager.applyAudioSettings(s)
                    playerManager.applyAudioOutputRouting(s, audioMonitor, announceChange = true)
                    scope.launch { app.settingsRepository.saveAudioSettings(s) }
                },
                onSubtitleSettingsChanged = { s ->
                    playerManager.applySubtitleTiming(s)
                    scope.launch { app.settingsRepository.saveSubtitleSettings(s) }
                },
                onSaveOpenSubtitlesKey = { key ->
                    scope.launch {
                        app.settingsRepository.saveDecoderSettings(decoderSettings.copy(openSubtitlesApiKey = key))
                    }
                },
                onSearchSubtitlesOnline = { videoUri, query, lang, useHash ->
                    scope.launch {
                        isSearchingSubtitles = true
                        subtitleSearchStatus = null
                        val hash = if (useHash) app.openSubtitlesRepository.computeMovieHash(videoUri) else null
                        when (val res = app.openSubtitlesRepository.searchSubtitles(
                            apiKey = decoderSettings.openSubtitlesApiKey,
                            jwtToken = decoderSettings.openSubtitlesJwtToken.ifBlank { null },
                            query = query,
                            languageCode = lang,
                            movieHash = hash
                        )) {
                            is SubtitleApiResult.Success -> {
                                onlineSubtitles = res.value
                                subtitleSearchStatus = if (res.value.isEmpty()) {
                                    "No subtitles found. Try simplifying the title or changing language."
                                } else {
                                    "Found ${res.value.size} subtitle${if (res.value.size == 1) "" else "s"}${if (hash != null) " (hash checked)" else ""}"
                                }
                            }
                            is SubtitleApiResult.MissingApiKey -> subtitleSearchStatus = res.message
                            is SubtitleApiResult.RateLimited -> subtitleSearchStatus = res.message
                            is SubtitleApiResult.Error -> subtitleSearchStatus = res.message
                        }
                        isSearchingSubtitles = false
                    }
                },
                onDownloadOnlineSubtitle = { item ->
                    scope.launch {
                        downloadingSubId = item.fileId
                        when (val res = app.openSubtitlesRepository.downloadSubtitle(
                            apiKey = decoderSettings.openSubtitlesApiKey,
                            jwtToken = decoderSettings.openSubtitlesJwtToken.ifBlank { null },
                            item = item
                        )) {
                            is SubtitleApiResult.Success -> {
                                playerManager.attachSidecarSubtitle(res.value, item.releaseName)
                                subtitleSearchStatus = "Downloaded & activated: ${item.fileName}"
                            }
                            is SubtitleApiResult.MissingApiKey -> subtitleSearchStatus = res.message
                            is SubtitleApiResult.RateLimited -> subtitleSearchStatus = res.message
                            is SubtitleApiResult.Error -> subtitleSearchStatus = res.message
                        }
                        downloadingSubId = null
                    }
                },
                onPickLocalSubtitle = {
                    subtitlePickerLauncher.launch(arrayOf("*/*"))
                },
                onPlayPrevious = {
                    if (hasPrev) openVideoItem(videos[currentIndex - 1])
                },
                onPlayNext = {
                    if (hasNext) openVideoItem(videos[currentIndex + 1])
                },
                onRotateScreen = {
                    val nextMode = onRotateRequested()
                    activeOrientationMode = nextMode
                },
                onEnterPip = onEnterPipRequested,
                onSaveProgress = { uriStr, pos, dur ->
                    scope.launch {
                        app.settingsRepository.saveResumePosition(uriStr, pos, dur)
                        videos = videos.map {
                            if (it.uriString == uriStr) it.copy(lastPositionMs = pos, durationMs = if (dur > 0) dur else it.durationMs) else it
                        }
                    }
                },
                onBack = {
                    playerManager.player.pause()
                    route = AppRoute.LIBRARY
                    refreshLibrary()
                }
            )
        }
    }
}

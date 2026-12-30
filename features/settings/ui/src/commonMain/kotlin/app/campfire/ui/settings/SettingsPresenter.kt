// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.campfire.account.api.AccountManager
import app.campfire.account.api.ServerRepository
import app.campfire.account.api.TokenBackup
import app.campfire.analytics.Analytics
import app.campfire.audioplayer.AudioPlayerHolder
import app.campfire.audioplayer.history.PlaybackHistoryRepository
import app.campfire.audioplayer.model.PlaybackTimer
import app.campfire.common.screens.AttributionScreen
import app.campfire.common.screens.ConnectedProvidersScreen
import app.campfire.common.screens.DownloadsScreen
import app.campfire.common.screens.SettingsScreen
import app.campfire.common.screens.UrlScreen
import app.campfire.core.Platform
import app.campfire.core.app.ApplicationInfo
import app.campfire.core.app.ApplicationUrls
import app.campfire.core.app.Flavor
import app.campfire.core.coroutines.LoadState
import app.campfire.core.currentPlatform
import app.campfire.core.di.UserScope
import app.campfire.core.model.Server
import app.campfire.core.permission.LocalNetworkPermissionController
import app.campfire.core.session.UserSession
import app.campfire.core.session.requiredUser
import app.campfire.core.session.user
import app.campfire.diagnostics.api.DiagnosticLogs
import app.campfire.diagnostics.api.DiagnosticReports
import app.campfire.diagnostics.api.IssueReporter
import app.campfire.diagnostics.api.ReportExport
import app.campfire.diagnostics.api.ReportExporter
import app.campfire.diagnostics.api.ReportSharer
import app.campfire.network.reachability.NetworkMonitor
import app.campfire.network.reachability.ServerReachability
import app.campfire.network.reachability.WorkOffline
import app.campfire.offline.Downloads
import app.campfire.sessions.api.HlsPlaybackSupport
import app.campfire.settings.api.AndroidAutoSettings
import app.campfire.settings.api.AppStateSettings
import app.campfire.settings.api.ConnectionSettings
import app.campfire.settings.api.DevSettings
import app.campfire.settings.api.DownloadSettings
import app.campfire.settings.api.LibraryViewSettings
import app.campfire.settings.api.MobileDataSettings
import app.campfire.settings.api.PlaybackSettings
import app.campfire.settings.api.PrivacySettings
import app.campfire.settings.api.SleepSettings
import app.campfire.settings.api.ThemeSettings
import app.campfire.settings.api.tiers
import app.campfire.shake.ShakeDetector
import app.campfire.ui.settings.SettingsUiEvent.AboutSettingEvent.AttributionsClick
import app.campfire.ui.settings.SettingsUiEvent.AboutSettingEvent.ChangelogClick
import app.campfire.ui.settings.SettingsUiEvent.AboutSettingEvent.DeveloperClick
import app.campfire.ui.settings.SettingsUiEvent.AboutSettingEvent.GithubClick
import app.campfire.ui.settings.SettingsUiEvent.AboutSettingEvent.PrivacyPolicyClick
import app.campfire.ui.settings.SettingsUiEvent.AboutSettingEvent.TermsOfServiceClick
import app.campfire.ui.settings.SettingsUiEvent.AccountSettingEvent.ChangeName
import app.campfire.ui.settings.SettingsUiEvent.AccountSettingEvent.Logout
import app.campfire.ui.settings.SettingsUiEvent.AppearanceSettingEvent.DynamicItemDetailTheming
import app.campfire.ui.settings.SettingsUiEvent.AppearanceSettingEvent.DynamicPlaybackTheming
import app.campfire.ui.settings.SettingsUiEvent.AppearanceSettingEvent.ItemCardMarqueeEnabled
import app.campfire.ui.settings.SettingsUiEvent.AppearanceSettingEvent.Theme
import app.campfire.ui.settings.SettingsUiEvent.DownloadsSettingEvent.ShowDownloadConfirmation
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.AudioOffload
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.AutoRewindOnResumeEnabled
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.AutoRewindStopAtChapterBoundary
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.AutoSyncEnabled
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.BackwardTime
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.BookTimeInPlaybackUi
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.ForwardTime
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.MinPauseThreshold
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.Mp3IndexSeeking
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.PlaybackHistoryEnabled
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.PlaybackRateChanged
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.PlaybackWavyScrubber
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.RemoteNextPrevSkipsChapters
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.RequeueOnSwitch
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.ResumeRewindRange
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.ScrollingTitles
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.StreamingMethodChanged
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.SyncEnabled
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.SyncIntervalMetered
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.SyncIntervalUnmetered
import app.campfire.ui.settings.SettingsUiEvent.PlaybackSettingEvent.TrackResetThreshold
import app.campfire.ui.settings.SettingsUiEvent.SleepSettingEvent.AutoSleepRewindAmount
import app.campfire.ui.settings.SettingsUiEvent.SleepSettingEvent.AutoSleepRewindEnabled
import app.campfire.ui.settings.SettingsUiEvent.SleepSettingEvent.AutoSleepTimer
import app.campfire.ui.settings.SettingsUiEvent.SleepSettingEvent.AutoSleepTimerEnabled
import app.campfire.ui.settings.SettingsUiEvent.SleepSettingEvent.AutoSleepTimerEnd
import app.campfire.ui.settings.SettingsUiEvent.SleepSettingEvent.AutoSleepTimerStart
import app.campfire.ui.settings.SettingsUiEvent.SleepSettingEvent.FadeOutDuration
import app.campfire.ui.settings.SettingsUiEvent.SleepSettingEvent.ShakeSensitivity
import app.campfire.ui.settings.SettingsUiEvent.SleepSettingEvent.ShakeToReset
import app.campfire.ui.settings.analytics.SettingsAnalyticUiEventHandler
import app.campfire.ui.settings.auto.AndroidAuto
import app.campfire.ui.theming.api.AppThemeRepository
import app.campfire.ui.theming.api.screen.ThemePickerScreen
import app.campfire.updates.AppUpdates
import app.campfire.whatsnew.api.screen.ChangelogScreen
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.foundation.NonPausablePresenter
import com.slack.circuit.runtime.Navigator
import dev.zacsweers.metro.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@CircuitInject(SettingsScreen::class, UserScope::class)
@Inject
class SettingsPresenter(
  private val navigator: Navigator,
  private val userSession: UserSession,
  private val analytics: Analytics,
  private val analyticUiEventHandler: SettingsAnalyticUiEventHandler,
  private val applicationInfo: ApplicationInfo,
  private val applicationUrls: ApplicationUrls,
  private val privacySettings: PrivacySettings,
  private val appStateSettings: AppStateSettings,
  private val connectionSettings: ConnectionSettings,
  private val libraryViewSettings: LibraryViewSettings,
  private val themeSettings: ThemeSettings,
  private val themeRepository: AppThemeRepository,
  private val playbackSettings: PlaybackSettings,
  private val hlsPlaybackSupport: HlsPlaybackSupport,
  private val sleepSettings: SleepSettings,
  private val androidAutoSettings: AndroidAutoSettings,
  private val devSettings: DevSettings,
  private val serverRepository: ServerRepository,
  private val downloads: Downloads,
  private val accountManager: AccountManager,
  private val tokenBackup: TokenBackup,
  private val playbackHistoryRepository: PlaybackHistoryRepository,
  private val shakeDetector: ShakeDetector,
  private val androidAuto: AndroidAuto,
  private val appUpdates: AppUpdates,
  private val mobileDataSettings: MobileDataSettings,
  private val downloadSettings: DownloadSettings,
  private val serverReachability: ServerReachability,
  private val workOffline: WorkOffline,
  private val networkMonitor: NetworkMonitor,
  private val localNetworkPermission: LocalNetworkPermissionController,
  private val audioPlayerHolder: AudioPlayerHolder,
  private val diagnosticLogs: DiagnosticLogs,
  private val diagnosticReports: DiagnosticReports,
  private val reportExporter: ReportExporter,
  private val reportSharer: ReportSharer,
  private val issueReporter: IssueReporter,
) : NonPausablePresenter<SettingsUiState> {

  @OptIn(ExperimentalCoroutinesApi::class)
  @Composable
  override fun present(): SettingsUiState {
    val scope = rememberCoroutineScope()

    val server by remember {
      @Suppress("UNCHECKED_CAST")
      serverRepository.observeCurrentServer()
        .map { LoadState.Loaded(it) as LoadState<Server> }
        .catch { emit(LoadState.Error as LoadState<Server>) }
    }.collectAsState(LoadState.Loading)

    // Appearance Settings
    val appTheme by remember { themeRepository.observeCurrentAppTheme() }.collectAsState()
    val themeMode by remember { themeSettings.observeTheme() }.collectAsState()
    val dynamicItemDetailTheming by remember { themeSettings.observeDynamicallyThemeItemDetail() }.collectAsState()
    val dynamicPlaybackTheming by remember { themeSettings.observeDynamicallyThemePlayback() }.collectAsState()
    val itemCardMarqueeEnabled by remember {
      libraryViewSettings.observeLibraryItemMarqueeEnabled()
    }.collectAsState()

    // Playback Settings
    val playbackRates by remember { playbackSettings.observePlaybackRates() }.collectAsState()
    val forwardTime by remember { playbackSettings.observeForwardTimeMs() }.collectAsState()
    val backwardTime by remember { playbackSettings.observeBackwardTimeMs() }.collectAsState()
    val trackResetThreshold by remember { playbackSettings.observeTrackResetThreshold() }.collectAsState()
    val mp3IndexSeeking by remember { playbackSettings.observeMp3IndexSeeking() }.collectAsState()
    val audioOffloadEnabled by remember { playbackSettings.observeAudioOffloadEnabled() }.collectAsState()
    val remoteNextPrevSkipsChapters by remember {
      playbackSettings.observeRemoteNextPrevSkipsChapters()
    }.collectAsState()
    val requeueOnSwitch by remember { playbackSettings.observeRequeueOnSwitch() }.collectAsState()
    val syncEnabled by remember { playbackSettings.observeSyncEnabled() }.collectAsState()
    val autoSyncEnabled by remember { playbackSettings.observeAutoSyncEnabled() }.collectAsState()
    val streamingMethod by remember { playbackSettings.observeStreamingMethod() }.collectAsState()
    val syncIntervalUnmetered by remember { playbackSettings.observeSyncIntervalUnmetered() }.collectAsState()
    val syncIntervalMetered by remember { playbackSettings.observeSyncIntervalMetered() }.collectAsState()
    val playbackHistoryEnabled by remember { playbackSettings.observePlaybackHistoryEnabled() }.collectAsState()
    val autoRewindOnResumeEnabled by remember { playbackSettings.observeAutoRewindOnResumeEnabled() }.collectAsState()
    val resumeRewindConfig by remember { playbackSettings.observeResumeRewindConfig() }.collectAsState()
    val resumeRewindPreview = remember(resumeRewindConfig) { resumeRewindConfig.tiers() }
    val autoRewindStopAtChapterBoundary by remember {
      playbackSettings.observeAutoRewindStopAtChapterBoundary()
    }.collectAsState()
    val bookTimeInPlaybackUi by remember { playbackSettings.observeBookTimeInPlaybackUi() }.collectAsState()
    val playbackWavyScrubber by remember { playbackSettings.observePlaybackWavyScrubber() }.collectAsState()
    val scrollingTitles by remember { playbackSettings.observeScrollingTitles() }.collectAsState()

    // Downloads Settings
    val showDownloadConfirmation by remember { libraryViewSettings.observeShowConfirmDownload() }
      .collectAsState()
    val downloadEpisodesOnPlayOrQueue by remember {
      downloadSettings.observeDownloadEpisodesOnPlayOrQueue()
    }.collectAsState()
    val deleteFinishedEpisodes by remember { downloadSettings.observeDeleteFinishedEpisodes() }.collectAsState()

    val downloadCount by remember { downloads.observeAll().map { it.size } }.collectAsState(0)

    // Sleep Settings
    val shakeToResetEnabled by remember { sleepSettings.observeShakeToResetEnabled() }.collectAsState()
    val shakeSensitivity by remember { sleepSettings.observeShakeSensitivity() }.collectAsState()
    val autoSleepTimerEnabled by remember { sleepSettings.observeAutoSleepTimerEnabled() }.collectAsState()
    val autoSleepTimerStart by remember { sleepSettings.observeAutoSleepStart() }.collectAsState()
    val autoSleepTimerEnd by remember { sleepSettings.observeAutoSleepEnd() }.collectAsState()
    val autoSleepTimer by remember { sleepSettings.observeAutoSleepTimer() }.collectAsState()
    val autoSleepRewindEnabled by remember { sleepSettings.observeAutoRewindEnabled() }.collectAsState()
    val autoSleepRewindAmount by remember { sleepSettings.observeAutoRewindAmount() }.collectAsState()
    val fadeOutDuration by remember { sleepSettings.observeFadeOutDuration() }.collectAsState()

    // Account Settings
    val keepSignedInAfterReinstall by remember { privacySettings.observeKeepSignedInAfterReinstall() }
      .collectAsState()

    // About Settings
    val crashReportingEnabled by remember { privacySettings.observeCrashReportingEnabled() }
      .collectAsState()
    val analyticReportingEnabled by remember { privacySettings.observeAnalyticReportingEnabled() }
      .collectAsState()
    val offline by remember { workOffline.state }.collectAsState()
    val workOfflineOnMobileData by remember { connectionSettings.observeWorkOfflineOnMobileData() }
      .collectAsState()
    val socketSyncEnabled by remember { connectionSettings.observeSocketEnabled() }
      .collectAsState()

    // Connection Settings
    val serverUrl = remember { userSession.user?.serverUrl }
    val isLocalServer = remember(serverUrl) { serverUrl?.let(serverReachability::isLocalServer) ?: false }
    val homeServerOnMobileData by remember { mobileDataSettings.observeHomeServerOnMobileData() }.collectAsState()
    val downloadOnWifiOnly by remember { mobileDataSettings.observeDownloadOnWifiOnly() }.collectAsState()
    val userId = remember { userSession.user?.id }
    val customHeaders by remember(userId) {
      userId?.let(accountManager::observeExtraHeaders) ?: flowOf(emptyMap())
    }.collectAsState(emptyMap())
    val localNetworkMissing by remember { localNetworkPermission.observePermissionMissing() }
      .collectAsState(false)
    var localNetworkDenied by remember { mutableStateOf(false) }
    // App updates
    val appUpdate by remember { appUpdates.update }.collectAsState()
    val appUpdateCheck by remember { appUpdates.check }.collectAsState()
    var showAppUpdateSheet by remember { mutableStateOf(false) }

    // Help & feedback
    val logsEnabled by remember { diagnosticLogs.enabled }.collectAsState()
    // Bumped whenever something here changes what is on disk, to measure it again.
    var logsChanged by remember { mutableIntStateOf(0) }
    val logSizeBytes by produceState(0L, logsEnabled, logsChanged) {
      if (diagnosticLogs.isSupported) value = diagnosticLogs.sizeBytes()
    }
    var reportWorking by remember { mutableStateOf<HelpAction?>(null) }
    var reportNotice by remember { mutableStateOf<ReportNotice?>(null) }

    // Android Auto Settings
    val androidAutoCategories by remember {
      androidAutoSettings.observeCategoryConfigs()
    }.collectAsState()
    val isAndroidAutoAvailable = remember { androidAuto.isAvailable() }

    // Developer Settings
    val developerModeEnabled by remember { devSettings.observeDeveloperMode() }.collectAsState()
    val sessionAge by remember { devSettings.observeSessionAge() }.collectAsState()
    val hlsLargeItemThreshold by remember { devSettings.observeHlsLargeItemThreshold() }.collectAsState()
    val showWidgetPinningPrompt by remember { appStateSettings.observeHasShownWidgetPinning() }.collectAsState()
    val mediaButtonPackages by remember { devSettings.observeMediaButtonPackages() }.collectAsState()
    val fakeAppUpdateAvailable by remember { devSettings.observeFakeAppUpdateAvailable() }.collectAsState()
    val fakeAppUpdateFailDownload by remember { devSettings.observeFakeAppUpdateFailDownload() }.collectAsState()
    val adaptToUnreachableServer by remember { devSettings.observeAdaptToUnreachableServer() }.collectAsState()
    val offloadSlowSpeeds by remember { devSettings.observeOffloadSlowSpeeds() }.collectAsState()
    val reachability by remember { serverReachability.status }.collectAsState()
    val network by remember { networkMonitor.snapshot }.collectAsState()
    val audioOutput by remember {
      audioPlayerHolder.currentPlayer.flatMapLatest { player -> player?.audioOutputDiagnostics ?: flowOf(null) }
    }.collectAsState(null)
    val inRange by remember(serverUrl) {
      serverUrl?.let(serverReachability::observeInRange) ?: flowOf(true)
    }.collectAsState(true)

    return SettingsUiState(
      server = server,
      keepSignedInAfterReinstall = keepSignedInAfterReinstall.takeIf { tokenBackup.isAvailable },
      isShakingAvailable = remember { shakeDetector.isAvailable },
      isAndroidAutoPaneVisible = currentPlatform == Platform.ANDROID,
      applicationInfo = applicationInfo,
      appearanceSettings = AppearanceSettingsInfo(
        appTheme = appTheme,
        themeMode = themeMode,
        dynamicItemDetailTheming = dynamicItemDetailTheming,
        dynamicPlaybackTheming = dynamicPlaybackTheming,
        itemCardMarqueeEnabled = itemCardMarqueeEnabled,
      ),
      downloadsSettings = DownloadsSettingsInfo(
        showDownloadConfirmation = showDownloadConfirmation,
        isWifiOnlyAvailable = currentPlatform != Platform.DESKTOP,
        downloadOnWifiOnly = downloadOnWifiOnly,
        downloadEpisodesOnPlayOrQueue = downloadEpisodesOnPlayOrQueue,
        deleteFinishedEpisodes = deleteFinishedEpisodes,
        downloadCount = downloadCount,
      ),
      playbackSettings = PlaybackSettingsInfo(
        playbackRates = playbackRates,
        forwardTime = forwardTime.milliseconds,
        backwardTime = backwardTime.milliseconds,
        trackResetThreshold = trackResetThreshold,
        mp3IndexSeeking = mp3IndexSeeking,
        audioOffloadEnabled = audioOffloadEnabled,
        audioOffloadAvailable = currentPlatform == Platform.ANDROID,
        remoteNextPrevSkipsChapters = remoteNextPrevSkipsChapters,
        requeueOnSwitch = requeueOnSwitch,
        syncEnabled = syncEnabled,
        streamingMethod = streamingMethod,
        hlsAvailable = hlsPlaybackSupport.supportsHls,
        syncIntervalUnmetered = syncIntervalUnmetered,
        syncIntervalMetered = syncIntervalMetered,
        autoSyncEnabled = syncEnabled && autoSyncEnabled,
        playbackHistoryEnabled = playbackHistoryEnabled,
        autoRewindOnResumeEnabled = autoRewindOnResumeEnabled,
        resumeRewindConfig = resumeRewindConfig,
        resumeRewindPreview = resumeRewindPreview,
        autoRewindStopAtChapterBoundary = autoRewindStopAtChapterBoundary,
        bookTimeInPlaybackUi = bookTimeInPlaybackUi,
        playbackWavyScrubber = playbackWavyScrubber,
        scrollingTitles = scrollingTitles,
      ),
      sleepSettings = SleepSettingsInfo(
        shakeToReset = shakeToResetEnabled,
        shakeSensitivity = shakeSensitivity,
        fadeOutDuration = fadeOutDuration,
        autoSleepSetting = if (autoSleepTimerEnabled) {
          SleepSettingsInfo.AutoSleepSetting(
            start = autoSleepTimerStart,
            end = autoSleepTimerEnd,
            timer = autoSleepTimer,
            rewindEnabled = autoSleepRewindEnabled,
            rewindAmount = autoSleepRewindAmount,
          )
        } else {
          null
        },
      ),
      offline = offline,
      canDetectWifi = workOffline.canDetectWifi,
      workOfflineOnMobileData = workOfflineOnMobileData,
      reachability = reachability,
      socketSyncEnabled = socketSyncEnabled,
      customHeaders = customHeaders,
      localNetworkAccess = when {
        !localNetworkMissing || !isLocalServer -> null
        localNetworkDenied -> LocalNetworkAccess.Denied
        else -> LocalNetworkAccess.Missing
      },
      homeServerSettings = HomeServerSettingsInfo(
        isVisible = networkMonitor.isSupported && isLocalServer,
        homeServerOnMobileData = homeServerOnMobileData,
      ),
      aboutSettings = AboutSettingsInfo(
        crashReportingEnabled = crashReportingEnabled,
        analyticReportingEnabled = analyticReportingEnabled,
      ),
      helpSettings = HelpSettingsInfo(
        diagnostics = if (diagnosticLogs.isSupported && diagnosticReports.isSupported) {
          DiagnosticsInfo(
            logsEnabled = logsEnabled,
            logsAlwaysOn = diagnosticLogs.alwaysOn,
            logsRedacted = diagnosticLogs.redacted,
            logSizeBytes = logSizeBytes,
            maxLogSizeBytes = diagnosticLogs.maxSizeBytes,
            canShareReport = reportSharer.isSupported,
          )
        } else {
          null
        },
        working = reportWorking,
        notice = reportNotice,
      ),
      appUpdates = if (appUpdates.isSupported) {
        AppUpdatesSettingsInfo(
          update = appUpdate,
          check = appUpdateCheck,
          installedVersion = applicationInfo.versionName,
          installedBuild = applicationInfo.versionCode.toLong(),
          installedCommit = applicationInfo.buildCommit,
          showCommitDetails = applicationInfo.flavor == Flavor.Alpha,
          channel = appUpdates.channel,
          sheet = appUpdates.installSheet,
          showSheet = showAppUpdateSheet,
        )
      } else {
        null
      },
      androidAutoSettings = AndroidAutoSettingsInfo(
        isAndroidAutoAvailable = isAndroidAutoAvailable,
        categories = androidAutoCategories,
      ),
      developerSettings = DeveloperSettingsInfo(
        developerModeEnabled = developerModeEnabled || applicationInfo.debugBuild,
        sessionAge = sessionAge,
        hlsLargeItemThreshold = hlsLargeItemThreshold,
        showWidgetPinningPrompt = showWidgetPinningPrompt,
        analyticsDebugState = analytics.debugState,
        mediaButtonPackages = mediaButtonPackages,
        fakeAppUpdateAvailable = fakeAppUpdateAvailable,
        fakeAppUpdateFailDownload = fakeAppUpdateFailDownload,
        adaptToUnreachableServer = adaptToUnreachableServer,
        offloadSlowSpeeds = offloadSlowSpeeds,
        networkDiagnostics = NetworkDiagnostics(
          reachability = reachability,
          inRange = inRange,
          isLocalServer = isLocalServer,
          network = network,
          networkSupported = networkMonitor.isSupported,
          localNetworkPermissionMissing = localNetworkMissing,
        ),
        audioOutput = audioOutput,
      ),
    ) { event ->
      analyticUiEventHandler.handle(event)
      when (event) {
        SettingsUiEvent.Back -> navigator.pop()
        is SettingsUiEvent.SettingsPaneClick -> navigator.goTo(SettingsScreen(event.pane.screenPage))
        SettingsUiEvent.ConnectedProvidersClick -> navigator.goTo(ConnectedProvidersScreen)

        is SettingsUiEvent.AccountSettingEvent -> when (event) {
          is ChangeName -> {
            scope.launch { serverRepository.changeName(event.name) }
          }

          is SettingsUiEvent.AccountSettingEvent.KeepSignedInAfterReinstall -> {
            privacySettings.keepSignedInAfterReinstall = event.enabled
          }

          Logout -> {
            scope.launch { accountManager.logout(server.dataOrNull!!) }
          }
        }

        is SettingsUiEvent.ConnectionSettingEvent -> when (event) {
          is SettingsUiEvent.ConnectionSettingEvent.GoOffline -> workOffline.goOffline(event.choice)

          SettingsUiEvent.ConnectionSettingEvent.GoOnline -> workOffline.goOnline()

          is SettingsUiEvent.ConnectionSettingEvent.WorkOfflineOnMobileData -> {
            connectionSettings.workOfflineOnMobileData = event.enabled
          }

          is SettingsUiEvent.ConnectionSettingEvent.SocketSyncEnabled -> {
            connectionSettings.socketEnabled = event.enabled
          }

          is SettingsUiEvent.ConnectionSettingEvent.HomeServerOnMobileData -> {
            mobileDataSettings.homeServerOnMobileData = event.enabled
          }

          is SettingsUiEvent.ConnectionSettingEvent.SaveHeader -> {
            val id = userId ?: return@SettingsUiState
            val updated = customHeaders.withHeader(event.originalName, event.name, event.value)
            scope.launch { accountManager.setExtraHeaders(id, updated) }
          }

          SettingsUiEvent.ConnectionSettingEvent.AllowLocalNetwork -> scope.launch {
            // A denial (including a permanent one, which resolves without UI) leaves only the
            // system settings route
            localNetworkDenied = !localNetworkPermission.request()
          }

          SettingsUiEvent.ConnectionSettingEvent.OpenAppSettings -> localNetworkPermission.openSettings()

          is SettingsUiEvent.ConnectionSettingEvent.RemoveHeader -> {
            val id = userId ?: return@SettingsUiState
            scope.launch { accountManager.setExtraHeaders(id, customHeaders - event.name) }
          }
        }

        is SettingsUiEvent.AppearanceSettingEvent -> when (event) {
          is Theme -> themeSettings.themeMode = event.themeMode
          is DynamicItemDetailTheming -> themeSettings.dynamicallyThemeItemDetail = event.enabled
          is DynamicPlaybackTheming -> themeSettings.dynamicallyThemePlayback = event.enabled
          is ItemCardMarqueeEnabled -> libraryViewSettings.libraryItemMarqueeEnabled = event.enabled
          SettingsUiEvent.AppearanceSettingEvent.OpenThemeBuilder -> navigator.goTo(ThemePickerScreen)
        }

        is SettingsUiEvent.DownloadsSettingEvent -> when (event) {
          is ShowDownloadConfirmation -> libraryViewSettings.showConfirmDownload = event.enabled
          is SettingsUiEvent.DownloadsSettingEvent.DownloadOnWifiOnly -> {
            mobileDataSettings.downloadOnWifiOnly = event.enabled
          }
          is SettingsUiEvent.DownloadsSettingEvent.DownloadEpisodesOnPlayOrQueue -> {
            downloadSettings.downloadEpisodesOnPlayOrQueue = event.enabled
          }
          is SettingsUiEvent.DownloadsSettingEvent.DeleteFinishedEpisodes -> {
            downloadSettings.deleteFinishedEpisodes = event.enabled
          }
          SettingsUiEvent.DownloadsSettingEvent.ViewAllDownloads -> navigator.goTo(DownloadsScreen)
        }

        is SettingsUiEvent.PlaybackSettingEvent -> when (event) {
          is PlaybackRateChanged -> {
            val rates = playbackSettings.playbackRates.toMutableList()
            if (event.index in rates.indices) {
              rates[event.index] = event.rate
              playbackSettings.playbackRates = rates
            }
          }
          is ForwardTime -> playbackSettings.forwardTimeMs = event.forwardTime.inWholeMilliseconds
          is BackwardTime -> playbackSettings.backwardTimeMs = event.backwardTime.inWholeMilliseconds
          is TrackResetThreshold -> playbackSettings.trackResetThreshold = event.trackResetThreshold
          is Mp3IndexSeeking -> playbackSettings.enableMp3IndexSeeking = event.mp3IndexSeeking
          is AudioOffload -> playbackSettings.audioOffloadEnabled = event.enabled
          is RemoteNextPrevSkipsChapters ->
            playbackSettings.remoteNextPrevSkipsChapters = event.remoteNextPrevSkipsChapters
          is RequeueOnSwitch -> playbackSettings.requeueOnSwitch = event.enabled
          is SyncEnabled -> playbackSettings.syncEnabled = event.enabled
          is AutoSyncEnabled -> playbackSettings.autoSyncEnabled = event.enabled
          is StreamingMethodChanged -> playbackSettings.streamingMethod = event.method
          is SyncIntervalUnmetered -> playbackSettings.syncIntervalUnmetered = event.interval
          is SyncIntervalMetered -> playbackSettings.syncIntervalMetered = event.interval
          is PlaybackHistoryEnabled -> {
            playbackSettings.playbackHistoryEnabled = event.enabled
            if (!event.enabled) {
              scope.launch { playbackHistoryRepository.clearAll() }
            }
          }
          is AutoRewindOnResumeEnabled -> playbackSettings.autoRewindOnResumeEnabled = event.enabled
          is MinPauseThreshold -> {
            playbackSettings.resumeRewindConfig =
              playbackSettings.resumeRewindConfig.copy(minPauseThreshold = event.threshold)
          }
          is ResumeRewindRange -> {
            playbackSettings.resumeRewindConfig = playbackSettings.resumeRewindConfig.copy(
              minRewind = event.minRewind,
              maxRewind = event.maxRewind,
            )
          }
          is AutoRewindStopAtChapterBoundary ->
            playbackSettings.autoRewindStopAtChapterBoundary = event.enabled
          is BookTimeInPlaybackUi -> playbackSettings.bookTimeInPlaybackUi = event.enabled
          is PlaybackWavyScrubber -> playbackSettings.playbackWavyScrubber = event.enabled
          is ScrollingTitles -> playbackSettings.scrollingTitles = event.enabled
        }

        is SettingsUiEvent.SleepSettingEvent -> when (event) {
          is ShakeToReset -> sleepSettings.shakeToResetEnabled = event.enabled
          is ShakeSensitivity -> sleepSettings.shakeSensitivity = event.sensitivity
          is AutoSleepTimerEnabled -> sleepSettings.autoSleepTimerEnabled = event.enabled
          is AutoSleepTimerStart -> sleepSettings.autoSleepStart = event.time
          is AutoSleepTimerEnd -> sleepSettings.autoSleepEnd = event.time
          is AutoSleepTimer -> sleepSettings.autoSleepTimer = when (val timer = event.timer) {
            is PlaybackTimer.EndOfChapter -> SleepSettings.AutoSleepTimer.EndOfChapter
            is PlaybackTimer.Epoch -> SleepSettings.AutoSleepTimer.Epoch(timer.epochMillis)
          }

          is AutoSleepRewindEnabled -> sleepSettings.autoRewindEnabled = event.enabled
          is AutoSleepRewindAmount -> sleepSettings.autoRewindAmount = event.amount
          is FadeOutDuration -> sleepSettings.fadeOutDuration = event.duration
        }

        is SettingsUiEvent.AboutSettingEvent -> when (event) {
          ChangelogClick -> navigator.goTo(ChangelogScreen)
          AttributionsClick -> navigator.goTo(AttributionScreen)
          DeveloperClick -> navigator.goTo(UrlScreen(applicationUrls.developerHomepage))
          GithubClick -> navigator.goTo(UrlScreen(applicationUrls.githubDiscussion))
          PrivacyPolicyClick -> navigator.goTo(UrlScreen(applicationUrls.privacyPolicy))
          TermsOfServiceClick -> navigator.goTo(UrlScreen(applicationUrls.termsOfService))
          is SettingsUiEvent.AboutSettingEvent.AnalyticReportingEnabled -> {
            privacySettings.analyticReportingEnabled = event.enabled
          }
          is SettingsUiEvent.AboutSettingEvent.CrashReportingEnabled -> {
            privacySettings.crashReportingEnabled = event.enabled
          }
        }

        is SettingsUiEvent.HelpSettingEvent -> when (event) {
          SettingsUiEvent.HelpSettingEvent.AskCommunityClick -> {
            navigator.goTo(UrlScreen(applicationUrls.githubDiscussion))
          }

          is SettingsUiEvent.HelpSettingEvent.DiagnosticLogsEnabled -> scope.launch {
            diagnosticLogs.setEnabled(event.enabled)
            logsChanged++
          }

          SettingsUiEvent.HelpSettingEvent.DeleteLogsClick -> scope.launch {
            diagnosticLogs.delete()
            logsChanged++
          }

          SettingsUiEvent.HelpSettingEvent.ExportReportClick -> {
            if (reportWorking != null) return@SettingsUiState
            reportWorking = HelpAction.ExportReport
            scope.launch {
              try {
                val export = exportReport()
                // The copy in the user's files is theirs to keep; the share sheet is the quick
                // way to send it on from here. An open sheet is its own confirmation, and a
                // toast would sit on top of the apps in it.
                val shared = export is ReportExport.Saved && reportSharer.share(export)
                if (!shared) reportNotice = export.toNotice()
              } finally {
                reportWorking = null
                logsChanged++
              }
            }
          }

          SettingsUiEvent.HelpSettingEvent.ReportIssueClick -> {
            if (reportWorking != null) return@SettingsUiState
            reportWorking = HelpAction.ReportIssue
            scope.launch {
              try {
                val draft = issueReporter.draft(serverVersion = server.dataOrNull?.settings?.version)
                reportNotice = draft.attachment?.toNotice()
                navigator.goTo(UrlScreen(draft.url))
              } finally {
                reportWorking = null
                logsChanged++
              }
            }
          }

          SettingsUiEvent.HelpSettingEvent.NoticeShown -> reportNotice = null
        }

        is SettingsUiEvent.AppUpdatesSettingEvent -> when (event) {
          SettingsUiEvent.AppUpdatesSettingEvent.CheckNow -> appUpdates.refresh()
          SettingsUiEvent.AppUpdatesSettingEvent.OpenUpdateSheet -> showAppUpdateSheet = true
          SettingsUiEvent.AppUpdatesSettingEvent.UpdateSheetDismissed -> {
            showAppUpdateSheet = false
            appUpdates.refresh()
          }
        }

        is SettingsUiEvent.DeveloperSettingEvent -> when (event) {
          is SettingsUiEvent.DeveloperSettingEvent.SessionAge -> devSettings.sessionAge = event.sessionAge
          is SettingsUiEvent.DeveloperSettingEvent.HlsLargeItemThreshold ->
            devSettings.hlsLargeItemThreshold = event.threshold
          is SettingsUiEvent.DeveloperSettingEvent.AdaptToUnreachableServer ->
            devSettings.adaptToUnreachableServer = event.enabled
          is SettingsUiEvent.DeveloperSettingEvent.OffloadSlowSpeeds ->
            devSettings.offloadSlowSpeeds = event.enabled
          is SettingsUiEvent.DeveloperSettingEvent.ShowWidgetPinningChange ->
            appStateSettings.hasShownWidgetPinning = event.enabled
          is SettingsUiEvent.DeveloperSettingEvent.EnableDeveloperMode -> devSettings.developerModeEnabled = true
          is SettingsUiEvent.DeveloperSettingEvent.ClearMediaButtonPackages -> devSettings.clearMediaButtonPackages()
          is SettingsUiEvent.DeveloperSettingEvent.InvalidateCurrentAccount -> {
            scope.launch {
              accountManager.invalidateAccount(userSession.requiredUser)
            }
          }
          is SettingsUiEvent.DeveloperSettingEvent.FakeAppUpdateAvailable ->
            devSettings.fakeAppUpdateAvailable = event.enabled
          is SettingsUiEvent.DeveloperSettingEvent.FakeAppUpdateFailDownload ->
            devSettings.fakeAppUpdateFailDownload = event.enabled
          is SettingsUiEvent.DeveloperSettingEvent.ResetAppUpdateDismissals -> {
            appStateSettings.appUpdateDismissedVersionCode = 0L
          }
        }

        is SettingsUiEvent.AndroidAutoSettingEvent -> when (event) {
          is SettingsUiEvent.AndroidAutoSettingEvent.OpenAndroidAutoSettings -> androidAuto.openSettings()
          is SettingsUiEvent.AndroidAutoSettingEvent.SetCategoryVisible ->
            androidAutoSettings.setCategoryVisible(event.category, event.visible)
          is SettingsUiEvent.AndroidAutoSettingEvent.SetCategoryGridLayout ->
            androidAutoSettings.setCategoryGridLayout(event.category, event.isGrid)
          is SettingsUiEvent.AndroidAutoSettingEvent.ReorderCategories ->
            androidAutoSettings.setCategoryOrder(event.order)
        }
      }
    }
  }

  /** Collects a report and hands it to the user. A failure at either step is a failed export. */
  private suspend fun exportReport(): ReportExport = try {
    reportExporter.export(diagnosticReports.collect())
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    ReportExport.Failed(e)
  }

  private fun ReportExport.toNotice(): ReportNotice = when (this) {
    is ReportExport.Saved -> ReportNotice.Saved(fileName, directory)
    is ReportExport.Failed -> ReportNotice.Failed
  }
}

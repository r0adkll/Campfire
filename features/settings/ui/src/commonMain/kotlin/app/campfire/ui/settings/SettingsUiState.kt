// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.settings

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import app.campfire.audioplayer.model.AudioOutputDiagnostics
import app.campfire.audioplayer.model.PlaybackTimer
import app.campfire.common.screens.SettingsScreen
import app.campfire.core.app.ApplicationInfo
import app.campfire.core.app.BuildCommit
import app.campfire.core.coroutines.LoadState
import app.campfire.core.model.Server
import app.campfire.network.reachability.NetworkSnapshot
import app.campfire.network.reachability.OfflineChoice
import app.campfire.network.reachability.OfflineState
import app.campfire.network.reachability.Reachability
import app.campfire.settings.api.AndroidAutoCategory
import app.campfire.settings.api.AndroidAutoCategoryConfig
import app.campfire.settings.api.ResumeRewindConfig
import app.campfire.settings.api.ResumeRewindTier
import app.campfire.settings.api.SleepSettings
import app.campfire.settings.api.SleepSettings.AutoSleepTimer
import app.campfire.settings.api.SleepSettings.ShakeSensitivity
import app.campfire.settings.api.StreamingMethod
import app.campfire.settings.api.ThemeMode
import app.campfire.ui.theming.api.AppTheme
import app.campfire.updates.AppUpdateCheck
import app.campfire.updates.source.AppUpdate
import app.campfire.updates.source.AppUpdateSheet
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import kotlin.time.Duration
import kotlinx.datetime.LocalTime

@Stable
data class SettingsUiState(
  val server: LoadState<out Server>,
  /** Whether sign-ins are kept across a reinstall, or null where they can't be. */
  val keepSignedInAfterReinstall: Boolean? = null,
  val isShakingAvailable: Boolean,
  val isAndroidAutoPaneVisible: Boolean,
  val applicationInfo: ApplicationInfo,
  val offline: OfflineState,
  /** Whether the Wi-Fi based ways to work offline apply on this device. */
  val canDetectWifi: Boolean,
  val workOfflineOnMobileData: Boolean,
  /** What the app last learned about reaching the server, for the connection status card. */
  val reachability: Reachability,
  val socketSyncEnabled: Boolean,
  /** Extra headers sent with every request to the server, e.g. for reverse-proxy auth. */
  val customHeaders: Map<String, String>,
  /** Set while the OS is blocking the local server for lack of the local network permission. */
  val localNetworkAccess: LocalNetworkAccess?,
  val homeServerSettings: HomeServerSettingsInfo,
  val appearanceSettings: AppearanceSettingsInfo,
  val downloadsSettings: DownloadsSettingsInfo,
  val playbackSettings: PlaybackSettingsInfo,
  val sleepSettings: SleepSettingsInfo,
  val androidAutoSettings: AndroidAutoSettingsInfo,
  val aboutSettings: AboutSettingsInfo,
  val helpSettings: HelpSettingsInfo,
  /** Null where this build doesn't update itself, which hides the App updates pane. */
  val appUpdates: AppUpdatesSettingsInfo?,
  val developerSettings: DeveloperSettingsInfo,
  val eventSink: (SettingsUiEvent) -> Unit,
) : CircuitUiState

enum class LocalNetworkAccess {
  /** Not granted yet; asking will show the system prompt. */
  Missing,

  /** Asking didn't grant it (possibly a permanent denial); only system settings can now. */
  Denied,
}

@Immutable
data class HomeServerSettingsInfo(
  /**
   * Shown only for a server with a local address, on a platform that can tell mobile data
   * apart; it has no effect anywhere else.
   */
  val isVisible: Boolean,
  val homeServerOnMobileData: Boolean,
)

@Immutable
data class AppearanceSettingsInfo(
  val appTheme: AppTheme,
  val themeMode: ThemeMode,
  val dynamicItemDetailTheming: Boolean,
  val dynamicPlaybackTheming: Boolean,
  val itemCardMarqueeEnabled: Boolean,
)

@Immutable
data class DownloadsSettingsInfo(
  val showDownloadConfirmation: Boolean,
  /** Only where downloads can wait for Wi-Fi (Android, iOS); desktop never reports mobile data. */
  val isWifiOnlyAvailable: Boolean,
  val downloadOnWifiOnly: Boolean,
  val downloadEpisodesOnPlayOrQueue: Boolean,
  val deleteFinishedEpisodes: Boolean,
  /** Everything downloaded or downloading, which the Downloads screen lists. */
  val downloadCount: Int,
)

@Immutable
data class PlaybackSettingsInfo(
  val playbackRates: List<Float>,
  val forwardTime: Duration,
  val backwardTime: Duration,
  val trackResetThreshold: Duration,
  val mp3IndexSeeking: Boolean,
  val audioOffloadEnabled: Boolean,
  /** Whether this platform's player can offload audio to the hardware; hides the setting otherwise. */
  val audioOffloadAvailable: Boolean,
  val remoteNextPrevSkipsChapters: Boolean,
  val requeueOnSwitch: Boolean,
  val syncEnabled: Boolean,
  val autoSyncEnabled: Boolean,
  val streamingMethod: StreamingMethod,
  /** Whether this platform's player can stream HLS at all; hides the streaming method chooser otherwise. */
  val hlsAvailable: Boolean,
  val syncIntervalUnmetered: Duration,
  val syncIntervalMetered: Duration,
  val playbackHistoryEnabled: Boolean,
  val autoRewindOnResumeEnabled: Boolean,
  val resumeRewindConfig: ResumeRewindConfig,
  val resumeRewindPreview: List<ResumeRewindTier>,
  val autoRewindStopAtChapterBoundary: Boolean,
  val bookTimeInPlaybackUi: Boolean,
  val playbackWavyScrubber: Boolean,
  val scrollingTitles: Boolean,
)

@Immutable
data class SleepSettingsInfo(
  val shakeToReset: Boolean,
  val shakeSensitivity: ShakeSensitivity,
  val fadeOutDuration: Duration,
  val autoSleepSetting: AutoSleepSetting? = null,
) {

  @Immutable
  data class AutoSleepSetting(
    val start: LocalTime,
    val end: LocalTime,
    val timer: AutoSleepTimer,
    val rewindEnabled: Boolean,
    val rewindAmount: Duration,
  )
}

@Immutable
data class AboutSettingsInfo(
  val crashReportingEnabled: Boolean,
  val analyticReportingEnabled: Boolean,
)

/** The Help & feedback pane: where to ask, how to report a problem, and the logs to report it with. */
@Immutable
data class HelpSettingsInfo(
  /** Null where this platform collects no logs and builds no report; the pane then only links out. */
  val diagnostics: DiagnosticsInfo? = null,
  /** The action collecting a report right now, which takes both out of play until it is done. */
  val working: HelpAction? = null,
  /** What became of the last report, to confirm once; cleared by [SettingsUiEvent.HelpSettingEvent.NoticeShown]. */
  val notice: ReportNotice? = null,
)

@Immutable
data class DiagnosticsInfo(
  val logsEnabled: Boolean,
  /** Debug builds collect regardless, so the switch is shown on and locked. */
  val logsAlwaysOn: Boolean,
  /** False in debug builds, whose logs keep server addresses and tokens. */
  val logsRedacted: Boolean,
  /** How much the collected logs take up on this device. */
  val logSizeBytes: Long,
  /** The most they will ever take up. */
  val maxLogSizeBytes: Long,
  /** Whether exporting a report also opens the share sheet on it. */
  val canShareReport: Boolean = false,
)

enum class HelpAction { ReportIssue, ExportReport }

sealed interface ReportNotice {
  /** The report is in the user's Downloads folder, or in [directory] where there is no such folder. */
  data class Saved(val fileName: String, val directory: String? = null) : ReportNotice
  data object Failed : ReportNotice
}

/** The App updates pane, for builds that update themselves. */
@Immutable
data class AppUpdatesSettingsInfo(
  /** The newest build waiting, with how far its install has got; null when up to date. */
  val update: AppUpdate?,
  val check: AppUpdateCheck,
  /** This install's version name and code. */
  val installedVersion: String,
  val installedBuild: Long,
  /** The commit this install was built from; null without git information. */
  val installedCommit: BuildCommit? = null,
  /** Whether to show [installedCommit]'s time and subject, not just its SHA: Alpha builds only. */
  val showCommitDetails: Boolean = false,
  /** The release channel this build follows, where the update source has them. */
  val channel: String?,
  val sheet: AppUpdateSheet,
  val showSheet: Boolean,
)

@Immutable
data class AndroidAutoSettingsInfo(
  val isAndroidAutoAvailable: Boolean,
  val categories: List<AndroidAutoCategoryConfig>,
)

@Immutable
data class DeveloperSettingsInfo(
  val developerModeEnabled: Boolean,
  val sessionAge: Duration,
  val hlsLargeItemThreshold: Duration,
  val showWidgetPinningPrompt: Boolean,
  val analyticsDebugState: String,
  val mediaButtonPackages: Set<String>,
  val fakeAppUpdateAvailable: Boolean,
  val fakeAppUpdateFailDownload: Boolean,
  val adaptToUnreachableServer: Boolean,
  val offloadSlowSpeeds: Boolean,
  val networkDiagnostics: NetworkDiagnostics,
  /** How the player is getting audio to the device, or null with no player or report. */
  val audioOutput: AudioOutputDiagnostics?,
)

/** A read-only view of what the reachability layer currently believes, for field debugging. */
@Immutable
data class NetworkDiagnostics(
  val reachability: Reachability,
  val inRange: Boolean,
  val isLocalServer: Boolean,
  val network: NetworkSnapshot,
  val networkSupported: Boolean,
  val localNetworkPermissionMissing: Boolean,
)

enum class SettingsPane {
  Account,
  Connection,
  Appearance,
  Downloads,
  Playback,
  Sleep,
  AndroidAuto,
  Updates,
  About,
  Help,
  Developer,
  ;

  val screenPage: SettingsScreen.Page get() = when (this) {
    Account -> SettingsScreen.Page.Account
    Connection -> SettingsScreen.Page.Connection
    Appearance -> SettingsScreen.Page.Appearance
    Downloads -> SettingsScreen.Page.Downloads
    Playback -> SettingsScreen.Page.Playback
    Sleep -> SettingsScreen.Page.Sleep
    AndroidAuto -> SettingsScreen.Page.AndroidAuto
    Updates -> SettingsScreen.Page.Updates
    About -> SettingsScreen.Page.About
    Help -> SettingsScreen.Page.Help
    Developer -> SettingsScreen.Page.Developer
  }
}

sealed interface SettingsUiEvent : CircuitUiEvent {
  data object Back : SettingsUiEvent
  data class SettingsPaneClick(val pane: SettingsPane) : SettingsUiEvent
  data object ConnectedProvidersClick : SettingsUiEvent

  // Account Pane Events
  sealed interface AccountSettingEvent : SettingsUiEvent {
    data class ChangeName(val name: String) : AccountSettingEvent
    data object Logout : AccountSettingEvent
    data class KeepSignedInAfterReinstall(val enabled: Boolean) : AccountSettingEvent
  }

  // Appearance Pane Events
  sealed interface ConnectionSettingEvent : SettingsUiEvent {
    data class GoOffline(val choice: OfflineChoice) : ConnectionSettingEvent
    data object GoOnline : ConnectionSettingEvent
    data class WorkOfflineOnMobileData(val enabled: Boolean) : ConnectionSettingEvent
    data class SocketSyncEnabled(val enabled: Boolean) : ConnectionSettingEvent
    data class HomeServerOnMobileData(val enabled: Boolean) : ConnectionSettingEvent

    /** Adds or edits a header; [originalName] is the header being edited, if any. */
    data class SaveHeader(val originalName: String?, val name: String, val value: String) : ConnectionSettingEvent
    data class RemoveHeader(val name: String) : ConnectionSettingEvent
    data object AllowLocalNetwork : ConnectionSettingEvent
    data object OpenAppSettings : ConnectionSettingEvent
  }

  sealed interface AppearanceSettingEvent : SettingsUiEvent {
    data class Theme(val themeMode: ThemeMode) : AppearanceSettingEvent
    data class DynamicItemDetailTheming(val enabled: Boolean) : AppearanceSettingEvent
    data class DynamicPlaybackTheming(val enabled: Boolean) : AppearanceSettingEvent
    data class ItemCardMarqueeEnabled(val enabled: Boolean) : AppearanceSettingEvent
    data object OpenThemeBuilder : AppearanceSettingEvent
  }

  // Downloads Pane Events
  sealed interface DownloadsSettingEvent : SettingsUiEvent {
    data class ShowDownloadConfirmation(val enabled: Boolean) : DownloadsSettingEvent
    data class DownloadOnWifiOnly(val enabled: Boolean) : DownloadsSettingEvent
    data class DownloadEpisodesOnPlayOrQueue(val enabled: Boolean) : DownloadsSettingEvent
    data class DeleteFinishedEpisodes(val enabled: Boolean) : DownloadsSettingEvent
    data object ViewAllDownloads : DownloadsSettingEvent
  }

  // Playback Setting Events
  sealed interface PlaybackSettingEvent : SettingsUiEvent {
    data class PlaybackRateChanged(val index: Int, val rate: Float) : PlaybackSettingEvent
    data class ForwardTime(val forwardTime: Duration) : PlaybackSettingEvent
    data class BackwardTime(val backwardTime: Duration) : PlaybackSettingEvent
    data class TrackResetThreshold(val trackResetThreshold: Duration) : PlaybackSettingEvent
    data class Mp3IndexSeeking(val mp3IndexSeeking: Boolean) : PlaybackSettingEvent
    data class AudioOffload(val enabled: Boolean) : PlaybackSettingEvent
    data class RemoteNextPrevSkipsChapters(val remoteNextPrevSkipsChapters: Boolean) : PlaybackSettingEvent
    data class RequeueOnSwitch(val enabled: Boolean) : PlaybackSettingEvent
    data class SyncEnabled(val enabled: Boolean) : PlaybackSettingEvent
    data class AutoSyncEnabled(val enabled: Boolean) : PlaybackSettingEvent
    data class StreamingMethodChanged(val method: StreamingMethod) : PlaybackSettingEvent
    data class SyncIntervalUnmetered(val interval: Duration) : PlaybackSettingEvent
    data class SyncIntervalMetered(val interval: Duration) : PlaybackSettingEvent
    data class PlaybackHistoryEnabled(val enabled: Boolean) : PlaybackSettingEvent
    data class AutoRewindOnResumeEnabled(val enabled: Boolean) : PlaybackSettingEvent
    data class MinPauseThreshold(val threshold: Duration) : PlaybackSettingEvent
    data class ResumeRewindRange(
      val minRewind: Duration,
      val maxRewind: Duration,
    ) : PlaybackSettingEvent
    data class AutoRewindStopAtChapterBoundary(val enabled: Boolean) : PlaybackSettingEvent
    data class BookTimeInPlaybackUi(val enabled: Boolean) : PlaybackSettingEvent
    data class PlaybackWavyScrubber(val enabled: Boolean) : PlaybackSettingEvent
    data class ScrollingTitles(val enabled: Boolean) : PlaybackSettingEvent
  }

  // Sleep Setting Events
  sealed interface SleepSettingEvent : SettingsUiEvent {
    data class ShakeToReset(val enabled: Boolean) : SleepSettingEvent
    data class ShakeSensitivity(val sensitivity: SleepSettings.ShakeSensitivity) : SleepSettingEvent
    data class AutoSleepTimerEnabled(val enabled: Boolean) : SleepSettingEvent
    data class AutoSleepTimerStart(val time: LocalTime) : SleepSettingEvent
    data class AutoSleepTimerEnd(val time: LocalTime) : SleepSettingEvent
    data class AutoSleepTimer(val timer: PlaybackTimer) : SleepSettingEvent
    data class AutoSleepRewindEnabled(val enabled: Boolean) : SleepSettingEvent
    data class AutoSleepRewindAmount(val amount: Duration) : SleepSettingEvent
    data class FadeOutDuration(val duration: Duration) : SleepSettingEvent
  }

  sealed interface AboutSettingEvent : SettingsUiEvent {
    data object DeveloperClick : AboutSettingEvent
    data object GithubClick : AboutSettingEvent
    data object PrivacyPolicyClick : AboutSettingEvent
    data object TermsOfServiceClick : AboutSettingEvent
    data object AttributionsClick : AboutSettingEvent
    data object ChangelogClick : AboutSettingEvent
    data class CrashReportingEnabled(val enabled: Boolean) : AboutSettingEvent
    data class AnalyticReportingEnabled(val enabled: Boolean) : AboutSettingEvent
  }

  sealed interface HelpSettingEvent : SettingsUiEvent {
    data object AskCommunityClick : HelpSettingEvent

    /** Drafts a GitHub issue, saving a report to attach when there are logs. */
    data object ReportIssueClick : HelpSettingEvent
    data class DiagnosticLogsEnabled(val enabled: Boolean) : HelpSettingEvent
    data object ExportReportClick : HelpSettingEvent
    data object DeleteLogsClick : HelpSettingEvent
    data object NoticeShown : HelpSettingEvent
  }

  sealed interface AppUpdatesSettingEvent : SettingsUiEvent {
    data object CheckNow : AppUpdatesSettingEvent
    data object OpenUpdateSheet : AppUpdatesSettingEvent
    data object UpdateSheetDismissed : AppUpdatesSettingEvent
  }

  sealed interface DeveloperSettingEvent : SettingsUiEvent {
    data object EnableDeveloperMode : DeveloperSettingEvent
    data object InvalidateCurrentAccount : DeveloperSettingEvent
    data object ClearMediaButtonPackages : DeveloperSettingEvent
    data class SessionAge(val sessionAge: Duration) : DeveloperSettingEvent
    data class HlsLargeItemThreshold(val threshold: Duration) : DeveloperSettingEvent
    data class AdaptToUnreachableServer(val enabled: Boolean) : DeveloperSettingEvent
    data class OffloadSlowSpeeds(val enabled: Boolean) : DeveloperSettingEvent
    data class ShowWidgetPinningChange(val enabled: Boolean) : DeveloperSettingEvent
    data class FakeAppUpdateAvailable(val enabled: Boolean) : DeveloperSettingEvent
    data class FakeAppUpdateFailDownload(val enabled: Boolean) : DeveloperSettingEvent
    data object ResetAppUpdateDismissals : DeveloperSettingEvent
  }

  // Android Auto Pane Events
  sealed interface AndroidAutoSettingEvent : SettingsUiEvent {
    data object OpenAndroidAutoSettings : AndroidAutoSettingEvent
    data class SetCategoryVisible(
      val category: AndroidAutoCategory,
      val visible: Boolean,
    ) : AndroidAutoSettingEvent
    data class SetCategoryGridLayout(
      val category: AndroidAutoCategory,
      val isGrid: Boolean,
    ) : AndroidAutoSettingEvent
    data class ReorderCategories(val order: List<AndroidAutoCategory>) : AndroidAutoSettingEvent
  }
}

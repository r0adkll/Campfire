import AppIntents

/// Where a widget button's press ends up. The system runs these intents in the app, launching
/// it in the background if it has to, and the app sets `perform` as it starts. The widget
/// extension compiles the intents so its buttons can name them, but never runs them.
enum WidgetActionRouter {
    static var perform: (@MainActor (String) async -> Void)?
}

/// Play and pause are separate, rather than one toggle, so a press does what the button showed
/// even when the widget was out of date: pausing a player that has already stopped does nothing.
struct PlayIntent: AudioPlaybackIntent {
    static var title: LocalizedStringResource = "Play"
    static var isDiscoverable: Bool = false

    @MainActor
    func perform() async throws -> some IntentResult {
        await WidgetActionRouter.perform?("play")
        return .result()
    }
}

struct PauseIntent: AudioPlaybackIntent {
    static var title: LocalizedStringResource = "Pause"
    static var isDiscoverable: Bool = false

    @MainActor
    func perform() async throws -> some IntentResult {
        await WidgetActionRouter.perform?("pause")
        return .result()
    }
}

struct RewindIntent: AudioPlaybackIntent {
    static var title: LocalizedStringResource = "Skip Back"
    static var isDiscoverable: Bool = false

    @MainActor
    func perform() async throws -> some IntentResult {
        await WidgetActionRouter.perform?("rewind")
        return .result()
    }
}

struct ForwardIntent: AudioPlaybackIntent {
    static var title: LocalizedStringResource = "Skip Ahead"
    static var isDiscoverable: Bool = false

    @MainActor
    func perform() async throws -> some IntentResult {
        await WidgetActionRouter.perform?("forward")
        return .result()
    }
}

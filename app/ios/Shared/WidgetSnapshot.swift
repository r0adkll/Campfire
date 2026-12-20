import Foundation

/// What the widgets show, as the app last wrote it. The Kotlin side writes this shape
/// (`WidgetSnapshot.kt`), so a change here is a change there.
struct WidgetSnapshot: Codable, Equatable {
    /// The newest shape this build understands.
    static let supportedVersion = 1

    var version: Int = WidgetSnapshot.supportedVersion
    var signedIn: Bool
    var nowPlaying: NowPlaying?

    static let signedOut = WidgetSnapshot(signedIn: false, nowPlaying: nil)

    enum Status: String, Codable {
        case playing, paused, loading
    }

    struct NowPlaying: Codable, Equatable {
        var itemId: String
        /// The chapter or episode.
        var title: String
        var bookTitle: String
        var author: String?
        var coverFile: String?
        var status: Status
        /// Into the chapter, as of `anchorEpochMillis`.
        var positionSeconds: Double
        /// Of the chapter.
        var durationSeconds: Double
        var speed: Double
        var anchorEpochMillis: Double
        var bookProgress: Double
        var rewindSeconds: Int
        var forwardSeconds: Int
    }
}

extension WidgetSnapshot.NowPlaying {
    var isPlaying: Bool { status == .playing && speed > 0 && durationSeconds > 0 }

    private var anchor: Date { Date(timeIntervalSince1970: anchorEpochMillis / 1000) }

    /// When the chapter began and will end by the clock, at the speed it is playing. Only
    /// meaningful while playing.
    var chapterInterval: ClosedRange<Date> {
        let start = anchor.addingTimeInterval(-positionSeconds / speed)
        let end = anchor.addingTimeInterval(max(durationSeconds - positionSeconds, 0) / speed)
        return start ... max(start, end)
    }

    /// From 0 to 1 through the chapter, where it was last left.
    var chapterProgress: Double {
        guard durationSeconds > 0 else { return 0 }
        return min(max(positionSeconds / durationSeconds, 0), 1)
    }

    /// Listening time left in the chapter at the speed it plays, from where it was last left.
    var remainingSeconds: Double {
        max(durationSeconds - positionSeconds, 0) / max(speed, 0.1)
    }
}

/// The folder the app shares with its widgets. Both sides name the same app group
/// (`WidgetStore.kt`).
enum WidgetStore {
    static let appGroup = "group.com.r0adkll.campfire"

    private static var folder: URL? {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: appGroup)?
            .appendingPathComponent("widgets", isDirectory: true)
    }

    /// The app's last snapshot. Signed out when there is none, or it is one this build can't read.
    static func load() -> WidgetSnapshot {
        guard let url = folder?.appendingPathComponent("snapshot.json"),
              let data = try? Data(contentsOf: url),
              let snapshot = try? JSONDecoder().decode(WidgetSnapshot.self, from: data),
              snapshot.version <= WidgetSnapshot.supportedVersion
        else { return .signedOut }
        return snapshot
    }

    static func fileURL(named name: String) -> URL? {
        folder?.appendingPathComponent(name)
    }
}

/// The links a widget opens the app with. The Kotlin side reads them (`WidgetLinks.kt`).
enum WidgetLinks {
    static let player = URL(string: "campfire://player")!

    static func item(id: String) -> URL {
        URL(string: "campfire://item/\(id)") ?? player
    }
}

import SwiftUI
import UIKit
import WidgetKit

/// The book in the player, with its controls: the Home Screen and StandBy counterpart of
/// Android's playback widget, plus Lock Screen sizes.
struct NowPlayingWidget: Widget {
    static let kind = "app.campfire.widgets.now-playing"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: Self.kind, provider: NowPlayingProvider()) { entry in
            NowPlayingWidgetView(entry: entry)
        }
        .configurationDisplayName("Now Playing")
        .description("Control the playback of your audio content.")
        .supportedFamilies([
            .systemSmall, .systemMedium,
            .accessoryCircular, .accessoryRectangular, .accessoryInline,
        ])
    }
}

struct NowPlayingEntry: TimelineEntry {
    let date: Date
    let snapshot: WidgetSnapshot
    let cover: UIImage?

    var nowPlaying: WidgetSnapshot.NowPlaying? { snapshot.nowPlaying }
}

struct NowPlayingProvider: TimelineProvider {
    func placeholder(in _: Context) -> NowPlayingEntry {
        NowPlayingEntry(date: .now, snapshot: .sample, cover: nil)
    }

    func getSnapshot(in context: Context, completion: @escaping (NowPlayingEntry) -> Void) {
        // The widget gallery shows a book rather than whatever state the app happens to be in
        completion(context.isPreview ? placeholder(in: context) : entry(for: WidgetStore.load(), at: .now))
    }

    func getTimeline(in _: Context, completion: @escaping (Timeline<NowPlayingEntry>) -> Void) {
        let snapshot = WidgetStore.load()
        var entries = [entry(for: snapshot, at: .now)]

        // The app writes a new snapshot at every chapter. If none has arrived by the time this
        // chapter should have ended, the app is gone, and the widget must not go on claiming to play.
        if let playing = snapshot.nowPlaying, playing.isPlaying {
            let end = playing.chapterInterval.upperBound
            var stopped = snapshot
            stopped.nowPlaying?.status = .paused
            stopped.nowPlaying?.positionSeconds = playing.durationSeconds
            entries.append(entry(for: stopped, at: max(end, Date.now.addingTimeInterval(1))))
        }

        // Nothing more to show until the app says so, which it does by reloading the timeline
        completion(Timeline(entries: entries, policy: .never))
    }

    private func entry(for snapshot: WidgetSnapshot, at date: Date) -> NowPlayingEntry {
        let cover = snapshot.nowPlaying?.coverFile
            .flatMap(WidgetStore.fileURL(named:))
            .flatMap { UIImage(contentsOfFile: $0.path) }
        return NowPlayingEntry(date: date, snapshot: snapshot, cover: cover)
    }
}

extension WidgetSnapshot {
    /// Stands in for a real book in the widget gallery and while the widget loads.
    static let sample = WidgetSnapshot(
        signedIn: true,
        nowPlaying: NowPlaying(
            itemId: "sample",
            title: "Chapter 3",
            bookTitle: "The Wind in the Willows",
            author: "Kenneth Grahame",
            coverFile: nil,
            status: .paused,
            positionSeconds: 754,
            durationSeconds: 1820,
            speed: 1,
            anchorEpochMillis: 0,
            bookProgress: 0.32,
            rewindSeconds: 10,
            forwardSeconds: 30
        )
    )
}

import AppIntents
import SwiftUI
import WidgetKit

struct NowPlayingWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: NowPlayingEntry

    var body: some View {
        Group {
            if let playing = entry.nowPlaying {
                switch family {
                case .systemSmall: SmallPlayer(playing: playing, cover: entry.cover, date: entry.date)
                case .accessoryCircular: CircularPlayer(playing: playing, date: entry.date)
                case .accessoryRectangular: RectangularPlayer(playing: playing, date: entry.date)
                case .accessoryInline: InlinePlayer(playing: playing, date: entry.date)
                default: MediumPlayer(playing: playing, cover: entry.cover, date: entry.date)
                }
            } else {
                NothingPlaying(signedIn: entry.snapshot.signedIn)
            }
        }
        .widgetURL(entry.nowPlaying == nil ? nil : WidgetLinks.player)
        .containerBackground(for: .widget) {
            WidgetBackdrop(cover: entry.nowPlaying == nil ? nil : entry.cover)
        }
    }
}

// MARK: - Home Screen

private struct SmallPlayer: View {
    let playing: WidgetSnapshot.NowPlaying
    let cover: UIImage?
    let date: Date

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .top) {
                CoverImage(cover: cover, cornerRadius: 10)
                    .frame(width: 60, height: 60)
                Spacer(minLength: 0)
                PlayButton(playing: playing, size: 40)
            }
            Spacer(minLength: 6)
            Text(playing.title)
                .font(.footnote.weight(.semibold))
                .lineLimit(1)
            Text(playing.bookTitle)
                .font(.caption2)
                .opacity(0.75)
                .lineLimit(1)
            ChapterProgress(playing: playing, date: date)
                .padding(.top, 8)
        }
        .foregroundStyle(.white)
    }
}

private struct MediumPlayer: View {
    let playing: WidgetSnapshot.NowPlaying
    let cover: UIImage?
    let date: Date

    var body: some View {
        HStack(spacing: 14) {
            CoverImage(cover: cover, cornerRadius: 12)
                .aspectRatio(1, contentMode: .fit)

            VStack(alignment: .leading, spacing: 0) {
                Text(playing.title)
                    .font(.subheadline.weight(.semibold))
                    .lineLimit(1)
                Text(byline)
                    .font(.caption)
                    .opacity(0.75)
                    .lineLimit(1)
                Spacer(minLength: 4)
                HStack(spacing: 8) {
                    ChapterProgress(playing: playing, date: date, showsRemaining: false)
                    RemainingTime(playing: playing, date: date, alignment: .trailing)
                        .frame(width: 52, alignment: .trailing)
                }
                Spacer(minLength: 4)
                HStack {
                    SkipButton(intent: RewindIntent(), symbol: "gobackward", seconds: playing.rewindSeconds, playing: playing)
                    Spacer(minLength: 0)
                    PlayButton(playing: playing, size: 44)
                    Spacer(minLength: 0)
                    SkipButton(intent: ForwardIntent(), symbol: "goforward", seconds: playing.forwardSeconds, playing: playing)
                }
                .padding(.horizontal, 8)
            }
        }
        .foregroundStyle(.white)
    }

    private var byline: String {
        [playing.bookTitle, playing.author ?? ""].filter { !$0.isEmpty }.joined(separator: " · ")
    }
}

private struct NothingPlaying: View {
    @Environment(\.widgetFamily) private var family
    let signedIn: Bool

    var body: some View {
        switch family {
        case .accessoryCircular:
            ZStack {
                AccessoryWidgetBackground()
                CampfireLogo(inColor: false).padding(12)
            }
        case .accessoryInline:
            Label { Text("Campfire") } icon: { Image("CampfireLogo").renderingMode(.template) }
        case .accessoryRectangular:
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    CampfireLogo(inColor: false).frame(width: 18, height: 18)
                    Text("Campfire").font(.headline)
                }
                Text(subtitle).font(.caption).opacity(0.75)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        default:
            VStack(alignment: .leading, spacing: 2) {
                CampfireLogo(inColor: true)
                    .frame(width: 44, height: 44)
                Spacer(minLength: 0)
                Text(signedIn ? "Nothing playing" : "Open Campfire")
                    .font(.headline)
                Text(subtitle)
                    .font(.caption)
                    .opacity(0.75)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
            .foregroundStyle(.white)
        }
    }

    private var subtitle: String {
        signedIn ? "Pick a book to listen to" : "to listen to your next tale"
    }
}

/// The fire and logs at the heart of the app icon. In its own colours on the Home Screen; as a
/// single-colour shape on the Lock Screen, which draws everything in one tone anyway.
private struct CampfireLogo: View {
    let inColor: Bool

    var body: some View {
        if inColor {
            Image("CampfireLogo")
                .resizable()
                .widgetDesaturatedWhenTinted()
                .aspectRatio(contentMode: .fit)
        } else {
            Image("CampfireLogo")
                .renderingMode(.template)
                .resizable()
                .aspectRatio(contentMode: .fit)
        }
    }
}

// MARK: - Lock Screen

private struct CircularPlayer: View {
    let playing: WidgetSnapshot.NowPlaying
    let date: Date

    var body: some View {
        Group {
            if playing.isPlaying {
                ProgressView(timerInterval: playing.chapterInterval, countsDown: false) {
                    EmptyView()
                } currentValueLabel: {
                    Image(systemName: "pause.fill")
                }
            } else {
                ProgressView(value: playing.chapterProgress) {
                    EmptyView()
                } currentValueLabel: {
                    Image(systemName: "play.fill")
                }
            }
        }
        .progressViewStyle(.circular)
    }
}

private struct RectangularPlayer: View {
    let playing: WidgetSnapshot.NowPlaying
    let date: Date

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(playing.title)
                .font(.headline)
                .lineLimit(1)
                .widgetAccentable()
            Text(playing.bookTitle)
                .font(.caption)
                .lineLimit(1)
            ChapterProgress(playing: playing, date: date, showsRemaining: false)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

private struct InlinePlayer: View {
    let playing: WidgetSnapshot.NowPlaying
    let date: Date

    var body: some View {
        Label(playing.title, systemImage: playing.isPlaying ? "play.fill" : "pause.fill")
    }
}

// MARK: - Parts

/// The chapter's progress, which counts up by itself while playing.
private struct ChapterProgress: View {
    let playing: WidgetSnapshot.NowPlaying
    let date: Date
    var showsRemaining = true

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Group {
                if playing.isPlaying {
                    ProgressView(timerInterval: playing.chapterInterval, countsDown: false) {
                        EmptyView()
                    } currentValueLabel: {
                        EmptyView()
                    }
                } else {
                    ProgressView(value: playing.chapterProgress)
                }
            }
            .progressViewStyle(.linear)
            .labelsHidden()
            .tint(.white)
            // Both kinds of bar take the same room, so nothing moves when playback starts or stops
            .frame(height: 4)

            if showsRemaining {
                RemainingTime(playing: playing, date: date)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }
}

/// Listening time left in the chapter, at the speed it plays.
private struct RemainingTime: View {
    let playing: WidgetSnapshot.NowPlaying
    let date: Date
    var alignment: TextAlignment = .leading

    var body: some View {
        Group {
            if playing.isPlaying, playing.chapterInterval.upperBound > date {
                // A counting text is as wide as it is offered, so its alignment is what places it
                Text(timerInterval: date ... playing.chapterInterval.upperBound, countsDown: true)
                    .multilineTextAlignment(alignment)
            } else {
                Text(Duration.seconds(playing.remainingSeconds).formatted(.time(pattern: pattern)))
            }
        }
        .font(.caption2.monospacedDigit())
        .opacity(0.75)
        .lineLimit(1)
    }

    private var pattern: Duration.TimeFormatStyle.Pattern {
        playing.remainingSeconds >= 3600 ? .hourMinuteSecond : .minuteSecond
    }
}

private struct PlayButton: View {
    let playing: WidgetSnapshot.NowPlaying
    let size: CGFloat

    var body: some View {
        Group {
            if playing.status == .paused {
                Button(intent: PlayIntent()) { icon("play.fill") }
                    .accessibilityLabel("Play")
            } else {
                Button(intent: PauseIntent()) { icon("pause.fill") }
                    .accessibilityLabel("Pause")
            }
        }
        .buttonStyle(.plain)
        // Still getting ready: the press that started it is already being acted on
        .opacity(playing.status == .loading ? 0.5 : 1)
    }

    private func icon(_ symbol: String) -> some View {
        Image(systemName: symbol)
            .font(.system(size: size * 0.42, weight: .bold))
            .frame(width: size, height: size)
            .background(.white.opacity(0.22), in: Circle())
    }
}

private struct SkipButton<Intent: AppIntent>: View {
    let intent: Intent
    let symbol: String
    let seconds: Int
    let playing: WidgetSnapshot.NowPlaying

    var body: some View {
        Button(intent: intent) {
            Image(systemName: symbolName)
                .font(.system(size: 22, weight: .medium))
                .frame(width: 40, height: 40)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(symbol == "gobackward" ? "Skip back \(seconds) seconds" : "Skip ahead \(seconds) seconds")
    }

    /// The symbol with the skip length in it, for the lengths that have one.
    private var symbolName: String {
        let numbered = "\(symbol).\(seconds)"
        return UIImage(systemName: numbered) == nil ? symbol : numbered
    }
}

private struct CoverImage: View {
    let cover: UIImage?
    let cornerRadius: CGFloat

    var body: some View {
        Group {
            if let cover {
                Image(uiImage: cover)
                    .resizable()
                    .widgetFullColor()
                    .aspectRatio(contentMode: .fill)
            } else {
                ZStack {
                    Color.white.opacity(0.15)
                    Image(systemName: "book.closed.fill")
                        .font(.title2)
                        .opacity(0.6)
                }
            }
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .aspectRatio(1, contentMode: .fit)
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
    }
}

/// The cover, blurred and darkened, so the widget takes on the book's colours. The system drops
/// this where it draws widgets tinted or clear.
private struct WidgetBackdrop: View {
    let cover: UIImage?

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [Color(red: 0.36, green: 0.19, blue: 0.10), Color(red: 0.13, green: 0.08, blue: 0.06)],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            if let cover {
                Image(uiImage: cover)
                    .resizable()
                    .aspectRatio(contentMode: .fill)
                    .blur(radius: 28)
                    .scaleEffect(1.4)
                Color.black.opacity(0.42)
            }
        }
    }
}

private extension Image {
    /// Keeps the logo's shading, in the user's tint, where the system tints the widget.
    @ViewBuilder
    func widgetDesaturatedWhenTinted() -> some View {
        if #available(iOS 18.0, *) {
            widgetAccentedRenderingMode(.accentedDesaturated)
        } else {
            self
        }
    }

    /// Keeps a cover in its own colours where the system tints the rest of the widget.
    @ViewBuilder
    func widgetFullColor() -> some View {
        if #available(iOS 18.0, *) {
            widgetAccentedRenderingMode(.fullColor)
        } else {
            self
        }
    }
}

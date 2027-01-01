# Change Log

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Playback history in a book's menu and on its card, to look back on its listening or jump to a moment while it plays
- [Android, Desktop] Help & feedback in Settings: turn on diagnostic logs when something goes wrong, export them as a report, and start a bug report with your versions already filled in
- [iOS] A new look for iOS: Liquid Glass tabs, buttons, mini-player and player controls, swiping back from the edge, AirPlay, layouts that fit the iPhone Duo, and a glass sidebar on iPad
- [iOS] CarPlay: browse Home, series, authors, playlists, collections and downloads from the car, pick a chapter and change the speed from Now Playing
- [iOS] Download audiobooks and podcast episodes to listen offline. Downloads carry on while Campfire is in the background, pick up where they left off when interrupted, and can wait for Wi-Fi
- [iOS] Home Screen, StandBy and Lock Screen widgets showing what's playing, with play, pause and skip buttons and progress that keeps time on its own
- The build's commit next to the version in About and App updates, plus its date and message on Alpha builds; long-press to copy it for a bug report
- A library switcher in the search bar on phones, foldables and tablets: tap it to pick a library, swipe up or down on it for the next or previous one, or long-press and slide onto one
- An "All sources" option when searching for a book's cover, to search every source your server offers at once
- Covers follow each library's cover aspect ratio setting from Audiobookshelf, so a library set to standard book covers shows tall covers on Home, in the library, series, details and when choosing a new cover

### Changed

- [Android] The player on tablets opening in a window where the mini-player sits, instead of stretching up the screen
- Slimmer progress bars on covers, download status that stays readable on light covers, smaller badges in the dense library grid, and podcast episodes without a number now marked as episodes on Home

### Deprecated

### Removed

### Fixed

- [Android] Playback at speeds below 1x getting stuck flickering between playing and paused
- Long server names in the account switcher getting squeezed by the switch account button
- [Android, iOS] The keyboard capitalizing or autocorrecting the username when signing in
- The account switcher's retry connection button having no screen reader label or tooltip
- [Android, iOS] The keyboard capitalizing, autocorrecting or remembering custom headers and book info provider tokens as you type them
- [Desktop] Sign-in tokens, custom headers and Hardcover tokens are now encrypted with a key kept in your operating system's credential vault; they stay signed in through the update
- [iOS] Audiobooks not playing, freezing on books without chapters, skipping to the wrong chapter, and the queue not moving on to the next book
- [Desktop] Marking the book you're listening to as finished stopping playback instead of moving on to the next book in your queue
- The player showing stale playback state after playback stopped
- [iOS] Servers using plain HTTP with a host name failing to connect
- [iOS] Being signed out after about an hour of listening with the phone locked
- Listening progress the server hadn't received yet being lost after signing back in
- Being signed out when an access proxy or firewall in front of the server rejects a request
- [iOS] Opening the app stopping audio playing in other apps
- [iOS] Crash when a book reached its next audio file while the phone was locked
- A podcast's playback history in the player showing, jumping to, and clearing every episode's events instead of the playing episode's
- [Android] Playback history missing pauses made outside the app, such as from the notification, headphones, car or a Cast device
- [Android] Tapping the player widget on Alpha builds sometimes opening the store version of Campfire, or nothing at all
- The open source licenses screen missing libraries Campfire ships, and listing ones it no longer uses on desktop and iOS

### Other Notes & Contributions

## [1.3.0]

### Added

- [Android, iOS] Read e-books and comics (EPUB, MOBI, AZW3, FB2 and CBZ) in a full-screen reader, or download them to read offline, with your place kept in sync with Audiobookshelf
- E-book details show the format, file size, contents, edition details and the chapter you're on, and audiobooks that come with an e-book show your reading progress alongside your listening progress
- Work offline from the navigation drawer or Connection settings, until you turn it off, for a few hours, until you're back on Wi-Fi, or whenever you're on mobile data. Campfire runs from your downloads and syncs your progress when you're back online
- Downloads has a screen of its own in the navigation, grouping audiobooks, podcasts and e-books with how much space they take up. Swipe a download away to remove it, retry one that failed, or clear finished books or a show's episodes in one go
- Downloaded books and podcasts keep their cover art offline, even after the app's cache is cleared
- Connect to servers protected by Cloudflare Access with a service token
- [Android] Add a Cloudflare Access server from a setup link or by scanning its QR code
- Edit a book's details on your server, or match it against Audible, Google Books and your server's other sources to fill them in and get a new cover, when your account is allowed to. You can also rescan or delete books and podcasts from your server
- Long-press or right-click a book in any list to play or read it, download it, mark it finished, queue it, or add it to a playlist or collection
- Change the dates you started and finished a book by tapping its progress bar
- Swipe a podcast episode right to add it to the queue, or left to delete it from your server, when your account is allowed to
- [Android, Desktop] Download podcast episodes automatically as you play or queue them, and remove them once you've finished listening
- Each podcast's cover in Shows counts the episodes you haven't finished, and Shows and Latest check for new episodes every time you open them
- Download, stop or remove an episode right from Latest
- Podcast libraries have their own sort options, matching the web app, and sort by title by default
- A book's details show its position in each series it belongs to
- The library's list layout shows what you're sorting or filtering by, such as publish year, size or time left
- [Android] App updates have their own page in Settings with what's new, and Campfire checks for updates whenever you come back to it

### Changed

- Your playback queue is kept when you close the player or switch accounts, and you can open it from Playlists to reorder or remove what's next, even when nothing is playing
- What you were listening to moves to the top of Up Next when you start something else, instead of disappearing (turn off in Playback settings)
- Finishing a book or episode keeps its playback history and records when you finished it
- [Android] Books play using less battery on phones whose audio hardware can play them directly, at any speed (turn off with Low-power playback in Playback settings)
- [Android] Playback errors say what went wrong, such as a connection, sign-in or missing file problem, with an error code to include in bug reports
- The custom theme builder has been redesigned around a live preview of Campfire's screens. Start from your own books' cover colors, fine-tune any part of the app in light and dark mode, and get a one-tap fix when something becomes hard to read
- The theme picker previews each theme with your own books, and lets you edit, duplicate or delete your themes
- Colors that mean done, synced or connecting now match your theme
- Podcast episodes your server is downloading show as a banner on Shows and Latest, replacing the podcast Queue tab
- Long titles on cards wait until you stop scrolling before they scroll

### Fixed

- The app feeling sluggish while a book is playing, and lists stuttering as you scroll
- Being signed out for no reason, most often when reopening the app after a long break
- Campfire staying offline until restarted, or taking up to ten minutes to notice your server was back, after it was briefly unreachable
- Problems when signing out or switching accounts, including a crash when signing out of your only account and requests using the previous account's sign-in
- Reopening the app after your sign-in expired starting over from the welcome screen, and a crash shortly after being asked to sign in again
- Your server sign-in and custom headers being sent to other websites when loading cover art or following a redirect
- [Desktop] Books not playing, and their cover missing from Now Playing, on servers that need custom headers
- [Android] OpenID sign-in failing on servers that need custom headers
- [Android] Books that had been streaming fine failing with "Unable to play this file" until the app's cache was cleared
- [Android] Rewinding or skipping while paused not updating the time left, or being lost if the app closed before you pressed play
- [Android] Playback history missing the play when a book starts, including when moving on to the next in the queue
- Books whose download failed or was stopped playing as though they were downloaded
- Podcast libraries not loading in Home, Shows and Latest when a podcast has a blank or hand-typed release date, as RSS and OPML imports often do
- New podcast episodes no longer showing up once Audiobookshelf rescanned an episode
- Podcast episodes in a playlist failing to play until their podcast's page was opened, being skipped when downloading the playlist, or showing another episode's download status
- Shows saying podcasts have 0 episodes in the list layout, and counting podcasts as books
- Marking a book finished or not finished, or discarding its progress, not updating its library card until the library was reloaded
- A series' missing books disappearing and reappearing while one of its books plays
- A book's chapter list jumping and folding back up when you return to it
- Series numbers like 2026.10.10 being cut short or shown out of order; they now show exactly as entered
- Sorting the library by size not sorting anything
- E-books in lists showing a length of "0s" instead of their file size
- "1 hours ago" and similar wording for a single minute, hour, day, month or year
- Series cards on Home scrolling their titles with Marquee scrolling turned off
- Short titles in the playback bar showing faded edges as if they were about to scroll
- The book you're listening to losing its checkmark, or being counted twice, when selecting books to remove from a collection
- Empty space at the bottom of some screens, such as Add Podcast, while something is playing

## [1.2.1]

### Added

- [Desktop] Install and update on macOS with Homebrew: `brew install r0adkll/tap/campfire`
- Campfire doesn't try to reach a server on your home network over mobile data, and retries less and less often while your server can't be reached (Settings → Connection)
- [Android] Download on Wi-Fi only: downloads wait for Wi-Fi and pause on mobile data (Settings → Downloads)
- Edit the custom headers sent to your server, such as a reverse-proxy or access-gateway token, in Settings → Connection without signing out; live updates now send them too
- [Android] Settings → Connection shows when Android's local network permission is blocking your home server, with a shortcut to allow it
- [Android] Your settings, custom themes and campsites come back when you reinstall or move to a new phone; pick a campsite on the login screen to sign back in
- [Android] Save your password to your password manager when you sign in, and sign back in with one tap when it's needed again (Android 14 and later)
- [Android] Stay signed in when you reinstall Campfire or move to a new phone (Google Play version; turn off in Settings → Account)
- Mark a whole series as finished, or as not finished to start it over, from the menu on the series screen
- Mark a whole playlist as finished or not finished from its ⋮ menu, and see each book's series and number in the playlist

### Changed

- Listening progress recorded while your server was unreachable uploads as soon as it can be reached again, instead of waiting for your next play or pause
- Reworked the full-screen player layout so the cover art stays as large as the screen allows, with more compact transport controls on shorter screens
- Chapters, bookmarks, speed and the other player controls now open in a panel beside the player when your phone is sideways or your foldable is half-open, instead of a bottom sheet with room for barely two rows
- Chapter and book titles too long to fit in the player now scroll, fading out at the edges, instead of being cut off (turn off with Scroll long titles in Settings → Playback)
- [Android] Sign-ins and Hardcover tokens are now encrypted with a key kept in your device's keystore, replacing the deprecated encrypted storage; you stay signed in through the update
- Each account keeps its own library sorting and layout
- [Android] Slightly faster startup when signed in
- Books on the series screen show their number in the series and release year, matching the books missing from your library

### Fixed

- [Android] Skipping back being recorded in playback history with the skip-forward amount
- [Desktop] Campfire no longer contacts Google, GitHub, or Bing to check whether you're online
- Battery drain and slow screens while your server is unreachable, such as when you're away from your home network
- The player squashing into the left of the screen when a phone is turned sideways, instead of laying out with the cover beside the controls
- Books that belong to more than one series being ordered by their number in a different series
- Marking a book you've started listening to as finished not showing it as finished until Campfire restarts
- [Android] The screen shifting up and leaving a band of empty space above the keyboard when typing with a phone turned sideways
- [Android] New skip forward and back times only taking effect after restarting the app
- Adding an account for a server you're already signed in to replacing the existing account; Campfire now asks you to sign out of it first

## [1.2.0]

### Added

- [Desktop] Now Playing on macOS shows the current chapter and cover art, and media keys, AirPods taps, and Control Center controls work
- [Desktop] Plays through a built-in audio engine, so VLC no longer needs to be installed
- [Desktop] Ton of Desktop centered UI improvements
- [Desktop] Send playback to a specific audio output device instead of always following the system default (macOS and Windows)
- [Desktop] Resizable and compact mini-player that stays always on-top
- [Android] Foldable phones opened halfway on a table split the screen while something is playing: the app above the hinge, the full player below it
- Pull down on the Home, Playlists and Collections screens to refresh them

### Changed

- [Desktop] Window can no longer be resized below a phone-sized layout
- [Desktop] Playback bar is shorter and shows progress through the whole book, with chapter and bookmark markers you can hover and click
- [Desktop] Playback bar docks along the bottom of any tablet-width or wider window instead of only ultra-wide ones
- [Android, Desktop] Search results on tablet and desktop layouts close once you pick one
- [Desktop] Built-in themes render on neutral cool-grey surfaces with a bolder version of the theme's colour as the accent, instead of tinting every surface
- Download options now respect server-side permission for the user
- Improved Pull-to-refresh indicator and animation

### Fixed

- Titles removed from the server lingering in the app, including their downloads, or showing up twice after being re-added
- [Desktop] App freezing while opening a chapter, bookmark, or track, and while starting playback
- Expanded search results on wide layouts spilling past the search bar's edge instead of lining up under it
- Navigation drawer always highlighting Home instead of the section being viewed
- Item detail showing a stray download button while the item is playing or already downloading, and a mismatched play button shape while a download is in progress
- Cover art on the playing screen flickering and reloading while dragging the player up or down
- Book covers flashing a loading spinner when opening an item from home, a library, or a series
- [Android] Cast device picker opening away from button in foldable/tablet layouts
- [Android] App crashing when a Cast device appears on the network
- App crashing when a request finishes after logging out or while signing in
- [Android] Briefly going silent between chapters of single-file audiobooks encoded with xHE-AAC
- Sleep timer's Time and End of Chapter buttons having mismatched sizes when a label wraps onto two lines

### Other Notes & Contributions

- [Android] Beta builds are published to Firebase App Distribution again with every release, reaching testers without waiting on Google Play review

## [1.1.0]

### Added

- Playback settings for how often listening progress syncs to the server, with separate intervals for Wi-Fi and mobile data
- HLS streaming on Android, with a Streaming method setting (Auto, Direct play, or Prefer HLS) for smoother seeking in large single-file audiobooks
- Playback speed improvements: a per-book speed that doesn't change the global speed, and customizable quick speed options (0.5x to 3x) in Settings → Playback
- Sound equalizer on the playing screen (Android and desktop) with presets, 10-band adjustment, loudness and bass boost, and per-book profiles
- Ratings & Reviews on the book detail page from Audible and Open Library, or from a linked Hardcover account, with a source switcher per book and a Book Info page in Settings to manage sources
- Upcoming page and home shelf with a release timeline of announced books from your series, and series pages now show released books missing from your library, both checked against Audible
- Statistics page: a daily listening heatmap for the past year, plus an Activity section with listening streaks, finished counts, and daily averages
- Sleep timer fade-out duration can be set in Settings → Sleep (off to one minute), and the fade now follows a smoother logarithmic curve

### Changed

- Automatic rewind can now be set anywhere from 0s to 2m, and the ignore-pauses window now goes up to 30s
- Refreshed icons throughout the app with the updated Material Symbols style
- Statistics load instantly from a short-lived cache, with a refresh button in the top bar for the latest numbers

### Fixed

- Chromecast: audiobooks now play, devices appear reliably (including after rotating the screen), the end-of-chapter sleep timer stops at chapter boundaries, and playback no longer stops after about an hour on Audiobookshelf 2.22.0 or newer
- Listening progress and finished indicators missing from book cards on series, author, collection, and search screens
- Android Auto and the media notification now show the book title with the chapter instead of only the chapter and author
- Recent listening bar chart on the Statistics page scaling against all-time highs instead of the days shown
- Playback timing and progress showing blank after reopening the app until playback started
- App widgets breaking due to large image size
- Sleep timer countdown scrim not covering the whole cover art on the playing screen

### Other Notes & Contributions

- The cast device list offers to request local network access on Android 17+ when it may be needed to find devices

## [1.0.5]

### Other Notes & Contributions

- FOSS (F-Droid) builds are now byte-for-byte reproducible

## [1.0.4]

### Fixed

- What's New screen could occasionally ship without its changelog content

### Other Notes & Contributions

- Made the FOSS (F-Droid) build reproducible while keeping the baseline profile for startup performance

## [1.0.3]

### Fixed

- Mini player cover art no longer stays blank while a book is playing

### Other Notes & Contributions

- Releases now publish to Google Play automatically: release candidates to open testing, final versions as a staged production rollout

- `scripts/release` is now a guided interactive flow that keeps Gradle output in a log file and helps resolve blockers such as an over-limit store changelog

## [1.0.2]

### Added

- Tap the speed value in the playback speed sheet to type an exact playback speed

### Changed

- Cover art is now requested at the size it is displayed, so full-screen player and detail artwork is sharp instead of upscaled

### Fixed

- App freezing on the search empty state when system animations are disabled (e.g. the "Remove animations" accessibility setting)
- Series with decimal sequence numbers (1.1, 1.2, …) now sort in the correct order instead of jumping to the end
- Covers updated on the server now refresh in the app instead of showing the old image until the cache expires
- Download and file sizes showing two decimal places (e.g. 1.00 MB) instead of one

### Other Notes & Contributions

- Added `scripts/release` to cut releases in one step; the Release workflow now bumps `campfire.version` automatically after a release
- Alpha build release notes now describe the PR that produced the build instead of the cumulative Unreleased changelog
- Baseline profiles are generated once per release (on emulator.wtf in CI, or locally via `scripts/release`) instead of once per flavor on a hosted-runner emulator

## [1.0.1]

### Fixed

- Crash when the server is unreachable or an item was deleted while opening Settings or resuming playback
- Crash when resuming downloads on app launch on some Android 12+ devices
- Crash when opening Android Auto settings on devices without Android Auto installed
- Playback resumption from Bluetooth / media buttons killing the app when the server is offline
- Playback speeds between x.01 and x.09 displaying incorrectly (e.g. 1.03x showing as 1.3x)

### Other Notes & Contributions

- Fixed the Google Play release bundle build failing on a lint check

## [1.0.0]

### Added

- Google Play builds can now update the app in-place when a new version is available on the Play Store

### Changed

- The bluetooth next/previous settings default is now to fast-forward / rewind

### Fixed

- Books belonging to multiple series now show all of their series on the book detail screen
- App freezing completely when connecting to Android Auto
- Logging in with an account that has no library access now explains the problem instead of incorrectly reporting bad credentials

### Other Notes & Contributions

- The on-device AI theme builder is now an optional component, laying the groundwork for fully FOSS builds for F-Droid
- Added a new FOSS build variant with no Google or analytics components, in preparation for F-Droid and IzzyOnDroid distribution
- Google Cast support is now an optional component excluded from the FOSS build variant
- Release version numbers are now derived from the release tag so builds are reproducible
- Refreshed the in-app open source license list, which now accurately reflects each build variant's dependencies

## [1.0.0-rc3]

### Fixed

- Crash when the server sends large or malformed realtime sync updates, such as progress updates for accounts with a long listening history

## [1.0.0-rc2]

### Fixed

- Crash on app launch when opening the app while logged out or when your account needs to be re-authenticated

## [1.0.0-rc1]

### Added

- List/grid display toggle for the Series, Collections, and Playlists screens
- Optional overall book progress indicator with time remaining in the player, toggleable in Playback settings
- Setting to disable the wavy playback seek bar animation
- Quick-insert bar above the keyboard when typing the server address at login, with one-tap snippets for https://, http://, local network prefixes, and the default Audiobookshelf port
- Server addresses no longer require typing http(s):// — the login screen detects the right scheme automatically and fills it in
- eBook-only library items now show a format badge on their covers and their play, download, and queue actions are disabled since reading eBooks isn't supported yet
- Android Auto tabs now adapt to the active library: podcast libraries get a Shows tab for browsing every podcast and its episodes, hide the book-only Series, Authors, and Collections tabs, and the tab list refreshes live when switching libraries or changing Android Auto settings

### Changed

- Collection, series, and playlist cards now show an item-count badge in the corner of the cover
- Server addresses are now redacted from diagnostic logs and crash reports to better protect your privacy
- The tent picker on the login screen now offers the app's default themes, previews your choice live, and applies it as your app theme after signing in

### Deprecated

### Removed

- The per-server tent color: the tent picker in Account settings is gone and campsite icons now share one look — theming is handled entirely by the theme picker

### Fixed

- Offline playback of downloaded audiobooks failing when the server is unreachable
- Crash when the server sends a real-time library update containing unusual line-break characters (seen with some podcast descriptions)
- Crash on launch when more than one account on the device had listening progress for the same book
- Server addresses that resolve to a local IP through custom DNS being rejected on Android 16+ (the local network permission is now requested for them)
- Campfire logo flame flickering during the Welcome to Login screen transition
- Real-time sync socket not connecting after logging in until the app was restarted
- Podcasts in Android Auto can now be browsed into their episode list, and episode entries show the episode's title, artwork, and duration and play the correct episode instead of failing to start
- Android Auto category tabs hanging indefinitely instead of showing an empty list when the library has no playlists, series, authors, or downloads
- Android Auto browse and search lists now respect the head unit's requested page size instead of returning every item at once, fixing truncated lists in large libraries

### Other Notes & Contributions

## [0.13.1-beta]

### Added

- Auto-rewind configurable durations after paused

### Fixed

- Missing runtime permission on Android 17 when connecting to local network addresses

## [0.13.0-beta]

### Added

- **Podcasts**
  - Add new podcasts
  - Find and add new episodes
  - Server download queue
  - Latest episodes screen
- **Socket Connection**
  - Now supports the socket.io connection to the server
  - Near-immediate syncing of item, series, playlists, collection, author changes from the server or other devices
  - Improved progress syncing
  - Live podcast episode download queue / notifications
- New AI theme generator using local-only Gemini Nano via Halogen

### Changed

- Change the theme mode or open the theme picker directly from the Drawer

### Fixed

- Phone Landscape now has a friendlier UI/UX

## [0.12.0-beta]

### Added

- Playback History
- Multi-device progress synchronization
- Setting to disable marquee scrolling on library item cards
- Android Auto settings pane: toggle, reorder, and choose list/grid layout per top-level category
- 37 new theme icons (camping/nature/travel) selectable when building a custom theme

### Changed

- Already listened to chapters on items in-progress are collapsed by default
- Overhauled playback homescreen widget UI
- Theme color extraction from cover art now waits for a brief impression before dispatching, avoiding wasted work when scrolling past items
- Time remaining on collapsed bar + item detail now reflect the current playback speed of a session
- Improved home feed scrolling with mixed scrolling orientations

### Fixed

- Cast / Output device list not always showing available / current device(s)
- Fixed media progress not syncing during playback
- Fixed playback sessions dying due to token expiration
- Device information reported as 'Unknown' for sessions on the server
- Cover art not always rendering in Android Auto

### Other Notes & Contributions

## [0.11.0-beta]

### Added

- What's New / Changelog screen and widget
- Playback Queue
- Playlists
- Setting to switch next/prev actions from remotes (i.e. Bluetooth) to fast forward / rewind
- Support the [playback resumption][media3-playback-resumption] API

### Changed

- Revamped the sleep timer bottom sheet UI in the player view
- Warnings when an item has misaligned chapter information that needs to be corrected on the server
- Rewind action will jump to previous chapter with the rewind duration from the end instead of just to the start of the item
- Default playback speed options changed to 1x, 1.1x, 1.25x, 1.5x, 2x. Slider range remains 0.5x to 2x.

### Fixed

- Bottom navigation bar now transitions smoothly between shared screen transitions
- Series on the item detail page not appearing until loading them in the series screen
- App crashing on system reboot due to offline download resumption
- Mark Finished / Discard Progress would pause playback of current item
- Playback issues when chapter information is mis-aligned with the audio tracks
- Bluetooth metadata not showing the title of the book

## [0.10.0-beta] - 2026-02-01

### Added

- Paging Support! Library items, series, and authors are all now paginated for large library support
- Item progress now displays in contexts other than the Home feed

### Changed

- "Play/Continue listening" button on item details is now disabled if it is the current play session

### Fixed

- Crash when opening series detail page
- Death loop when using multiple accounts and all refresh tokens expire
- Collection book ordering not being consistent with web/server
- Fast Forward / Rewind not working on Android Auto
- Collections not being editable if you were a "root" user
- Playback view now maintains expansion state on configuration changes

## [0.9.0-beta] - 2026-01-19

### Added

- OIDC Authentication
- Offline downloads accessible from side drawer
- Denser grid option for the Library screen

### Changed

- Switched underlying authentication to use bearer auth for improved security.
- Streaming / Image requests now use HTTP headers for authorization.
- Moved palette picker on item detail from cover image to top bar
- Improved navigation shared element animations

### Fixed

- Analytics consent screen no longer re-appears after accepting it
- Predictive back navigation causing screens to infinitely load
- Analytics consent screen re-appearing after accepting it
- Search overlay popping up when adding bookmarks
- Bug where home feed would be empty when using multiple accounts/libraries
- Library filter(s) now persist between screens and configuration changes

## [0.8.0-beta] - 2025-12-16

### Added

- New dynamic content theming based on an item's thumbnail.
- Ability to change the seed color for per-item theming
- Settings to enable/disable dynamic content based theming

### Changed

- Material 3 Expressive UI overhaul
- Rewrote item detail screen for performance
- Item detail screen UI polishing.
- Moved 'tent' choice/theming to 'Appearance' settings tab
- Moved 'Collections' to the left-drawer from bottom nav bar
- Editing collections now only shows for server admins

### Removed

- Top bar library switcher. This is now located only in the left-hand drawer.

### Fixed

- Incorrect stat % trend rendering when negative from the previous week
- Series not always appearing on item details.
- Inconsistent series book ordering
- Series disk cache getting deleted when leaving series screen
- Crash due to null 'duration' value in MediaProgress
- Crash due to float 'time' in Bookmark responses
- Crash due to missing or misaligned chapters during playback / ui
- Crash due to no user stat information
- Home feed not syncing / displaying correctly

## [0.7.2-beta] - 2025-11-06

### Fixed

- Fixed metadata parsing bug causing some items and collections to not load in the UI

## [0.7.1-beta] - 2025-11-06

### Fixed

- Gracefully handle Cast/PlayService integrations on devices that don't have Google/Play Services

## [0.7.0-beta] - 2025-11-06

### Added

- Support for Google Cast
- Manage offline downloads in settings screen

### Changed

- Refactored how the Home screen observes its data
- Release notes display in in-app update card
- In-app update now shows progress
- "Mark as (Not) Finished" is always visible

### Fixed

- Opening/Closing foldables no properly manages detail screens.
- Screen jank when app widget is present and playing a book
- How the homescreen loads its data leading to blank / flickering items

## [0.6.2-beta] - 2025-10-31

### Fixed

- Fixed model parsing in Home feed and collection views
- Fixed crashing when pressing system back button

## [0.6.1-beta] - 2025-10-30

### Fixed

- Fixed issue with how data was being parsed on the home feed

## [0.6.0-beta] - 2025-10-30

### Added

- Usage analytics via MixPanel (Android Only)
- Reporting consent screen to opt-out of developer and usage reporting
- More debugging to help diagnose infinite loading screens

### Changed

- Disabled Firebase in debug builds
- Capitalize "Chapter" in all "End of Chapter" text

### Fixed

- Improved UI performance during playback
- Playback speed now displays down to the hundredth place
- Improved sleep timer display of long chapters
- Chapter time in the playback UI scales with playback speed
- Series books are now more consistently sorted in the correct order
- Issue where Play/Pause would become disabled when session is loaded
- In-app updating via Firebase App Distribution for beta and alpha builds

### Other Notes & Contributions

- Reached database stability. From this release onwards re-installs won't be required.

## [0.5.0-alpha] - 2025-10-12

### Added

- Library item filtering
- Save playback speed across listening sessions
- Toggle between time in book and chapter length in Now Playing chapter list
- Item detail author/narrator now clickable
- Shared animation transitions throughout entire app
- Current library picker added to drawer screen

### Changed

- Item Detail UI Adjusted to be more streamlined for downloads
- Improved empty and default states in Author UI
- Author placeholder image is now gender neutral

### Fixed

- Navigating from search for Narrators, Genres, and Tags now works
- Logging out & Changing accounts
- Status bar now respects app theme

## [0.4.0-alpha] - 2025-07-07

### Added

- Android Auto Support
- Toggle on item detail to switch between time in book, and chapter length

### Changed

- When playback speed is not 1x, display the actual speed in the actions bar
- Dynamic timer icon when timer is enabled in playback UI
- Time remaining in the playback UI now adjusts based on playback speed
- Improved the homescreen widget appearance and actions
- Widget can now expand vertically showing the list of chapters for the current item.

### Fixed

- HTML is now rendered properly on the item detail page description
- Fixed sleep timer fading-to-pause when set as "End of Chapter"
- Fixed how PlayMethod not reporting offline play correctly

## [0.3.0-alpha] - 2025-07-02

### Added

- Library switcher UI for changing your selected library.
- Offline status indicators on all surfaces that show library items.
- Android home screen widget to control playback

### Fixed

- Fix issue with non-ssl traffic for self-hosted servers not behind https

## [0.2.1-alpha] - 2025-06-22

### Added

- Download confirmation dialog
- Download settings panel
- Android permissions check for download notification
-
### Fixed

- Fixed [#237](https://github.com/r0adkll/Campfire/issues/237) whens syncing media progress after login

## [0.2.0-alpha] - 2025-06-21

### Added

- Ability to add books to collections, or create new collections
- Ability to remove books from collections, and delete collections
- Offline download support for Android

### Fixed

- Loading indicators not showing on series/collections screens for initial load
- Crash on the 'Statistics' page when previous week didn't have any data

## [0.1.0-alpha] - 2025-06-15

### Added

- Initial Alpha Release.

[1.3.0]: https://github.com/r0adkll/Campfire/compare/1.2.1...1.3.0
[1.2.1]: https://github.com/r0adkll/Campfire/compare/1.2.0...1.2.1
[1.2.0]: https://github.com/r0adkll/Campfire/compare/1.1.0...1.2.0
[1.1.0]: https://github.com/r0adkll/Campfire/compare/1.0.5...1.1.0
[1.0.5]: https://github.com/r0adkll/Campfire/compare/1.0.4...1.0.5
[1.0.4]: https://github.com/r0adkll/Campfire/compare/1.0.3...1.0.4
[1.0.3]: https://github.com/r0adkll/Campfire/compare/1.0.2...1.0.3
[1.0.2]: https://github.com/r0adkll/Campfire/compare/1.0.1...1.0.2
[1.0.1]: https://github.com/r0adkll/Campfire/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/r0adkll/Campfire/compare/v1.0.0-rc3...v1.0.0
[1.0.0-rc3]: https://github.com/r0adkll/Campfire/compare/v1.0.0-rc2...v1.0.0-rc3
[1.0.0-rc2]: https://github.com/r0adkll/Campfire/compare/v1.0.0-rc1...v1.0.0-rc2
[1.0.0-rc1]: https://github.com/r0adkll/Campfire/compare/v0.13.1-beta...v1.0.0-rc1
[0.13.1-beta]: https://github.com/r0adkll/Campfire/compare/v0.12.0-beta...v0.13.1-beta
[0.13.0-beta]: https://github.com/r0adkll/Campfire/compare/v0.12.0-beta...v0.13.0-beta
[0.12.0-beta]: https://github.com/r0adkll/Campfire/compare/v0.11.0-beta...v0.12.0-beta
[0.11.0-beta]: https://github.com/r0adkll/Campfire/compare/v0.10.0-beta...v0.11.0-beta
[0.10.0-beta]: https://github.com/r0adkll/Campfire/compare/v0.9.0-beta...v0.10.0-beta
[0.9.0-beta]: https://github.com/r0adkll/Campfire/compare/v0.8.0-beta...v0.9.0-beta
[0.8.0-beta]: https://github.com/r0adkll/Campfire/compare/v0.7.2-beta...v0.8.0-beta
[0.7.2-beta]: https://github.com/r0adkll/Campfire/compare/v0.7.1-beta...v0.7.2-beta
[0.7.1-beta]: https://github.com/r0adkll/Campfire/compare/v0.7.0-beta...v0.7.1-beta
[0.7.0-beta]: https://github.com/r0adkll/Campfire/compare/v0.6.2-beta...v0.7.0-beta
[0.6.2-beta]: https://github.com/r0adkll/Campfire/compare/v0.6.1-beta...v0.6.2-beta
[0.6.1-beta]: https://github.com/r0adkll/Campfire/compare/v0.6.0-alpha...v0.6.1-beta
[0.6.0-beta]: https://github.com/r0adkll/Campfire/compare/v0.5.0-alpha...v0.6.0-beta
[0.5.0-alpha]: https://github.com/r0adkll/Campfire/compare/v0.4.0-alpha...v0.5.0-alpha
[0.4.0-alpha]: https://github.com/r0adkll/Campfire/compare/v0.3.0-alpha...v0.4.0-alpha
[0.3.0-alpha]: https://github.com/r0adkll/Campfire/compare/v0.2.1-alpha...v0.3.0-alpha
[0.2.1-alpha]: https://github.com/r0adkll/Campfire/compare/v0.1.0-alpha...v0.2.1-alpha
[0.2.0-alpha]: https://github.com/r0adkll/Campfire/compare/v0.1.0-alpha...v0.2.0-alpha
[0.1.0-alpha]: https://github.com/r0adkll/Campfire/releases/tag/v0.1.0

[media3-playback-resumption]: https://developer.android.com/media/media3/session/background-playback?utm_source=android-studio-app&utm_medium=app#resumption

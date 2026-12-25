# iOS port: progress

Read this at the start of every session. Update it at the end of every task.
Keep it short: when a task is done, move it and its full notes to `docs/ios-history.md` and leave one line in the Log here (under 200 characters). Keep only the last 10 log lines, and replace lines in Current state rather than adding to them.

## Current state

- Phase: 10 (audit, branch `audit`): 10.0 done (`docs/audit.md`), 10.1 done (crash hook), 10.2a done (memory: Skia GPU cache + Coil covers), 10.3 dropped (exports already redact), 10.2b1 done (Coil 64 MB cap), 10.2b2 done (on the iPhone: cap works, targets not met; 10.2b3 proposed), 10.2b3, 10.2c, 10.4–10.9 proposed. 0–5 done; 7 (audio engine, branch `audio-engine`) done (7.13 skipped); 7.15c made Advanced the default. `audio-engine` fast-forwarded into `ios-port` and pushed (2026-12-23). 6 (native look) abandoned. 8 (import, backup, restore; branch `import-backup`) designed (`docs/import-backup.md`); 8.1 pickers, 8.2 zip, 8.3 Spotify import, 8.4 backup, 8.5a restore check-and-stage, 8.5b restore apply-at-launch, 8.6 old/bad backups end to end and 8.7 Android round trip (emulator ↔ simulator) 8.8 swipe-back check and 8.9 on the iPhone (Release, by hand) done: phase 8 done and in `ios-port`. 9 (polish, branch `ios-polish`): 9.1–9.5 done (9.4b/9.4c confirmed by the user on the iPhone): phase 9 done, in `ios-port` and pushed; Release .ipa `Limusic-v9.ipa`, tag `stable-7` (53970d90).
- Advanced engine: plays downloads, cache and streams (HLS/live through `StreamDeck`), with gapless, EQ/AutoEq, speed and pitch, crossfade and normalization. Chosen in Settings > Playback > Audio engine (next launch) or by `LIMUSIC_ENGINE`. Advanced is the default since 7.15c (no stored value means Advanced); Standard stays selectable, and two failed starts in a row go back to it.
- Targets on the iPhone (Release): P1–P5 and P7–P9 met; numbers in `docs/audio-engine.md` (Measurements). P6 (start delay) on the finished engine: audit 10.0, `docs/audit.md`.
- Not yet checked on the iPhone on Advanced: a live broadcast, wired headphones out, a call in 7.15b (one worked in 7.6b).
- Android build: passes (assembleDebug, 2026-12-24, after the upstream 1.2.0 sync)
- iOS build: the full app runs on the iPhone (15 Pro Max; UDID in `iosApp/local.env`): browse, search, sign-in, playback with background audio and lock screen, lyrics (romanized), share, downloads and offline play, app icon; unsigned Release .ipa via `scripts/build-ipa.sh`. Full detail at the end of phase 5: `docs/ios-history.md`.
- In progress: none.

## Next up

Phase 10's tasks are all proposed (`docs/audit.md`): the user picks which to do. Suggested order: 10.2c (experiment: the GPU share is now the larger one), 10.2b3, 10.4.

## Tasks

Each task should fit in one session. If one turns out bigger, split it here before starting.

Phases 0–5 (iOS targets, launch, streams, playback, the rest) done 2026-12-16; the task list with each task's notes and measurements is in `docs/ios-history.md`.

### Phase 7: audio engine (branch `audio-engine`)
Design: `docs/audio-engine.md` (approach A, AVAudioEngine on local files filled fragment by fragment). Rules for every task: `AvPlayerAdapter` is not edited; Standard stayed the default until 7.15c; shared code only as listed in the design's table; Android unchanged. Checks for every task that touches code: `:data` (and `:composeApp` if touched) `compileKotlinIosSimulatorArm64`, `:androidApp:assembleDebug`, host tests of touched modules (composeApp 75/76 expected, AppearanceTest pre-existing), plus the task's own "done when".

7.1–7.12 and 7.14 (a–e) are done; each task's notes are in `docs/ios-history.md`.

- 7.13 Skip silence: skipped for now (decided 2026-12-18); the row stays hidden on iOS. If it comes back: pre-scan per fragment, schedule around silences of ≥ 2 s below −60 dBFS, 20 ms edge ramps (design, Skip silence).
- 7.15 Full test and decision, split 2026-12-23 (it needs a day of use):
  - [x] 7.15a Release on the iPhone and the checklist: `scripts/build-ipa.sh` builds (31 MB .ipa); the same Release signed for the device (4.9 method, profile to 2026-12-29) installed over the app with devicectl, data kept, launches. Not via SideStore: its re-signed copy is a separate app with an empty library. The stored engine is Standard (7.14d's last run). Checklist: `docs/audio-engine.md`, Final check (7.15).
  - [x] 7.15b The checklist by hand (needs the user at the phone): Settings > Playback > Audio engine > Advanced, relaunch from the home screen (app.log `audio engine: advanced`, no `(env)`), then the 14 lines of Final check (7.15) and a day of normal use; then app.log off the phone and the grep listed there. Log each line's result in the history; fix here what misses, or split.
    Done when: the user confirms the list, app.log shows no revert to Standard and no `Uncaught`.
    **Done 2026-12-23:** the user confirmed lines 1–5, 7–12 (one ~22 min session counted as the day of use, at their choice); skipped a call, wired headphones and a live broadcast. app.log: no revert, no `Uncaught`, no `E/`, no dry. Per-line results in `docs/ios-history.md`.
  - [x] 7.15c Decision with the user: does Advanced become the default (Standard stays selectable either way)? If yes, flip the default (one line in `AudioEngineChoice`, its doc comment, and "Standard is still the default" in Current state), update Known issues, run the checks.
    Done when: decision logged; if yes, the default flipped and the checks pass.
    **Done 2026-12-23:** yes (user). `storedAdvanced()` is `!= standard`; a stored choice is kept. Checks pass.

### Phase 8: playlist import, backup and restore (branch `import-backup`)
Design: `docs/import-backup.md`. Decided 2026-12-23 (user): iOS backups don't include downloaded audio; Back up picks a folder first; a restore is staged, applied at the next launch, with a Close Limusic button. Rules for every task: iOS code in iosMain; shared code only as in the design's table (§7); Android unchanged; Info.plist keys as `INFOPLIST_KEY_*` in `iosApp/project.yml` where Xcode has one, else in `iosApp/Info.plist`; no crash on cancel; each failure has its own message. Checks for every task that touches code: `:data` and `:composeApp` `compileKotlinIosSimulatorArm64`, `:androidApp:assembleDebug`, host tests of touched modules (composeApp 75/76 expected, AppearanceTest pre-existing), `:data:iosSimulatorArm64Test` when data iosMain changes, plus the task's own "done when".

- [x] 8.1 Pickers (design §2): open, folder and save pickers; `Caches/picked/` copies; Download location hidden on iOS; Documents shown in Files. **Done 2026-12-23**; notes in `docs/ios-history.md` (Phase 8).
- [x] 8.2 Zip on iOS (§3): `unzipEntries` via okio `openZip`; `ZipWriter`. **Done 2026-12-23**; notes in `docs/ios-history.md` (Phase 8).
- [x] 8.3 Spotify import on iOS (§6): gate removed, `isIoError`, DataStore's IOException found; on-phone import bug fixed (Android too). **Done 2026-12-23**; notes in `docs/ios-history.md` (Phase 8).
- [x] 8.4 Backup on iOS (§4): `IosBackup` (`VACUUM INTO`, DataStore file, `ZipWriter`, coordinated write, free space); "Back up downloads" hidden on iOS; failure alerts. **Done 2026-12-23**; notes in `docs/ios-history.md` (Phase 8).
- [x] 8.5a Restore, check and stage (§5 phase A): `IosRestore.stage` (zip, size, integrity, version, identity hash, dry-run migration, settings), confirmation, pre-restore copy, `pending.json`, Close Limusic. **Done 2026-12-23**; notes in `docs/ios-history.md` (Phase 8).
- [x] 8.5b Restore, apply at launch (§5 phase B): `RestoreAtLaunch` swap before Koin, `applied.json` + `rollback/`, confirmation after Koin, crash rollback, "Restore finished" / "Restore undone". **Done 2026-12-24**; notes in `docs/ios-history.md` (Phase 8).

- [x] 8.6 Older versions and bad files end to end: schema-30 fixture migrated and applied, damaged and newer refused through Settings > Restore, web view after another account's backup. **Done 2026-12-24**; notes in `docs/ios-history.md` (Phase 8).
- [x] 8.7 Android round trip: Android debug-app backup (made-up library, signed out) restored in the simulator, iOS backup restored on Android; rows and typed settings match both ways; fixture `limusic-android.backup`. **Done 2026-12-24**; notes in `docs/ios-history.md` (Phase 8).
- [x] 8.8 Swipe-back check: edge swipe is Compose's back gesture and pops the NavHost; `PlatformBackHandler` callers still no-op (search panel skipped); UI test `BackGestureUITests`. **Done 2026-12-24**; notes in `docs/ios-history.md` (Phase 8).
- [x] 8.9 On the iPhone by hand: back up, change, restore (pre-restore copy), Android backup restored, Spotify export and link, pickers cancelled; app.log has the `restore:` lines, no `Uncaught`. **Done 2026-12-24**; notes in `docs/ios-history.md` (Phase 8).

### Phase 9: polish (branch `ios-polish`)
Asked 2026-12-24 (user): small iOS-only fixes; Android unchanged. Checks as phase 8, plus `BackGestureUITests` and `WalkthroughUITests/testHapticsAndUpdaterRows`.

- [x] 9.1 Swipe-back in-screen states: `PlatformBackHandler` on iOS = Compose's common `BackHandler`; the edge swipe closes the search panel, selection, the in-list searches and the player's lyrics/queue view before popping. `BackGestureUITests` updated (panel closes then Home; lyrics → player). **Done 2026-12-24.**
- [x] 9.2 Spotify import hint: iOS shows `spotify_import_keep_browsing_hint_ios` (keep Limusic open) instead of the background-service/notification text. **Done 2026-12-24.**
- [x] 9.3 In-app updater rows hidden in Settings on iOS (`inAppUpdatesSupported`); What's new stays. **Done 2026-12-24.**
- 9.4 Haptics, split 2026-12-24 (the feel needs the phone):
  - [x] 9.4a `expect object PlayerHaptics` (iOS: light impact for play/pause/next/previous, selection tick on seek grab and on release if moved, generators made once and prepared; Android no-op), hooked in the full player's shared actions (Classic, M3 Expressive, Immersive) and the mini player; Settings > Appearance > Player "Haptic feedback" (iOS only, on by default, DataStore `haptic_feedback`); read once at launch, so nothing runs while playing locked. **Done 2026-12-24.**
  - [x] 9.4b By hand on the iPhone (Debug build): with Haptic feedback on, each of play/pause, next, previous gives one light tap in Classic, M3 Expressive and Immersive (Settings > Appearance > Player style), and the mini player's play/pause and next too; grabbing the seek bar ticks once, dragging is silent, letting go elsewhere ticks once, a tap on the bar ticks once; with the switch off nothing is felt (also after a relaunch); with iOS Settings > Sounds & Haptics > System Haptics off nothing is felt. Then say whether a tick while dragging (e.g. every 10 s of the song) would feel better.
    Done when: the user confirms each line (or asks for changes).
    **Done 2026-12-24:** the user confirmed the buttons, seek grab/release and both offs (lines 1–3), and chose a tick while dragging every 10 s of the song (9.4c).
  - [x] 9.4c Drag ticks: while the seek bar is dragged, one selection tick each time a new 10 s stretch of the song is reached (`SEEK_TICK_MS` in NowPlayingScreen; none when the length is unknown); grab and release ticks unchanged. Checks pass; Debug build installed. **Done in code 2026-12-24.**
  - [x] 9.4c by hand: drag slowly and quickly across a normal song and a long one (an hour-long mix), all three styles. Say if it feels right, too dense on long tracks, or should be another step.
    Done when: the user confirms or picks another step.
    **Done 2026-12-24:** the user says the drag ticks feel right; 10 s kept.
- [x] 9.5 Portrait only: `INFOPLIST_KEY_UISupportedInterfaceOrientations: UIInterfaceOrientationPortrait` in project.yml (honoured; the built Info.plist lists only Portrait); nothing on iOS rotates by itself; note in `docs/ios-notes.md`. **Done 2026-12-24.**

### Phase 10: audit (branch `audit`)
Audit 10.0 done 2026-12-25 (docs only): findings, measurements and evidence in `docs/audit.md`. Every task below is **proposed**: the user picks which to do; an unpicked one is marked dropped. Checks for any task that touches code: the module's `compileKotlinIosSimulatorArm64`, `:androidApp:assembleDebug`, host tests of touched modules, and the Player, Queue, Engine session and Engine gapless self-tests on the simulator.

- [x] 10.0 Audit (docs only): `docs/audit.md`, stale notes corrected. **Done 2026-12-25.**
- [x] 10.1 Uncaught Kotlin exceptions in app.log and error.log (composeApp iosMain `CrashLog.kt`, `LIMUSIC_SELFTEST_CRASH=1|block`). **Done 2026-12-25**; notes in `docs/ios-history.md` (Phase 10).
- [x] 10.2a Memory diagnosis on the iPhone (Release, user at the phone). **Done 2026-12-25**: Skia's GPU cache (Compose never trims it, 256 MB budget: 248 MB after 60 s of covers) + decoded covers in Coil's memory cache (~100 MB malloc, 144 KiB each) + K/N heap +62; locked creep ~1 MB/min with no single owner (QuickJS start-up 17 MB one-time). Results in `docs/audit.md` (section 2), notes in `docs/ios-history.md` (Phase 10).
- 10.2b Coil memory cap (iOS only), split 2026-12-25 (the numbers need the phone):
  - [x] 10.2b1 composeApp iosMain `ImageMemory.kt`: `installImageLoader()` in `startLimusic` sets Coil's singleton with a 64 MB `MemoryCache` (disk cache and Ktor fetcher stay Coil's defaults), cleared on a memory warning and on entering the background (`I/ImageMemory: <reason>: cleared N KiB` in app.log). Checks pass; simulator background clear seen (15.6 MB). **Done in code 2026-12-25.**
  - [x] 10.2b2 On the iPhone (Release, the user at the phone), the 10.2a protocol (`scripts/vm-by-type.py`). **Done 2026-12-25, partly met**: footprint 246 → 506 → 554 → 526 MB, Malloc Small at C 104 (target ≤ ~60, wrong for a 64 MB cap: a full cache is 64 on top of start-up's 25); app.log `background: cleared 65072 KiB`, Malloc Small 104 → 70 after locking; no covers reloaded. Not mapped (GPU) 270 at C. Results in `docs/audit.md` (10.2b2 result), notes in `docs/ios-history.md` (Phase 10).
  - [ ] 10.2b3 **proposed** (iOS only, composeApp iosMain `ImageMemory.kt`) After the background clear, call `malloc_zone_pressure_relief(null, 0)` so freed pages go back at once; optionally the cap to 32 MB.
    Done when: on the iPhone (10.2a protocol) Malloc Small after locking is ≤ ~40 MB (from 70), covers don't visibly reload, and the self-tests pass; with 32 MB, Malloc Small at C ≤ ~75.
- [ ] 10.2c **proposed** (experiment) Skia GPU cache (iOS only): reach Compose's `DirectContext` (private in `SurfaceMetalRedrawer`) to set `setResourceCacheLimit` (~96 MB) and `purgeUnlockedResources` on a memory warning and on entering the background. Only through Compose internals, so fragile across updates; else drop it and leave it to Suggest upstream 14.
  Done when: `scripts/metal-by-source.py` on a `--launch` Game Memory scroll stays ≤ ~150 MB Metal (from 290), the not-mapped share drops after locking, scrolling stays smooth, and the self-tests pass; or dropped with the reason.
- [x] 10.3 **dropped 2026-12-25** (no code changed): the problem isn't real. Both ways a log leaves the device, Export (`exportLog`) and Report a bug (`bugReportText`) in composeApp `AppLogFiles.kt`, already pass through `redactSecrets`, which strips every URL's query string, every `sig`/`pot`/`signature` value and every IPv4 (covered by `BugReportTextTest`). Run over the 82 saved app.log copies, its query rule leaves 0 of the 45 lines with `sig=`/`pot=`. The raw files sit in app-private storage (iOS Application Support, which Files doesn't show; Android `filesDir`), so only `devicectl` or Xcode can read them. A redaction in `LogLineFormatter` would also have missed the stack trace, which Kermit's `RollingFileLogWriter.bufferLog` appends after the formatter runs. What's left is 10.9.
- [ ] 10.9 **proposed** (low value; take or leave) The App log screen's copy-one-line button copies the line unredacted (`AppLogScreen.kt` `copyToClipboard("App log", line.render())`): wrap it in `redactSecrets`. Shared composeApp, one line.
  Done when: a copied stream-error line has `?[redacted]` in place of its query, and the composeApp host tests are as before.
- [ ] 10.4 **proposed** Lock-screen artwork offline: `NowPlayingCenter.loadArtwork` reads Coil's disk cache first, then fetches (both engines).
  Done when: in Airplane mode a downloaded song shows its cover on the lock screen, and `NowPlayingSelfTest` passes.
- [ ] 10.5 **proposed** (take or leave) Strip the Release binary: `DEPLOYMENT_POSTPROCESSING: YES` for Release in project.yml; `build-ipa.sh` keeps the dSYM next to the .ipa.
  Done when: the binary is ~85 MB (from 123), the stripped Release launches and the self-tests pass, and a forced crash's `.ips` symbolicates with `atos` against the saved dSYM.
- [ ] 10.6 **proposed** `build-ipa.sh` deletes only what it writes (`Payload/`, its .ipa), not the whole `build/ipa` folder (it deleted `Limusic-v9.ipa` in 10.0; rebuild from tag `stable-7` if wanted).
  Done when: a file left in `iosApp/build/ipa/` survives a run.
- [ ] 10.7 **proposed** (low value) iOS `isConnectFailure`: true for a `DarwinHttpRequestException` with NSURLError −1009, −1003 or −1004.
  Done when: an iosTest gets true for those codes and false for −1001 and −1005, and a comment posted in Airplane mode shows the "failed" toast.
- [ ] 10.8 **proposed** (experiment) Time one K/N Release link with `kotlin.native.binary.smallBinary=true` against the 2076 s of 10.0, and compare the binary size.
  Done when: both numbers are in audit.md; kept only if both are better and the self-tests pass, else dropped.

### Out of scope for now
CarPlay, home-screen widget, Cast/AirPlay, QR scanner, in-app updater. (Equalizer, crossfade and pitch: phase 7.)
- Native iOS look (SwiftUI tab bar, Liquid Glass): tried as phase 6 and abandoned on 2026-12-17; don't propose it again unless I ask.

## Notes and decisions

Phase 7 decisions (2026-12-18): under the Standard engine the EQ, crossfade and pitch rows are hidden on iOS (they do nothing there; playback unchanged), done in 7.5. Skip silence on iOS (7.13) is skipped for now.

In `docs/ios-notes.md` (how each part works, build/test/self-test commands) and `docs/ios-history.md` (phases 0–5, 7.1–7.14). Personal identifiers (device UDID, Team ID, LiveContainer id) are in the gitignored `iosApp/local.env` and `iosApp/Local.xcconfig`; see the top of that file.

## Known issues

- `Connectivity` on iOS (5.4c1) comes from NWPathMonitor: "validated" is just a satisfied path (no captive-portal check like Android's), and the network id is a hash of the path's interfaces and gateways. Nothing drops Ktor's idle connections on a network change (Android's `dropIdleConnections`), and nothing needs to: NSURLSession follows the path change itself. Audit 10.0 (2026-12-25, Release on the iPhone): Wi-Fi on and off mid-song with two skips each, starts 1.0–4.9 s, no `-1005` or timeout.
- AVFoundation reports twice the real duration for googlevideo itag 140 (item and audio track both say 426 s for a 213 s song; 3.3/4.1). `AvPlayerAdapter` takes the length from the URL's `dur` parameter and ends the item when the position reaches it ("reached dur" in app.log); AV's own end notification is the fallback for URLs without `dur`. Checked by ear on the iPhone (4.5b): seeks land where YouTube's do and songs play to their real end.
- Advanced engine (7.4b): a live broadcast on the StreamDeck is untested: no live id at hand resolved (jfKfPfyJRdk is refused by every client, "live stream recording is not available"); only a forced HLS playlist was played. The StreamDeck plays at the set speed but ignores pitch (AVPlayer can't transpose, as on Standard; 7.10a).
- Advanced effect chain (7.14a): a bypassed AVAudioUnitTimePitch still delays the sound by its latency (85 ms) and still renders (~0.6–1.15 s/min on the iPhone, 7.10b), so now the EQ, time-pitch and limiter are in the chain only while they have work. A unit goes in at once, live: for the time-pitch unit that is one gap of its latency (~85 ms) when speed or pitch first leaves 1×/0 mid-song (not yet heard on the iPhone: 7.14c); the EQ has no latency. A unit with nothing left to do stays in, bypassed, until nothing sounds (the next seek, song load, pause long enough for the engine to idle, or engine stop), so going back to 1× mid-song keeps the 85 ms until then. The heard latency is read again on every chain change. The per-deck gain units (bypassed at 0 dB) stay in the chain; their cost is for 7.14b. AVAudioEngine pitfall: disconnecting a unit's output after a new link has taken its bus cuts the new link (silence, then "player did not see an IO cycle" on the next `play()`), so `connectChain` disconnects the units going out first.
- Advanced speed/pitch (7.10a): the handler sends the stored speed and pitch again on every DataStore write (any key, e.g. a seek's saved position), so `player.playbackParameters` set by hand doesn't hold; set them through `DataStoreManager` (as the speed sheet and ENGINE_FX do). A speed change moves the heard position back by up to ~150 ms once (the unit's latency × rate joins the correction).
- Advanced engine (7.4a, checked on the iPhone in 7.14c): on cellular the fetch runs 15–20× real time (whole song in 10–15 s), so plain playback never ran dry. A seek past the fetched part waits (silent) until the sequential fetch gets there; there's no jump-ahead fetch. Logged as `deck: dry at …` / `resumed after N ms dry` (7.14e1): 1383 ms on the iPhone in 7.14e3 (drag to 152 s with 130 s on disk), up to ~7 s estimated in 7.14c. By ear the user couldn't tell.
- Advanced engine (7.6a/7.6b): on the iPhone, interruptions (alarm, Siri, call) and a real configuration change (call: A2DP 48 kHz → HFP 24 kHz → back) worked; a media services reset and wired headphones out are still only simulated. Speaker ↔ AirPods switches post no configuration change (both 48 kHz): the engine follows the route and plays on. After a call the engine started once at the call's 24 kHz and reconnected to 48 kHz 0.2 s later (a brief stretch at the lower rate, not heard). After a route change playback resumes 250 ms later and the player reads paused meanwhile. After an interruption the position may go back by up to 250 ms (the poll's last heard frame, when iOS stopped the engine first).
- Advanced crossfade (7.11a): a fade needs the current song all on disk and the next one's head open before it is due (as gapless); otherwise (slow cellular, a skip into the last seconds) the song ends and the next loads as usual, no fade. A seek into the last 0.3 s gives no fade either. The second deck, made at the first fade, stays attached to the mix with a stopped node; no measurable CPU (7.14c: 6.81 s/min before a fade, 6.69/6.56 after, locked speaker). The ramp is stepped on main (50 ms, as Android); the fade's start is on the sample, its end comes when the old deck plays its last frame (the ramp's last step may be cut by a few %).
- Advanced normalization (7.12): AUPeakLimiter allows a decay of at most 60 ms (Android's release is 100 ms) and its attack is 1 ms, not instant; offline it held a −1 dBFS sine lifted 6 dB at 0.87 peak (−1.2 dBFS), so a lifted loud song sits a little under Android's level at its peaks. On a gapless join the gain changes when the join is heard (`.dataPlayedBack` on main), so the next song's first few ms play at the previous song's gain, a step (Android steps at the item boundary too). A song with no format row (never resolved here) plays at 0 dB, as on Android. The limiter's own latency, when on, is counted through the node's `outputPresentationLatency`. Heard on the iPhone in 7.15b: levels close, no pumping (user).
- Advanced default (7.15c): a phone that stored `standard` (picked it, or the canary reverted) stays on Standard; only an unset choice gets Advanced. Live broadcast, wired headphones out and a call in 7.15b are still unchecked on Advanced. P6 on the finished engine was measured in the audit (10.0): median 737 ms on Wi-Fi, 1224 ms on cellular (Standard 1198 / 3684).
- Lock screen info lags the player by up to 250 ms (its poll) after a track change.
- Lock screen artwork is missing offline (7.15b): `NowPlayingCenter.loadArtwork` fetches the thumbnail URL with NSURLSession, not from the saved cover in Coil's cache; both engines. It retries on the next update once online. Proposed fix: 10.4.
- `AvPlayerAdapter` ignores pitch (only speed via `defaultRate`), crossfade, skip silence and EQ, so under Standard `audioFeatures()` hides the EQ and crossfade rows in Settings and the pitch row of the speed sheet (7.5); `audioSessionId` is unset; no video.
- Audio rows on iOS (7.5): `audioFeatures()` shows the EQ row (7.9a), the pitch row (7.10a) the crossfade rows (7.11a) and Normalize volume (7.12, in the iOS Audio group under the engine row) on Advanced; Standard hides all four. The launch canary counts a run that started the engine and was closed before the first buffer rendered as a failed start (two in a row revert to Standard).

- Pickers on iOS (8.1): a picked folder is kept for this run only (no bookmark): after a relaunch, Back up asks for the folder again (by design). In XCUITest a tap on a folder cell in the picker does nothing; `PickerUITests` finds the file with the picker's Search.

- In-app updater: `inAppUpdatesSupported` (composeApp expect/AppUpdate.kt) is false on iOS, so `Updater.findUpdate` returns null: no banner, and the update rows are hidden in Settings (9.3; What's new stays).

- `createBrotliEncoder()` is now nullable; iOS returns null, so `brotli()` (called by Ytmusic and AppleMusicApi) registers nothing there and requests ask for gzip/deflate only.

- `Extractor` on iOS (core/service/kotlinYtmusicScraper/src/iosMain/.../extractor/Extractor.ios.kt): `cipher` is the shared FaradayCipherEngine on a 32 MB-stack NSThread (`LargeStackThreadDispatcher`; player id saved in Caches/player_id.txt). `logIn` no-op (no PipePipe on iOS), `liveHlsUrl` null (no PipePipe/BravePipe; live HLS still comes from the /player response). QuickJS on iOS reaches ~770 JS frames before its 8 MB guard raises a clean "stack overflow" (on a default 512 KB thread it dies with SIGBUS); that is deep enough: in 3.3 the real n-transform ran and googlevideo served the WEB_REMIX URL. `isConnectFailure` on iOS always returns false (Ytmusic.ios.kt), so an offline comment write shows "unconfirmed" instead of failed (proposed fix: 10.7).

- PoTokens on iOS (iosMain `WebPoTokenMinter.ios.kt`, a copy of the Android minter with WKWebView + Ktor plumbing; keep the two in step). In the simulator every bootstrap's integrity token is 65-66 bytes, just over the 64-byte accepted class, so all 8 re-rolls run (~4 s on a new session) and a rejected-class token is used. 3.3: googlevideo accepted it on the first song (WEB_REMIX · PoToken, itag 140) but answered 403 on the next one; the minter re-rolled and VISIONOS played it, so the fallback chain works. Expect WEB_REMIX to come and go in the simulator. Works on the real iPhone (4.5b). The view is added invisibly to the key window so WebKit doesn't throttle setInterval; a CSP meta tag stands in for Android's blockNetworkLoads.

- Romanization on iOS uses Apple's readings, which differ from Android's kuromoji/pinyin4j in places (明日 "asu" vs "ashita"; pinyin per word, not per syllable). Japanese word breaks are approximated (no parts of speech): e.g. 汗ばんで reads "ase bande", Android "asebande".

- iOS downloads in the background (5.4c2): the simulator refuses the continued processing task (BGTaskScheduler error 1, unavailable), so only the UIKit fallback is tested there; the continued task, its system progress and the ~30 s expiry of the fallback (queue held, goes on when the app is back) are untried until 5.4d on the iPhone. A re-signed bundle id (SideStore) that no longer matches Info.plist's `$(PRODUCT_BUNDLE_IDENTIFIER).downloads` falls back to the UIKit task. The finish notification shows only with the app out of sight, lists failed titles without Android's reasons, and a tap opens the app, not Library > Downloads. Notification permission is asked the first time downloads run in front.
- iOS downloads (5.4a/b/c1): the retry of a song that failed on the network (`failedOnNetwork`) is not covered by the self-test (it only cuts the network before a failure); a queue left by a killed app restarts via `resumeLeftovers`, not yet tried. `CacheRepository` on iOS reports only the download folder (no player or canvas cache). A file without its `.dur` (downloaded before 5.4b, or a URL without `dur`) plays to AVFoundation's doubled length. Saved covers sit in Coil's disk cache (`tmp/coil3_disk_cache`), which iOS may purge; the once-a-run backfill (5.4c3) fetches them again at the next launch with a network.
- iOS twins (5.4c3): kept in Application Support/download_twins.tsv (Android: shared preferences). As on Android, twins queued together both download and the next launch's merge keeps the older copy. The backfill's lyrics lookups for a large library run 3 s apart for songs with no lyrics row, so they may take a while after the first launch.
- `:data` iOS stubs (core/data/src/iosMain/...): proxy auth is a no-op; `getCookies` returns empty (it only feeds the yt-dlp Netscape cookie file, unused on iOS; keeps cookies out of a second file).
- Restore and sign-in (8.6): the sign-in web view's cookies (WKWebsiteDataStore) aren't in a backup. After restoring another account's backup, requests go out as the backup's account while the web view keeps the old one; the session refresh won't mix them (it takes the web view's cookies only for the same SAPISID), so once the backup's cookies expire the user signs in again, and the sign-in page starts on the web view's account. Android is the same, by its code (CookieManager isn't in its backup, same SAPISID guard).
- Spotify import on iOS (8.3): no background service like Android's `SpotifyImportService`, so a long import needs the app in front; since 9.2 the screen says so (`spotify_import_keep_browsing_hint_ios`). No incoming Spotify links (no share extension). StreamRepositoryImpl uses `kotlinx.io.IOException` (same class as java.io on Android).

- Back gesture (8.8, 9.1): a left-edge swipe is Compose's own iOS back gesture (`ComposeUIViewController`, on by default). Since 9.1 `PlatformBackHandler` is Compose's `BackHandler`, so in-screen states close first, as on Android; checked in the UI test for the search panel and the Classic lyrics view only (selection, the in-list searches, Immersive's views and the queue view go through the same handler, untested). The Library tab's pop is untested. A swipe on the full player itself (not a NavHost destination) is untested.

- iOS `isSeparableScript` / `isLeftToRight` (composeApp iosMain TextUnicode.ios.kt) approximate java's UnicodeScript / Bidi with code point ranges.
- Pre-existing, not from the port: the Skip silence setting reaches no player on Android (`MediaServiceHandlerImpl` reads `skipSilent` into a field it never uses; nothing sets `skipSilenceEnabled`). Found while planning phase 7; not fixed on this branch.
- Immersive's title marquees run forever (`iterations = Int.MAX_VALUE`), so a long title there keeps 120 fps even paused: left as designed. (The paused full player's 120 fps redraw from 7.2b was fixed in 7.2c and measured in 7.2d: 0 frames, 0.75 s/min.)
- Pre-existing, not from the port: `:composeApp:testAndroidHostTest` has 1 failing test, AppearanceTest (expected DEFAULT, was TOKYO_NIGHT); fails on 64223cb3 too.

- composeApp iOS actuals (composeApp/src/iosMain/...), 1.10. Real: getPlatform, deviceSummary, copyToClipboard, openUrl, Bitmap encode/decode (Skia), getScreenSizeInfo, KeepScreenOn, getPackageName, getFileDir (Application Support), readPickedFile (okio path), pickedFileName, deleteFontFile.
  `TODO()`: none left (`backupNative` real since 8.4, `restoreNative` since 8.5a/8.5b).
  Safe defaults, still to implement:
  - Files: photo picker reports "cancelled" (null); `persistPickedImage`, `importFontFile`, `fileFontFamily` return null. The file, folder and save pickers are real since 8.1.
  - Video (phase 4): `MediaPlayerView*` draw an empty Box; aspect ratio null; hasPicture false; `rememberIsInPipMode` false.
  - Theme/UI: no dynamic colour (default light/dark); SystemBarAppearanceEffect, KeepScreenBright, FullScreenRotationImmersive (callbacks only), HorizontalScrollBar are no-ops; `currentOrientation` UNSPECIFIED; `toReadableBitmap` returns the bitmap as is; `encodeQr` null.
  - Device: `rememberDeviceVolumeController` null; `calculateDataFraction` null; `changeLanguageNative`, `pickAudioFilesNative` no-ops; notification permission reports granted.
  - Out of scope: cast (none), QR camera (no camera, permission denied), EQ launcher no-op, updater (`downloadAndInstallApk` null, `preferredAbi` "").

## Log (last 10)

2026-12-25  10.2b2  iPhone: Coil cap holds at 64 MB and clears on lock (Malloc Small 104 → 70), no reloads; C target missed (104 vs ≤60, 554 MB); 10.2b3 proposed
2026-12-25  10.2b1  Coil memory cache capped at 64 MB on iOS, cleared on memory warning and background; Player/Queue/Engine session/gapless PASS, UI 4/4; iPhone numbers in 10.2b2
2026-12-25  10.2a  memory on the iPhone: +341 MB = Skia GPU cache +167 (248 MB, never trimmed), Coil covers +96 malloc, K/N +62; locked ~1 MB/min, no single owner; 10.2b/10.2c named
2026-12-25  10.3  dropped: Export and bug report already redact every query string (0 of 45 signed-URL lines in 82 saved logs survive); copy-one-line gap proposed as 10.9
2026-12-25  10.1  uncaught Kotlin exceptions written to app.log/error.log with stack, app still aborts; crash self-test (coroutine, GCD block) + Player/Queue/Engine session/gapless PASS
2026-12-25  10.0  audit (docs only): docs/audit.md; P6 737/1224 ms, launch 0.2 s, memory 244→640 MB +1 MB/min locked, no crash hook, signed URLs in logs; 10.1–10.8 proposed
2026-12-24  sync  upstream 1.2.0 merged (block artists, hide AI music, l10n); DB still 34; iOS compile, host + iOS tests, Player/Queue/Engine session/Engine gapless/Backup self-tests PASS
2026-12-24  9.4c  by hand: drag ticks feel right (user); phase 9 done, ios-port pushed, stable-7
2026-12-24  9.4c  seek bar ticks every 10 s of the song while dragging (user's choice after 9.4b); by-hand feel pending
2026-12-24  9.1–9.5  polish: back handler, Spotify hint, updater rows hidden, haptics (9.4a; 9.4b by hand pending), portrait only; UI tests 4/4, host tests as before

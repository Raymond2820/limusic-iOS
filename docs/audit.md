# iOS port audit (phase 10.0, 2026-12-25)

Branch `audit` at 087ba169 (`ios-port`, upstream 1.2.0 merged; every side branch merged). Read-only audit plus measurements. No code changed. Phone: iPhone 15 Pro Max, iOS 27.3, Release build of 087ba169 installed for this audit (device-signed by the 4.9 method); Mac: M1 Pro, 10 cores, 16 GB.

Ground rule applied throughout: "leave it alone" unless there is a reproducible bug, a measured cost worth fixing, a real security risk or a real maintenance risk. Shared-code findings are under [Suggest upstream](#suggest-upstream), not in the proposals.

## Summary

Overall health is good. Locked playback energy, song start delay, startup, background behaviour, data growth and security are all fine, and nothing needs restructuring. Startup is fast (≈ 0.2 s to the first frame), the Advanced engine starts songs faster than AVPlayer (P6, never measured on the finished engine until now), a paused app in the background costs nothing (iOS suspends it), and nothing stored or sent is exposed beyond what the design already accepts.

Three things are worth doing, in this order:

1. **Crashes are invisible in app.log.** No unhandled-exception hook is installed on iOS, so an uncaught Kotlin exception never reaches app.log. The phone holds one such crash (2026-12-22 23:12, inside Compose's `SurfaceMetalRedrawer.draw`) that app.log shows only as a gap and a fresh `started` line. The "app.log has no `Uncaught`" checks in 7.15b and 8.9 could not have caught such a crash. Small, iOS-only fix.
2. **Memory is high, never comes back, and keeps growing while locked.** (10.2a, 2026-12-25: the extra is Skia's GPU cache, up to 256 MB, plus decoded covers in Coil's memory cache, about 100 MB. The locked creep has no single owner. See section 2.) Footprint goes from 244 MB at a fresh launch to 538–643 MB after a few minutes of browsing and playing, plateaus there while browsing, stays once locked, and then grows by about 1 MB a minute during locked playback (643 → 705 MB over an hour, 18 songs). Over a night of locked playback that is several hundred MB more. Limusic was the largest process in 3 of the phone's last 4 jetsam events (502–625 MB resident), where iOS killed other processes to make room. The simulator stays at 166 MB on the same scroll, so the extra is phone-only (most likely GPU textures and decoded images at 3×). Diagnose on the phone first, then cap and trim on memory warnings and on going to the background.
3. **Release logs hold signed stream URLs.** Network error messages carry the failing googlevideo URL (with `sig=` and `pot=`) into Release app.log, from both iOS and shared code. Minor (URLs expire in ~6 h). On a second look (10.3, dropped) Export and Report a bug already redact them; copy-one-line didn't until 10.9 (done).

Smaller, take-or-leave: strip the Release binary (−37 MB installed, but device crash reports then need the dSYM), the lock-screen artwork offline (known issue), `build-ipa.sh` deleting other files in its output folder (it deleted `Limusic-v9.ipa` during this audit), and offline comment writes reported as "unconfirmed".

## Measurements

All on the iPhone, Release, unless marked. "Good" is what a well-behaved music app on this phone looks like, as a yardstick, not a measured competitor.

| What | Measured | Good for a music app | Verdict |
|---|---|---|---|
| Cold launch to first frame (3 runs) | 239, 179, 202 ms (median **202 ms**); of it the Swift `init`/`startLimusic` ≈ 57–85 ms, initial frame 78–100 ms | < 400 ms (Apple's guideline) | Fine |
| Start delay P6, Wi-Fi (10 cold starts each) | Advanced median **737 ms**, p90 1045; Standard 1198 / 1527; first resolve of the launch (BotGuard) 1925 ms | ≤ 1 s | Fine (Advanced better) |
| Start delay P6, cellular | Advanced median **1224 ms**, p90 1374; Standard 3684 / 4180; first resolve 4301 ms | ≤ 2 s | Fine (Advanced 3× better) |
| Memory, fresh launch on Home | footprint **244 MB** (real 193) | 150–300 MB | Fine |
| Memory after ~4 min of use, Home | footprint **641 MB** (real 317) | — | High |
| Memory after 60 s scrolling a playlist (from fresh) | **538 MB**; after a second playlist 514 MB (plateau) | stays within ~100 MB of the start | High, bounded |
| Memory locked, playing, after use | **643 MB** (real 392); WebContent 9–16 MB | drops when the UI is gone | Not returned |
| Memory locked, playing, after 3 / 32 / 60 min | footprint **643 → 674 → 705 MB** (real 392 → 236 → 283); WebContent flat at 12 MB | flat | **Grows ~1 MB/min** with no UI |
| Simulator, same playlist scroll (Debug) | 153 → 166 MB (K/N heap 68 MB, malloc 36 MB, no GPU category) | — | Phone-only growth |
| CPU, full player playing, Classic, lyrics open (word-synced) | app **33.7 s/min**, GPU 41%, 148 frames/s | ≤ 10 s/min | High (shared UI) |
| CPU, full player playing, lyrics closed | app **34.3 s/min**, GPU 35%, 151 frames/s | — | Same: not the lyrics |
| CPU, Home, playing (mini player) | app **16.5 s/min**, 39 frames/s | ≤ 3 s/min | High (shared UI) |
| CPU, Home, paused | app **1.4 s/min**, 0 frames | ≈ 0 | Fine |
| CPU, browsing (scrolling Home and a playlist) | app 27.3 s/min, 98 frames/s | — | Fine while scrolling |
| CPU, paused in the background, unlocked | Limusic **0 samples** (suspended), no WebKit process | 0 | Fine |
| CPU, locked playback (60 s slice, 8 min in) | app **1.65 s/min**, audiomxd 2.44, counted total 4.09 s/min (7.14b: total 6.1–7.4) | ≤ Standard | Fine |
| Battery, locked playback (7.14d) | 2.7–3.0 %/hr, Advanced ≈ Standard | ≈ 3 %/hr | Fine |
| Network change (Wi-Fi on/off mid-song, 4 skips) | starts 4.9, 1.0, 1.3, 1.3 s; no `-1005`, no timeout | no hang | Fine |
| .ipa (unsigned Release) | **33.1 MB**; unpacked 126.4 MB, binary 123.2 MB | 30–80 MB | Fine |
| Binary symbol table (`__LINKEDIT`) | 37.5 MB, 820k symbols, never stripped | stripped | See 10.5 |
| App container on the phone | 146 MB: engine cache 64.5 (cap 100), WebKit caches 35.3, Coil disk cache 18.0 (in `tmp/`), URL cache 12.5, launch snapshots 8.0, database 3.6, AI lists 0.7, logs 0.05, Documents 0.2 | bounded | Fine, all bounded |
| Disk writes | iOS report: 1074 MB in 20.7 h (14.4 KB/s) on 2026-12-20/21, over its 1 GB/day warning line, no action taken | < 1 GB/day | Inherent to play-from-file; see below |
| Release .ipa build (`scripts/build-ipa.sh`) | **2109 s** (35 min), of it the K/N Release link 2076 s; device-signed Release afterwards 10 s; swap 0.7 → 1.9 GB, free memory ≥ 34% | — | See Build time |
| Debug device build, Kotlin side | `linkDebugFrameworkIosArm64 --rerun` **89 s**; `:composeApp:compileKotlinIosArm64 --rerun` 30 s (Gradle warm) | — | Fine |

Commands: startup `xctrace record --template 'Time Profiler' --instrument GPU --launch -- com.raymond.limusic` and the `life-cycle-period` table (the App Launch template's trace would not save); P6 `LIMUSIC_SELFTEST_ENGINE_START=both`; memory `xctrace --template 'Activity Monitor' --all-processes` + `scripts/mem-by-process.sh`; CPU/GPU `scripts/cpu-by-process.sh`, `scripts/gpu-by-process.sh` (16 s windows); simulator `footprint` during `WalkthroughUITests/testPlaylistFromHome`; container `devicectl device info files --domain-type appDataContainer`; disk writes and jetsam from `devicectl device info files --domain-type systemCrashLogs`.

## Proposed changes, ranked

Each is one session (10.2 is two), listed in PROGRESS.md as tasks 10.1–10.8, all **proposed**: pick which to do.

### 1. Log uncaught Kotlin exceptions to app.log (iOS only) — task 10.1

**Done 2026-12-25** (`CrashLog.kt`; both a coroutine crash and one through interop reach app.log).

- **Evidence:** `Limusic-2026-12-22-231203.ips` on the phone: `EXC_CRASH (SIGABRT)`, `terminateWithUnhandledException` from `kfun:androidx.compose.ui.window.SurfaceMetalRedrawer.draw` under `ComposeContainerView drawRect:`. The app.log copied the next day ends at 04:10:49 UTC and restarts at 04:12:06 with `started`, nothing in between. `grep -rn setUnhandledExceptionHook` finds nothing in the iOS code. 7.15b and 8.9 counted "no `Uncaught` in app.log" as a pass.
- **Change:** in `Startup.kt`, `setUnhandledExceptionHook { Logger.e("App", "Uncaught", it); <flush>; terminateWithUnhandledException(it) }`. Kermit's file writer is asynchronous, so the hook has to write the line synchronously (a direct append to app.log) before the process ends.
- **Value:** crashes become visible in every by-hand check from now on, with the exception text that the `.ips` lacks (that text is what a Compose bug report needs).
- **Risk:** low (runs only when the app is already dying). **Effort:** small.
- **Verify:** a crash self-test `LIMUSIC_SELFTEST_CRASH=1` (throws on main 3 s after start). Done when the next launch's app.log shows `E/App: Uncaught` with the stack trace, and the Player, Queue and Engine session self-tests still pass.

### 2. Memory: find what holds 400 MB, then cap it and give it back (iOS only) — task 10.2a/b

- **Evidence:** the memory rows above. Locked playback with no UI on screen grows the footprint 643 → 674 → 705 MB at 3, 32 and 60 min (18 songs, 17 gapless joins, no errors in app.log), so something per song or per poll is kept. From a fresh launch, 60 s of scrolling one playlist adds 294 MB, a second playlist adds nothing more (plateau at 514–643 MB), and locking keeps it all (643 MB). Jetsam reports on the phone: Limusic `largestProcess` on 2026-12-15 (32,146 pages × 16 KB = 502 MB), 12-18 (558 MB) and 12-22 (625 MB). In each, iOS killed other processes (Spotlight, nanoappregistryd and others) while Limusic stayed frontmost. The simulator stays at 166 MB on the same scroll. No app code sets a Coil `ImageLoader`, and Coil 3.6.3's iOS library has no memory-warning hook, so its memory cache is sized as a share of physical memory and is never trimmed.
- **Change, in two sessions:**
  - **10.2a, diagnose:** on the phone, record a VM Tracker + Allocations trace of the same scroll. The question is the split between IOSurface/IOAccelerator (GPU textures, Skia's resource cache), malloc (decoded images) and the K/N heap. Then an Allocations trace (generations marked at each song change) over 20 min of locked playback, to find what grows per song; the simulator's Engine session self-test over many songs may reproduce it without the phone.
  - **10.2b, fix what it shows:** if it's images, set an iOS `SingletonImageLoader` factory in `Startup.kt` with a fixed memory cap, and clear it on `UIApplicationDidReceiveMemoryWarningNotification` and on entering the background while it isn't needed. If it's Skia's GPU cache, look for Compose's purge or limit hook; if there's none, it goes to Suggest upstream (JetBrains).
- **Value:** fewer kills of other apps while Limusic plays, and less risk of Limusic itself being jettisoned in the background mid-playlist.
- **Risk:** low to medium (a smaller image cache can mean more re-decodes when scrolling back). **Effort:** small for the fix, once 10.2a says where the memory is.
- **Verify:** the same protocol as here (fresh launch, 60 s on a playlist, a second playlist, lock). Done when the footprint stays within about 150 MB of the fresh launch, drops back after locking, stays flat (±20 MB) over an hour of locked playback, `WalkthroughUITests` passes, and scrolling back up doesn't visibly reload covers. (Revised by 10.2a, below: the Coil cap alone can't reach "within 150 MB".)

#### 10.2a result (2026-12-25, iPhone 15 Pro Max, iOS 27.3, Release from 11:33 that day, same build as the audit)

**Where the extra memory lives.** The audit's protocol, with the user at the phone: fresh launch on Home, 60 s scrolling a long playlist, 60 s on a second one, then play and lock. Footprint is from Activity Monitor; regions are from VM Tracker (dirty + compressed, `scripts/vm-by-type.py`). "Not mapped" is the footprint minus all mapped regions, i.e. memory the process owns but that sits in no CPU mapping: GPU-private Metal memory.

| MB | Fresh (A) | Playlist 1 (B) | Playlist 2 (C) | Locked, playing (D, second run) | D + 20 min locked (E) |
|---|---|---|---|---|---|
| **Footprint** | **247** | **448** | **588** | **496** | **570** (536 without Instruments' 34) |
| Not mapped (GPU-private) | 71 | 154 | 238 | 204 | 211 |
| Malloc Small | 23 | 88 | 132 | 84 | 113 |
| K/N heap (App-Specific Tag 7, `mmapTag` 246) | 37 | 86 | 99 | 96 | 101 |
| IOSurface (Compose's 3 drawables) | 42 | 43 | 42 | 42 | 43 |
| IOAccelerator (mapped) | 25 | 35 | 36 | 32 | 29 |
| Malloc Large | 35 | 23 | 23 | 23 | 23 |

From A to C (+341 MB): **GPU +167, malloc +96 (Small +109, Large −13), K/N heap +62, IOAccelerator +11.** The GPU part is the largest, and it is Skia's own cache. A Game Memory trace recorded with `--launch` (`scripts/metal-by-source.py`, fresh launch, 60 s on a playlist) gives `MTLDevice.currentAllocatedSize` 139 MB at launch, 212 at 20 s, 289 at 30 s, then flat at 290 MB to the end (180 s). Alive at the end: **219.5 MB of textures made by `skiko::GrMtlAttachment::Make` (268 textures and render targets), 27.9 MB of `GrMtlBuffer`, 42.0 MB of `CMPMetalLayer` drawables**. Only 1.9 MB was freed during the whole trace. Skia's 248 MB sits just under its default resource-cache budget (256 MB). The flat line once it gets there is that budget at work. Compose Multiplatform 1.12.1's iOS `ui` klib makes the `DirectContext` (`DirectContext.makeMetal`) and never sets `resourceCacheLimit` or purges the cache, and its only "MemoryWarning" text is the UIKit selector name. Skiko 0.150.1 binds only `resourceCacheLimit` (get/set) of these (corrected in 10.2c: not `purgeUnlockedResources`, `freeGpuResources` or `performDeferredCleanup`). So the GPU cache fills to 256 MB and stays there, locked or not (D: 204 MB not mapped with no UI on screen).

The malloc part is decoded covers. Live at the start of the locked recording: **169 blocks of exactly 144 KiB (192 × 192 × 4 bytes, a 64-pt cover at 3×) = 23.8 MB, and 19 of 912 KiB = 16.9 MB**, out of 97.7 MB of live heap. Malloc Small's dirty pages are larger than what is live (132 at C, 84 at D), because freed small blocks stay dirty in their regions. That fits Coil's memory cache: unbounded on iOS, never trimmed, and churning as covers come and go. The K/N heap (+62) is Kotlin objects and the allocator's retained pages; nothing in it stood out.

**Locked playback (D → E, 20 min, 5 songs, Allocations attached):** the footprint rose 74 MB, of which 34 MB is Instruments' own "Performance Tool Data", leaving +40 MB. What was allocated in the window and still live at its end (`scripts/alloc-growth.py`): **QuickJS 16.9 MB, all in one minute**. That was the first WEB_REMIX resolve of the run (PoToken minted at 21:43:19), when the lazy `Extractor` started its QuickJS runtime and its thread, so it's a one-time start-up cost, not growth. The rest is spread thin: 11.6 MB of K/N pages (`AiFile.decode` was simply the first allocation on them; the K/N region overall grew only +4 MB), ExtAudioFile buffers 5 MB, and about 4 MB of small allocations. There's no per-song pattern: nothing grows with each song change. Two entries are virtual only and don't count toward the footprint: a 1 GB JavaScriptCore reservation (`JSC::initialize`, in the same minute that the PoToken web view was set up) and the extractor thread's 32 MB stack. So over 20 minutes, after the one-time QuickJS start, the creep is about 1 MB/min, the audit's rate, spread across many small owners with no single leak. Over the audit's hour it adds up to about 60 MB. Fixing the two big owners is worth far more.

**Caveats:** the D/E run was a second browse after a relaunch (the first locked attempt was lost when a Game Memory `--attach` froze the app; see `docs/ios-notes.md`), so D isn't the same session as C. The user also played a few songs during the browse steps. The Game Memory trace was its own launch, scrolled for 60 s, with the app stuttering under the trace.

**10.2b and 10.2c, named:**
- **10.2b (iOS only, small): Coil memory cache.** An iOS `SingletonImageLoader` factory in `Startup.kt` with a fixed `MemoryCache` cap (about 64 MB, about 450 row covers at 144 KiB), cleared on `UIApplicationDidReceiveMemoryWarningNotification` and trimmed on entering the background. Expected: the malloc share (about +100 MB at C) mostly gone, and Malloc Small falls back after locking. It doesn't touch the GPU share: Skia keeps its own texture copy of each drawn cover until its budget is full.
- **10.2c (iOS only, experiment): Skia's GPU cache.** This is the larger share (up to about 250 MB, about 170 of it added by scrolling). Compose keeps the `DirectContext` private inside `SurfaceMetalRedrawer`, so the app can only reach it through Compose internals. That breaks on Compose updates. If it can be reached cleanly: `setResourceCacheLimit` (e.g. 96 MB) plus `purgeUnlockedResources` on a memory warning and on entering the background. Otherwise drop it and leave it to JetBrains (Suggest upstream 14). **Dropped 2026-12-25:** it can't be reached cleanly. `context` is a private field with a file-local IR signature, app code only ever draws on a `PictureRecorder` canvas, and a Release build has no field names, so the only way in is a hard-coded object offset (details in PROGRESS.md, 10.2c).

#### 10.2b2 result (2026-12-25, same iPhone, Release of 14b8a59d with 10.2b1's 64 MB Coil cap)

Same protocol and tools as 10.2a, but with two different long playlists (10.2a's weren't recorded), so B and C compare roughly, not exactly.

| MB | Fresh (A) | Playlist 1 (B) | Playlist 2 (C) | Locked, playing (D) | 10.2a C → D |
|---|---|---|---|---|---|
| **Footprint** | **246** | **506** | **554** | **526** | 588 → 496 |
| Not mapped (GPU-private) | 71 | 220 | 270 | 252 | 238 → 204 |
| Malloc Small | 24.7 | 97.9 | 104.4 | 70.3 | 132 → 84 |
| K/N heap (Tag 7) | 43.8 | 86.9 | 89.4 | 106.6 | 99 → 96 |
| IOAccelerator | 25.0 | 36.7 | 25.5 | 25.5 | 36 → 32 |
| Malloc Large | 26.4 | 7.9 | 7.9 | 7.9 | 23 → 23 |

- **The cap works as built.** Malloc Small grew +6.5 MB from B to C (10.2a: +44), so it levels off once the cache is full. app.log 3 s after locking: `I/ImageMemory: background: cleared 65072 KiB of decoded covers`, so the cache was at its 64 MB cap. No cover visibly reloaded when scrolling back up.
- **The targets weren't met:** Malloc Small at C is 104, not ≤ ~60, and the footprint is 554, only 34 MB below 588 (80–100 was the aim). The ≤ 60 target was wrong for a 64 MB cap. A full cache *is* 64 MB on top of start-up's 25, plus pages that freed blocks share with live ones. After the clear, Malloc Small falls 34 MB, to 70, not to 25. (Corrected by 10.2b3: "the freed blocks keep their pages until the system reclaims them" was wrong; `free` returns whole pages at once, so what stays is live memory and partly used pages.)
- **The GPU share is now the larger problem:** 270 MB not mapped at C, more than 10.2a's 238 (another playlist, and Skia's budget fills either way). 10.2c is where the bigger saving is.
- **Ways to get more out of 10.2b (not yet tasks, proposed as 10.2b3):** (a) a smaller cap, 32 MB (~225 row covers, still several screens), for about 30 MB less at C, with some risk of reloads on long scroll-backs; (b) after the background clear, call `malloc_zone_pressure_relief(null, 0)` so the freed pages go back at once, which should bring D's Malloc Small near start-up. (b) is iOS-only, one call, and costs nothing while the app is in the foreground.

#### 10.2b3 (2026-12-25): dropped, (b) has nothing to return

In the simulator (iOS 27.2), a Debug build with (b) after the background clear: `malloc_zone_pressure_relief(null, 0)` returned 0 and `phys_footprint` was 120114 KiB before and after. By lldb in the running app (C expressions; `malloc`, `memset`, `malloc_zone_free` cast to their types):

| Freed by hand | Malloc Small dirty | Resident | After the call |
|---|---|---|---|
| 400 × 144 KiB written, every other one freed (28.8 MB freed, 28.8 live) | +28.3 MB | +57 MB | unchanged |
| 20000 × 4000 B written, 15 of 16 freed (75 MB freed, 5 live) | +19.6 MB | +78 MB | unchanged |

The freed 144 KiB blocks never count as dirty: libmalloc marks their pages reusable at `free`. The 4000 B case keeps only pages that still hold a live block. Neither leaves anything for the call. So D's 70 MB is live memory and partly used pages. Only holding less helps: (a), now 10.2b4.

#### 10.2b4b result (2026-12-26, same iPhone, Release of 93be214e with 10.2b4a's 32 MB Coil cap)

Same protocol and tools as 10.2b2, other playlists again. At D the full player was open when locking, on the session's first song.

| MB | Fresh (A) | Playlist 1 (B) | Playlist 2 (C) | Locked, playing, full player (D) | 10.2b2 A → C → D |
|---|---|---|---|---|---|
| **Footprint** | **234** | **545** | **502** | **649** | 246 → 554 → 526 |
| Malloc Small | 23.2 | 76.2 | 73.3 | 96.9 | 24.7 → 104.4 → 70.3 |
| K/N heap (Tag 7) | 40.6 | 109.8 | 115.8 | 131.8 | 43.8 → 89.4 → 106.6 |
| IOSurface | 42.0 | 42.0 | 42.0 | 85.4 | not recorded |
| IOAccelerator | 20.9 | 25.0 | 17.6 | 36.0 | 25.0 → 25.5 → 25.5 |
| Malloc Large | 22.7 | 7.9 | 7.9 | 22.5 | 26.4 → 7.9 → 7.9 |

- **Met:** Malloc Small at C is 73.3 (≤ ~75; 104 with the 64 MB cap), and no cover visibly reloaded when scrolling back up. `background: cleared 32336 KiB` after locking, so the cache was full at its cap. 32 MB is kept.
- **Footprint at C** is 52 MB below 10.2b2's, not ~30 more: the K/N heap at C is 26 MB higher this time (other playlists), so the cap's saving is partly hidden.
- **D can't be compared:** it rose 147 MB from C, against 10.2b2's −28. This time the full player was on screen when locking (10.2b2's notes don't say), with 15 more IOSurfaces (+43 MB), 17 more Malloc Small regions, Malloc Large +15, and BotGuard and QuickJS starting for the first song. It held at 649 two minutes later. 7.14c/7.14e3 put the full player at 485–641 MB, so this is in that range. A locked D without the full player would be needed to compare with 10.2b2.

### 3. Keep signed URLs out of app.log (shared logger, about 10 lines) — task 10.3, dropped

**Dropped 2026-12-25:** the premise below was wrong. The in-app share already redacts: Export (`exportLog`) and Report a bug (`bugReportText`) in composeApp `AppLogFiles.kt` run the log through `redactSecrets`, which strips every URL's query string, `sig`/`pot`/`signature` values and IPv4s (`BugReportTextTest`). Its query rule leaves 0 of the 45 lines with `sig=`/`pot=` in the 82 saved app.log copies. The raw files are app-private (iOS Application Support, Android `filesDir`). A formatter-only redaction would also have missed stack traces: Kermit's `RollingFileLogWriter.bufferLog` appends `throwable.stackTraceToString()` after `formatMessage`. Left over: copy-one-line on the App log screen copies the line unredacted (10.9).

- **Evidence:** a Release app.log from 2026-12-21 (no "(debug build)" on its launch line) holds three full `googlevideo.com/videoplayback` URLs with `sig=` and `pot=`. They sit inside exception messages: Darwin's `NSErrorFailingURLStringKey`, and Ktor's `Socket timeout has expired [url=…]`. The lines are logged by iOS `E/Engine` and by shared `W/YouTubeScraper(Client)`, `W/SongRepositoryImpl`, `W/StreamRepositoryImpl` and `E/Stream`. No cookie, SAPISID, Authorization header or visitor id appears in any of the 16 saved logs, nor in the phone's current log.
- **Change:** redact query strings of `googlevideo.com` and `youtube.com` URLs (or every `sig`/`pot`/`signature` parameter) in `LogLineFormatter` (core/common `Logger.kt`). This is one formatter, so it covers every caller, Android included. It is shared code, which is why it is also under Suggest upstream; there is no iOS-only place that catches all the callers.
- **Value:** app.log can be shared (the in-app "share log") without handing out playable URLs tied to the user's IP. **Risk:** low. **Effort:** small.
- **Verify:** a common unit test on the formatter. Done when a forced offline failure (Airplane mode, play an uncached song) logs the error line with the host and path but no query, and `:common` host and iOS tests pass.

### 4. Lock-screen artwork offline (known issue, iOS only) — task 10.4

- **Evidence:** Known issue from 7.15b, confirmed in code: `NowPlayingCenter.loadArtwork` only fetches the URL with `NSURLSession.sharedSession`. Downloads already put their cover into Coil's disk cache (`IosDownloadHandler.saveExtras`).
- **Change:** read Coil's singleton disk cache by the same key first, then fetch.
- **Value:** artwork on the lock screen for offline and downloaded songs. **Risk:** low. **Effort:** small.
- **Verify:** done when, in Airplane mode, a download plays with its cover on the lock screen, and `NowPlayingSelfTest` passes.

### 5. Strip the Release binary (take or leave) — task 10.5

- **Evidence:** `DEPLOYMENT_POSTPROCESSING=NO` in a plain `xcodebuild build`, so `STRIP_INSTALLED_PRODUCT=YES` never runs: `__LINKEDIT` is 37.5 MB, with 820k symbols. On a copy, `strip -x` takes the binary from 121.8 to 85.0 MB, and the zipped size from 31.2 to 26.1 MB.
- **Trade-off:** the 2026-12-22 crash report above was readable on the phone only because the binary is unstripped. Stripped, `.ips` reports show `Limusic + offset`, and need that build's dSYM and `atos` (or Xcode) to read. The disk-writes report already shows this: it came from an older build whose dSYM is gone, so its stack can't be read.
- **Change:** in project.yml, `DEPLOYMENT_POSTPROCESSING: YES` for Release only. `build-ipa.sh` then copies `Limusic.app.dSYM` next to the .ipa, under the same name.
- **Value:** −37 MB installed, −5 MB download. **Risk:** low (Apple ships every App Store app this way). **Effort:** small.
- **Verify:** sizes as above. Done when the stripped Release launches, the Player and Queue self-tests pass, and an `.ips` from a forced crash (10.1's self-test) symbolicates with `atos` against the saved dSYM.

### 6. `build-ipa.sh` deletes everything in its output folder — task 10.6

- **Evidence:** the script runs `rm -rf "$OUT"` (`iosApp/build/ipa`) before packaging. This audit's build removed `Limusic-v9.ipa`, which had been kept there next to `Limusic.ipa`. It can be rebuilt from tag `stable-7`, at the cost of a 35-minute build.
- **Change:** remove only `Payload/` and the `.ipa` being written. Optionally name the .ipa after `git describe`, next to its dSYM (see 10.5).
- **Value:** no lost builds. **Risk:** none. **Effort:** tiny.
- **Verify:** done when a file left in `iosApp/build/ipa/` survives a run.

### 7. Offline comment writes say "unconfirmed" instead of "failed" (iOS only, low value) — task 10.7

- **Evidence:** `Ytmusic.ios.kt`: `actual fun isConnectFailure(e) = false`. The shared `commentsCall` then marks every network failure as possibly sent, so `CommentsRepositoryImpl` maps it to `Kind.UNCERTAIN`, and the toast reads `comment_write_unconfirmed`. Android recognises `ConnectException` and `UnknownHostException`.
- **Change:** on iOS, return true for a `DarwinHttpRequestException` whose NSError is `NSURLErrorNotConnectedToInternet` (−1009), `CannotFindHost` (−1003) or `CannotConnectToHost` (−1004), i.e. the errors where nothing was sent.
- **Value:** small (a clearer toast when offline). **Risk:** low. **Effort:** tiny.
- **Verify:** done when a `kotlinYtmusicScraper` iosTest builds the exception from an NSError for each code and gets true (false for −1001 timeout and −1005 connection lost), and posting a comment in Airplane mode shows the "failed" toast.

### Experiment (only if build time matters enough): K/N `smallBinary`

The Release .ipa takes 35 min, nearly all in the K/N Release link (2076 of 2109 s). This audit didn't verify that `-Pkotlin.native.binary.smallBinary=true` can be passed without a build-file change, so it is listed as an experiment (10.8), not a recommendation. Done when one Release link has been timed with and without it, and the binary size compared. Keep it only if both are better and the self-tests pass; otherwise mark it dropped.

## Known issues, notes and follow-ups: classified

Every item in PROGRESS.md Known issues, docs/ios-notes.md and the open follow-ups in docs/*.md. **Bug** = fix proposed; **limitation** = known and acceptable; **stale** = corrected in this commit.

| Item | Verdict |
|---|---|
| Connectivity: nothing drops Ktor's idle connections on a network change | **Stale**: not a bug on iOS (network-change test above); note rewritten |
| AVFoundation doubles itag 140's duration | Limitation (handled by `dur`; checked by ear in 4.5b) |
| Live broadcast untested on Advanced; StreamDeck ignores pitch (audio-engine Final check 13) | Limitation (untested, optional; no live id resolves) |
| Effect chain latency and bypassed units | Limitation (by design, measured in 7.14) |
| Speed/pitch re-sent on every DataStore write | Limitation (shared handler; see Suggest upstream 10 on the 5 s writes) |
| Seek past the fetched part waits | Limitation (1.4 s measured; not heard) |
| Interruptions; wired headphones out untested (Final check 6) | Limitation (needs an adapter; simulated only) |
| Crossfade needs the song on disk | Limitation (by design) |
| Normalization limiter attack/decay | Limitation (heard fine in 7.15b) |
| Advanced default: live, wired, call, **P6** unchecked | P6 **stale** (measured here; note updated); the rest limitation |
| Lock screen info lags up to 250 ms | Limitation (the poll; cost below 1.7 s/min for the whole app locked) |
| Lock screen artwork missing offline | **Bug**: 10.4 (fixed in 10.4a, confirmed on the iPhone in Airplane mode in 10.4b) |
| AvPlayerAdapter feature gaps; audio rows gated | Limitation (Standard is the fallback) |
| Picked folder kept for one run; picker cell taps in XCUITest | Limitation (by design) |
| In-app updater off on iOS | Limitation (out of scope) |
| Brotli not on iOS | Limitation (gzip works) |
| Extractor: `isConnectFailure` always false | **Bug** (minor): 10.7 |
| PoToken minter copy; simulator tokens over the accepted class | Limitation (works on the iPhone) |
| Romanization differs from Android | Limitation |
| Background downloads: continued task untried in the simulator | **Stale** in part: 5.4d confirmed it on the iPhone (twins and a reconnect still untried) |
| Downloads: covers "in Coil's disk cache under Caches" | **Stale**: the cache is `tmp/coil3_disk_cache`; note corrected |
| Twins file; `:data` stubs; restore and the web view's account | Limitation (as on Android) |
| Spotify import needs the app in front | Limitation (hint since 9.2) |
| Back gesture: some states untested | Limitation (same handler) |
| `isSeparableScript` / `isLeftToRight` approximations | Limitation |
| Skip silence does nothing on Android | Upstream (Suggest upstream 4) |
| Immersive marquees at 120 fps paused | Limitation (as designed; Immersive only) |
| AppearanceTest fails | Upstream (Suggest upstream 6) |
| composeApp safe-default actuals (photo picker, fonts, video, dynamic colour…) | Limitation (follow-ups, none asked for) |
| ios-notes: engine switch "absent = Standard" | **Stale**: absent = Advanced since 7.15c; corrected |
| audio-engine R8: "a later task can make AvPlayerAdapter use EngineQueue" | **Stale** rationale; rewritten (left alone, below) |
| import-backup §9 open: DataStore's IOException on iOS; iCloud Drive folder not yet downloaded | Limitation (no failure seen in 8.9) |
| import-backup §9 follow-ups (photo picker, fonts, share extension, background import, auto backup, downloads in backups) | Limitation (features, not bugs) |
| "Is app.log ever trimmed?" | Answered: yes, 1 MB × 3 plus error.log 512 KB × 2 |

## Considered and left alone

- **EngineQueue vs AvPlayerAdapter's queue (risk R8):** still logically identical (shuffle order, next/previous wrap, add/remove/move index updates). Both are iOS-only files that upstream merges never touch, so they can't drift apart without an edit here. Merging them would edit the frozen Standard adapter, the fallback the launch canary reverts to, so the change is all risk and no gain. R8 stays open with this reason.
- **iOS `WebPoTokenMinter` copy:** constants (budget, accepted class, re-roll count, drop gap, URLs, keys) and the BotGuard harness match Android's line for line. The only differences are deliberate: the user agent is passed explicitly, base64 padding is optional, and WebKit replaces the Android plumbing. Upstream changed the Android minter once since the copy (6c8fb772, mint under the web view's own user agent); the iOS copy already does that (`navigator.userAgent`, passed to both requests). Keep the two in step by hand, as noted.
- **EngineProof (862 lines, 0.14 MB of code):** reachable only from the `ENGINE_PROOF` and `BaselineSelfTest proof` tools. Removing it saves nothing measurable and loses the bare-graph baseline that P1 was judged against.
- **Self-test code in Release (0.63 MB, ~1.2% of code):** the env hooks *are* the Release measurement method (STEADY, SCENE_PROBE, ENGINE_START, all used in this audit), and env vars can only be set by a debugger or devicectl launch, which already has full access to the container. Compiling them out would cost the measurements and gain nothing.
- **Oversized files** (EnginePlayerAdapter 1548 lines, AudioGraph 829): splitting wouldn't reduce a real risk; they are cohesive and covered by self-tests.
- **The 250 ms poll:** it runs while paused too, but iOS suspends the app once nothing plays (0 samples in the background, 0.01 s/min locked and paused in 7.14c). While playing locked, the whole app is 1.65 s/min (this audit's slice), which bounds the poll; the slice's frames didn't symbolicate per function, so its exact share isn't known, and nothing larger is there to win.
- **Ktor idle connections on a network change (Known issue):** not reproduced. Switching Wi-Fi on and then off mid-song, with two skips after each, gave starts of 4.9, 1.0, 1.3 and 1.3 s, and no `-1005` or timeout in app.log. NSURLSession, which Ktor's Darwin engine uses, follows the path change itself; OkHttp's `dropIdleConnections` has no counterpart to port. The one slow start (4.5 s resolve right after joining Wi-Fi) included a new PoToken mint.
- **Startup:** 0.2 s to the first frame. Nothing to gain.
- **PoToken web view alive for the whole run:** it lives as long as the integrity token (43,200 s − 600). It costs a WebContent process of 9–58 MB and no CPU when idle (none in the background trace). Releasing it would re-run BotGuard (1.9 s on Wi-Fi, 4.3 s on cellular, the first-resolve numbers above) before the next song.
- **Lyrics view rendering continuously:** measured, and it's not the lyrics. The playing full player costs the same with the lyrics closed (34.3 vs 33.7 s/min). See Suggest upstream.
- **Network pattern while locked:** per song one resolve (≈ 0.7–1 s), one 300 KB head fetch and one full fetch (3–4 MB in 10–15 s, then the radio sleeps until the next song): 18 songs and 56 MB in the hour, no retries, no errors. The engine cache trimmed itself at its 100 MB cap twice. Bursty and minimal; nothing to change.
- **Disk writes (1 GB in 20.7 h):** the report covers 2026-12-20 17:24 to 12-21 14:04, during phase 7 testing on the phone (self-test runs and long playback). The Advanced engine writes each streamed song to a file once (3.8 MB for a 4-minute song in app.log, about 16 KB/s while playing), the same rate as the report's 14.4 KB/s average, so only near-continuous playback reaches the line. iOS took no action. On top, the shared handler rewrites the 8 KB settings file every 5 s while playing (Suggest upstream 10).
- **Data that grows:**
  - app.log is trimmed by Kermit at 1 MB × 3 files, plus error.log at 512 KB × 2.
  - The engine cache is capped at 100 MB (LRU; 64.5 MB now).
  - Coil's disk cache is Coil's default (18 MB, in `tmp/`, which iOS may purge; covers of downloads come back through the backfill).
  - `Caches/picked/<uuid>/` is removed once its file has been read (empty on the phone), and pre-restore copies keep the newest 3.
  - The AI lists are two overwritten files (0.7 MB); WebKit's caches (35 MB) and URLCache (12.5 MB) are system-managed.
  - Documents holds only the user's own 8.9 test backups.
  - Nothing is unbounded.
- **Size:** fonts 2.0 MB, drawables 0.4 MB, translations about 0.6 MB (1.2.0's new languages: about 40 KB), Compose resource accessors 4.25 MB of code. All shared or small; the binary is the size.
- **QuickJS objects built for iOS 26.5 under a 17.0 deployment target** (linker warning): the only device runs 27.3, and the port is personal. Worth knowing before raising or lowering the deployment target, nothing more.
- **Build time:** 35 min for the Release .ipa, nearly all the K/N Release link, with 8 GB of Gradle heap on a 16 GB Mac. Swap rose to 1.9 GB but free memory stayed ≥ 34%, so it isn't thrashing; the time is the optimiser. A Debug device link is 89 s and a composeApp recompile 30 s, so the Debug loop is about 2 min plus Xcode's part; nothing there worth a risky flag. The only candidate found is the experiment above.

## Security

| Item | Checked | Found | Severity |
|---|---|---|---|
| Stored credentials | Where the YouTube cookie, account rows and the Discord/Last.fm/lyrics tokens live; the file protection class | DataStore `cookie` and Room `GoogleAccountEntity.cache` in Application Support, as on Android. No entitlement, so iOS's default class, CompleteUntilFirstUserAuthentication, applies: readable after the first unlock since boot, which locked playback needs (Complete would break it). The sign-in web view's cookies are in WebKit's own store. Keychain would mean changing the shared DataStore/Room code, and would gain only exclusion from unencrypted Finder backups. | Fine as is |
| Logs | 16 saved app.log copies and the phone's current one, for cookies, tokens, PoTokens and signed URLs | Signed googlevideo URLs inside network error messages in Release (10.3). No cookie, SAPISID, Authorization header, visitor id or PoToken value. Release logs only Info and up. | Minor |
| Backups | Contents, and the pre-restore copies | A backup holds the sign-in cookie and the other tokens, as on Android, with no opt-out (Suggest upstream). Pre-restore copies sit in Documents (visible in Files > On My iPhone), keep the newest 3, and are protected like the rest of the container. A password would need a format Android can read. | Minor |
| Web views | JS bridges, navigation limits, CSP | PoToken view: one message handler taking three string kinds, `loadHTMLString` with CSP `default-src 'none'` (no network), no navigation. Sign-in view and session-refresh view: no JS bridge; the sign-in view can follow Google's links like a browser, but exposes nothing to them; the refresh view is destroyed after each use and runs only after an auth refusal, at most every 5 min. | Fine as is |
| QuickJS | Host bindings, limits, where the JS comes from | No host functions bound (only JS stubs for `document`, `navigator` and the like); evaluation timeout, memory limit and stack limit set. The code is YouTube's player.js over TLS. The two GitHub player-config tables only supply values checked against tight regexes (`^[A-Za-z0-9$_]{1,8}$` and similar) before any reach JS. Bundled engine: Bellard's QuickJS 2026-06-04 (the 2026 CVEs found are in quickjs-ng). | Fine as is |
| Files and zips | `../` in picked names and zip entries, zip bombs, oversized files | Picked files keep `lastPathComponent` (no `/`) under a new UUID folder. The Spotify unzip reads entries by name into memory, writing no paths. Restore extracts only fixed names, checks free space first, and stops at the declared size (zip bombs handled). `readPickedFile` and the Spotify unzip read the whole file into memory, so picking a multi-GB file would crash the app; Android does the same. | Minor (crash only, by the user's own pick) |
| Network | ATS exceptions, TLS checks | No `NSAppTransportSecurity` key; no `serverTrust` or challenge handler anywhere, so TLS is checked by the system. The lock-screen artwork upgrades `http://` to `https://`. | Fine as is |
| Self-test hooks in Release | What they can reach | Env vars need a debugger or devicectl launch of a development-signed app. Such a launch can already copy the whole container (cookie included) with `devicectl device copy from`, so the hooks add nothing to an attacker. They are also the measurement method. | Fine as is |
| Dependencies | 2026 CVEs for Ktor 3.6.0, okio 3.18.2, SQLite, QuickJS, Coil | Ktor: CVE-2026-123319 (HttpCookies domain check, fixed 3.6.1) reaches only `AppleMusicApi`'s cookie jar, which talks to Apple hosts only; CVE-2026-142045 (shared HttpCache) doesn't apply to a single-user app; the CIO CVEs don't apply (iOS uses Darwin). The bundled SQLite is 3.50.1 (source id 2025-06-06); the 2026 CVEs are in FTS5 and the session extension, which the app doesn't use. okio's CVE-2023-3635 was fixed in 3.4.0. QuickJS: above. Bumping Ktor to 3.6.2 and sqlite-bundled is shared (Suggest upstream). | Minor |
| Public repo history | Pushed `origin/ios-port` for keys, tokens and personal ids | No API secrets (every "lastfm" hit is a module list; the Google API key in the minters is YouTube's public web key, as in NewPipe). Commits use the noreply email. Older commits still hold the iPhone's UDID and the Personal Team ID (87a3fea3, removed in e4b8932b), and a LiveContainer bundle id with its team suffix (9d9d2d9f, e4b8932b). None is a credential (a Team ID is in every app it signs); removing them would mean rewriting and force-pushing the public history, tags included. | Minor (leave, unless you want the rewrite) |

## Suggest upstream

Shared-code findings and bugs this port found in the original app. None is changed on this branch except where noted.

1. **Paused full player redrew at 120 fps:** material3's wavy indicator animates whenever `waveSpeed > 0`, amplitude 0 included. Fixed here in shared `WavySeekBar.kt` (7.2c): app CPU went from 20.5 to 0.75 s/min paused, 0 frames.
2. **The playing full player redraws at about 150 frames/s:** 34 s/min of app CPU (57% of a core), 35–41% GPU, the same with or without lyrics. Drawing is 63% of it (Skia flush 24%, recording 18%; lyrics code 1%). The wavy seek bar's running wave is the per-frame animation while playing, and Compose on iOS repaints the whole screen for it. On Home while playing, 39 frames/s and 16.5 s/min (the 20/s position ticks), against 1.4 s/min paused. Suggest a lower frame rate for the wave and the progress (e.g. 30/s), or drawing them without invalidating the rest. **10.11 (2026-12-26): not a regression since 4.9.** "Without lyrics" here meant the lyrics page closed: Classic still shows the current line under the cover, which 4.9's ~39 fps scene ("no lyrics on screen") did not. Same scene and scene probe in the simulator (Classic, Standard, playing, lyrics page closed, ≥ 35 s in): 31bbbc75 (4.9, probe backported) 113–117 frames/s and 78–86 recompositions/s, HEAD 104–118 and 75–86. A song without synced lyrics (a "♪" line under the cover) on HEAD: 110–112 frames/s, ~80 recompositions/s, so the word sweep (`rememberSweepPlayhead`, `LyricMotion.kt`, a state written every frame) is not the only per-frame source; it was not pinned further. 4.9's 30 fps hint on the seek bar is still applied, but it can't lower the rate while anything else asks for every frame.
3. **VISIONOS refuses some visitor ids** (no playback on some installs): fixed here in 4.10 by replacing a refused visitor id.
4. **Skip silence does nothing on Android:** `MediaServiceHandlerImpl` reads `skipSilent` into a field it never uses, and nothing sets `skipSilenceEnabled`.
5. **Spotify file import fails with "List is empty":** `Track.toSongEntity` took `.last()` of an empty thumbnail list. Fixed here in shared `SpotifyImport.kt` (8.3), Android included.
6. **AppearanceTest fails** since Tokyo Night became a real theme (expected DEFAULT, was TOKYO_NIGHT; fails on 64223cb3 too).
7. **Java-only calls in shared code** (commonMain only compiles for Android upstream): AiFilter's `LongArray.binarySearch` (a plain loop here), SettingScreen's `java.time`/`NumberFormat` date and number formatting (`formatLocalDate`/`formatGrouped` here), and VisionOsFallbackTest's `java.io.IOException`.
8. **Signed URLs in log lines:** exception messages carry the failing URL with `sig=`/`pot=` into the file log on Android too, but Export and Report a bug already redact them (10.3 dropped). Only the App log screen's copy-one-line copies the line unredacted: `redactSecrets(line.render())` there (10.9).
9. **Stream fallback time budget:** on a bad network the client chain took 28 + 56 + 8 s (WEB_REMIX, VISIONOS, TVHTML5_SIMPLY) before giving up (2026-12-21 19:31–19:32). A total budget would fail faster and let the queue move on.
10. **Position saved every 5 s rewrites the whole settings file:** `mayBeSaveRecentPosition` is a DataStore edit, so every 5 s of playback writes the full `preferences_pb` (8 KB here). A Room row or a larger interval would cut the writes.
11. **Backups include the sign-in cookie with no opt-out:** a "leave out my sign-in" switch on Back up would make sharing a backup safe.
12. **Dependency bumps:** Ktor 3.6.0 → 3.6.2 (CVE-2026-123319, CVE-2026-142045; minor here), and androidx sqlite-bundled to a release with SQLite ≥ 3.54 (not reachable today: no FTS5 or sessions).
13. **For JetBrains (Compose Multiplatform 1.12.1):** an uncaught exception in `SurfaceMetalRedrawer.draw` ended the app on 2026-12-22. Report it once 10.1 logs the exception's text.
14. **For JetBrains (Compose Multiplatform 1.12.1): Skia's GPU cache is never trimmed on iOS** (10.2a). The Metal `DirectContext` keeps Skia's default 256 MB resource budget: 248 MB of textures and buffers after 60 s of scrolling covers, with 1.9 MB freed, kept while the app is locked. No purge on a memory warning or in the background, and no way to set a smaller budget. Skiko 0.150.1 binds only `DirectContext.resourceCacheLimit` (get/set), which is enough: lowering the limit purges down to it. The app can't do this itself (10.2c, dropped): `SurfaceMetalRedrawer.context` is private, and the app's draw code only gets a picture-recording canvas. Ask for a purge on a memory warning and on going to the background (e.g. drop the limit to 0 and restore it on the render queue), and a configurable budget, or a public hook to the `DirectContext`.

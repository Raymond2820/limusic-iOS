# Limusic for iOS (unofficial)

A personal, unofficial iOS port of [Limusic](https://github.com/SimoHypers/limusic-android) by SimoHypers, a YouTube Music
client built with Kotlin and Compose Multiplatform. Limusic itself started as a fork of
[SimpMusic](https://github.com/maxrave-dev/SimpMusic) by maxrave-dev.

> [!IMPORTANT]
> Limusic's developer does not support this port. Please don't ask him or the Limusic project for help with it.
> It's a personal project with no releases.

<p align="center">
  <img src="screenshots/home.jpg" height="500" alt="Home screen">
  <img src="screenshots/eq.jpg" height="500" alt="Equalizer">
</p>

| Classic | M3 Expressive | Immersive |
| :---: | :---: | :---: |
| <img src="screenshots/player-classic.jpg" width="250" alt="Classic player"> | <img src="screenshots/player-expressive.jpg" width="250" alt="M3 Expressive player"> | <img src="screenshots/player-immersive.jpg" width="250" alt="Immersive player"> |

## What works on iOS

- Home, search, and artist, album, playlist and mood pages
- Playback in the background, with the lock screen and Control Center
- Google sign-in, for your library, playlists and Liked Music
- Synced lyrics, including Japanese and Chinese romanization
- Downloads, which keep going in the background
- All three player styles: Classic, M3 Expressive and Immersive
- An AVAudioEngine-based audio engine (the default) with gapless playback, crossfade, a ten-band equalizer with
  AutoEq profiles, speed and pitch, and volume normalization. The plain AVPlayer engine can still be picked in Settings.
- Spotify playlist import, plus backup and restore. Backups move both ways between Android and iOS.

Out of scope: CarPlay, the home-screen widget, Cast/AirPlay, the QR scanner and the in-app updater. Music videos and
Material You colours aren't ported either.

## Building

You need a Mac with Xcode, [XcodeGen](https://github.com/yonaskolb/XcodeGen) (`brew install xcodegen`) and JDK 21.
The app targets iOS 17 or later, on iPhone only.

```bash
scripts/build-ipa.sh
```

This builds an unsigned Release `iosApp/build/ipa/Limusic.ipa`, with its dSYM beside it. A cold build is slow and
memory-hungry: if the Kotlin/Native link runs out of heap, run it again with `IPA_GRADLE_XMX=10g`.

Install the `.ipa` with whichever sideloading tool you use, which signs it with your own Apple ID or certificate. With
a free Apple ID, the app expires after 7 days unless it's re-signed.

For development, `cd iosApp && xcodegen generate` and open `iosApp.xcodeproj`. Notes on how the port works are in
[`docs/ios-notes.md`](../docs/ios-notes.md), and progress is in [`PROGRESS.md`](../PROGRESS.md).

## License

[GPL-3.0](../LICENSE), the same as Limusic and SimpMusic.

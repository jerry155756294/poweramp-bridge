# Poweramp Bridge

Control Poweramp on Android using a [MusicBee Remote](https://github.com/musicbeeremote/mbrc) controller.

**[Download the latest APK](https://github.com/jerry155756294/poweramp-bridge/releases/latest)**

Poweramp Bridge receives MusicBee Remote TCP/JSON commands and forwards them to Poweramp through the Poweramp API. It is an independent compatibility implementation, does not include MusicBee Remote sender source code, and is not affiliated with MusicBee Remote. The Android interface uses [Mochi Compose](https://github.com/feice11/mochi-compose).

## Features

- Playback controls, seeking, volume, repeat, shuffle, and ratings
- Lyrics, album covers, queues, playlists, library browsing, and radio-station discovery
- TCP connections and multicast discovery compatible with MusicBee Remote
- Connection status, diagnostics, and protocol/Poweramp event logs
- Foreground service for continued operation, subject to Android background restrictions

## Getting Started

1. Install the signed APK from the [latest release](https://github.com/jerry155756294/poweramp-bridge/releases/latest) and install Poweramp on the Android device.
2. Open Poweramp Bridge and start the Bridge from the **Connect** tab.
3. Enter the displayed IP address and TCP port in your MusicBee Remote controller.
4. Grant Poweramp data access when prompted and keep the foreground-service notification enabled.

The controller must be able to reach the Android device over a LAN or another reachable network (such as Tailscale). For screen-off use, some devices require unrestricted battery use or background/auto-launch permissions.

## Development

Requires **JDK 17**, **Android SDK Platform 36**, and **Build Tools 36.0.0**.

```bash
./gradlew --no-daemon compileDebugKotlin
./gradlew --no-daemon testDebugUnitTest
```

On Windows, use `gradlew.bat` instead of `./gradlew`. GitHub Actions builds signed release APK and AAB artifacts. JVM tests do not replace testing with a real MusicBee Remote controller and Poweramp.

## License

MIT. See [LICENSE](LICENSE).

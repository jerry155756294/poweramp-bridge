# Poweramp Bridge

[Download the latest release](https://github.com/jerry155756294/poweramp-bridge/releases/latest)

## Introduction

Poweramp Bridge is an Android receiver that lets a MusicBee Remote sender control Poweramp through the Poweramp API.

The app reimplements and stays compatible with the [MusicBee Remote](https://github.com/musicbeeremote/mbrc) TCP/JSON protocol. It is an independent implementation and does not include the sender's source code. The Android UI uses [Mochi Compose](https://github.com/feice11/mochi-compose).

## Features

- Playback, seeking, volume, repeat, shuffle, ratings, lyrics, covers, queues, and playlists
- Poweramp-backed library browsing, queue data, playlist data, and radio-station discovery
- TCP listener and multicast discovery responder for MusicBee Remote
- Connection status, diagnostics, and logcat evidence for protocol, command, Poweramp, and disconnect events
- Foreground service support for continued operation when the screen is off, subject to Android and device battery settings

## Getting Started

1. Download and install the signed APK from the [latest release](https://github.com/jerry155756294/poweramp-bridge/releases/latest)
2. Install Poweramp on the receiver device
3. Open Poweramp Bridge, switch to Connect, and start Bridge
4. Enter the displayed IP address and TCP port in the MusicBee Remote controller
5. Grant Poweramp data access when prompted and keep the foreground-service notification enabled

The receiver and sender must be able to reach each other over the same LAN or through a reachable network tunneling service. Screen-off operation may require unrestricted battery use, background activity, or auto-launch permissions on some devices.

## Development

Build requirements:

- JDK 17
- Android SDK Platform 36
- Android Build Tools 36.0.0

Compile and run the focused JVM tests:

```bash
./gradlew --no-daemon compileDebugKotlin
./gradlew --no-daemon testDebugUnitTest
```

On Windows, use `gradlew.bat` in place of `./gradlew`. GitHub Actions is the release build path and produces the signed APK and AAB.

## License

This project is licensed under the MIT License. See [LICENSE](LICENSE).

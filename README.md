# Poweramp Bridge

`poweramp-bridge` is an Android receiver for the MusicBee Remote TCP/JSON protocol. It sends those commands to Poweramp through the Poweramp API, so an existing [MusicBee Remote](https://github.com/musicbeeremote/mbrc) sender can control Poweramp with little or no change on the sender side.

This is an independent compatibility implementation. It does not include or reuse the MusicBee Remote sender source code and is not affiliated with MusicBee Remote.

## Current capabilities

- Runs as a foreground Android receiver with a TCP MusicBee Remote listener and multicast discovery responder.
- Supports the protocol v4 handshake with one logical sender, one broadcast socket, and short-lived request and probe sockets.
- Handles playback, seeking, volume, repeat, shuffle, ratings, lyrics, covers, queues, and playlists.
- Provides Poweramp-backed library browsing, queue data, playlist data, and radio-station discovery.
- Shows connection status, diagnostics, and logcat evidence for protocol, command, Poweramp, and disconnect events.

## Local setup

Build requirements:

- JDK 17.
- Android SDK Platform 36 and Build Tools 36.0.0.
- An Android 8.0/API 26 or newer device or emulator for runtime testing.
- Poweramp installed on the receiver device for end-to-end testing. The JVM tests do not require a device or Poweramp.

The app uses application id `com.jerry155756294.powerampbridge`, targets Android 36, and defaults to version `1.0.1` with version code `3` unless Gradle properties override them.

Build and install a debug APK locally:

```bash
./gradlew --no-daemon compileDebugKotlin
./gradlew --no-daemon assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows, use `gradlew.bat` in place of `./gradlew`.

On first launch, open the Connect tab, start Bridge, and give the MusicBee Remote controller the IP address and TCP port shown by the app. For a Poweramp end-to-end check, request Poweramp data access from the app, keep the foreground-service notification enabled, and confirm that the receiver and sender are on a reachable LAN or Tailscale network. When testing with the screen off, allow unrestricted battery use. Some OEMs also require background activity and auto-launch to be enabled.

## Testing

The focused local validation commands are:

```bash
./gradlew --no-daemon compileDebugKotlin
./gradlew --no-daemon testDebugUnitTest
```

The unit suite covers protocol encoding and decoding, handshake and socket roles, single-sender ownership, reconnect behavior, queue insertion semantics, state projection, diagnostics, network-address selection, and the restart and probe regressions. The `android-ci.yml` workflow runs the same compile and JVM test gates on GitHub Actions. Non-pull-request runs also assemble and sign `poweramp-bridge-release-apk` and `poweramp-bridge-release-aab`; pull requests upload `poweramp-bridge-pr-debug-apk`.

JVM tests do not prove a live sender-to-Poweramp session. A runtime check should separately record sender emission, bridge receipt, Poweramp dispatch, observed playback state, one broadcast socket plus short-lived request and probe sockets, same-sender reconnect, and screen-off behavior. Queue, radio, library, and cover compatibility still need broader real-sender verification.

## Development with Codex and GPT-5.6

The submission-period work used Codex with GPT-5.6 in a test-first loop. The process was to inspect a failure or protocol trace, add a focused regression, make the smallest fix, then stabilize the test environment and rerun the JVM suite. The repository commits show the implementation history:

- `4ea5ce7` kept the foreground receiver available with a connected-device service type, CPU and Wi-Fi runtime locks, and battery-optimization guidance for screen-off operation.
- `3bb1289` refined the connection-first UI, network-address selection, and state tests so the address and service state appear before diagnostics.
- `5ae674e` bounded `verifyconnection` probe sockets with a named idle timeout and routed an already-running Bridge restart through the explicit restart action.
- `a637426`, `e37df29`, and `a3ff09b` made those regressions reproducible on the JVM instead of treating an unstable local test environment as product behavior.

The main Codex thread's `/feedback` Session ID is required for the final Devpost form and is intentionally left as an input in [`submission/JUDGE_CHECKLIST.md`](submission/JUDGE_CHECKLIST.md).

## Compatibility boundaries

- Queue, radio, library, and cover paths are implemented but still need broad real-sender verification.
- Sender UI behavior and bridge execution are diagnosed separately. A shell payload or receiver log can prove the bridge path even when a sender UI action does not emit its expected command.
- Multi-sender coordination, shared-token authentication, and full MusicBee feature parity are outside the current scope.

## Same-device media-session caveat

On some Android builds, a same-device sender or SystemUI MediaSession can take media-button priority and cause Poweramp to receive `pause`. Treat this as a device media-session arbitration issue until receiver protocol and Poweramp logs show that a bridge command caused it.

## Build artifacts

GitHub Actions is the authoritative build path when CI output is requested.

- Workflow: `.github/workflows/android-ci.yml`
- Push/manual CI artifacts: `poweramp-bridge-release-apk`, `poweramp-bridge-release-aab`
- Pull-request validation artifact: `poweramp-bridge-pr-debug-apk`
- Manual release workflow: `.github/workflows/android-release.yml`

Use a signed release APK for installation or updates. The pull-request debug APK is for validation only and is not a stable update target.

## License

This project is licensed under the MIT License. See [LICENSE](LICENSE).

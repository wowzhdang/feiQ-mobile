# FeiQ Android LAN

An Android client that joins an existing FeiQ / IPMsg LAN chat network.

This project lets an Android phone behave like another FeiQ-compatible node on the same local network. The current app focuses on LAN discovery, text chat, and basic file transfer with desktop FeiQ clients.

## Status

- Native Android app in Java
- Package name: `com.local.feiqandroid`
- Current version: `0.1.0`
- Tested build flow on Windows with PowerShell
- Protocol self-test passes
- Debug APK build passes

## Features

- Discover FeiQ / IPMsg peers on the local network
- Broadcast Android device presence
- Send text messages from Android to desktop FeiQ
- Receive text messages from desktop FeiQ
- Send files from Android to desktop FeiQ
- Receive files from desktop FeiQ
- WeChat-style mobile UI with tabs for messages, devices, files, and logs
- In-app search across messages, devices, files, and logs

## Screenshots

- Main UI: [docs/screenshots/current-ui.png](docs/screenshots/current-ui.png)
- Search: [docs/screenshots/search-real-current.png](docs/screenshots/search-real-current.png)
- Chat layout: [docs/screenshots/app-chat-ui.png](docs/screenshots/app-chat-ui.png)
- Insets fix: [docs/screenshots/insets-fixed-current.png](docs/screenshots/insets-fixed-current.png)

More screenshots are stored in [docs/screenshots](docs/screenshots).

## Requirements

- Windows PowerShell
- JDK 17
- Android SDK with platform tools
- Android SDK platform 35

The repository now includes the Gradle wrapper, so you do not need a globally installed Gradle.

## Quick Start

1. Clone the repository.
2. Make sure `JAVA_HOME` points to a JDK 17 installation.
3. Make sure `ANDROID_HOME` or `ANDROID_SDK_ROOT` points to your Android SDK.
4. Build the debug APK:

```powershell
.\gradlew.bat assembleDebug
```

5. Or use the helper script:

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\build-debug-apk.ps1
```

## Protocol Test

Run the protocol self-test:

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\test-protocol.ps1
```

Expected output:

```text
ProtocolSelfTest OK
```

## APK Output

```text
app\build\outputs\apk\debug\app-debug.apk
```

## Project Structure

```text
app/               Android app source
docs/demo/         Early HTML demo and icon preview
docs/dev/          Design notes and implementation plan
docs/archive/      Historical handoff notes
docs/screenshots/  UI screenshots and visual verification material
tests/             Protocol self-test
tools/             PowerShell helper scripts
```

## Known Limits

- Chat history is mainly in-memory and not yet durable across restarts
- File transfer status can still be made more precise
- Device online/offline status is still fairly simple
- The app is focused on LAN communication and is not a cloud chat client

## Development Notes

- Main UI: [app/src/main/java/com/local/feiqandroid/MainActivity.java](app/src/main/java/com/local/feiqandroid/MainActivity.java)
- Network and protocol handling: [app/src/main/java/com/local/feiqandroid/net/LanNode.java](app/src/main/java/com/local/feiqandroid/net/LanNode.java)
- File transfer server: [app/src/main/java/com/local/feiqandroid/net/FileTransferServer.java](app/src/main/java/com/local/feiqandroid/net/FileTransferServer.java)
- Protocol self-test: [tests/ProtocolSelfTest.java](tests/ProtocolSelfTest.java)

Design notes live in [docs/dev](docs/dev).

## Contributing

Contribution guidance is in [CONTRIBUTING.md](CONTRIBUTING.md).

## License

No open-source license has been chosen yet. Please add a license before publishing the repository publicly.

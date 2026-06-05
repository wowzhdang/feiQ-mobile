# FeiQ Android LAN

An Android client that joins an existing FeiQ / IPMsg LAN chat network.

让 Android 手机像一台真正的飞秋客户端一样加入局域网。

This project turns an Android phone into a FeiQ / IPMsg-compatible LAN node so it can discover desktop peers, exchange text messages, and transfer files on the same local network.

> 基于飞Q生态与 IPMsg 协议做的 Android 兼容增强实现，向飞Q致敬。

[![MIT License](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android-3DDC84.svg)](https://developer.android.com/)
[![Protocol](https://img.shields.io/badge/protocol-FeiQ%20%2F%20IPMsg-blue.svg)](README.md)

![Latest UI](docs/screenshots/search-real-current.png)

## 项目关系

- 飞Q官网：<http://www.feiq18.com>
- 本项目不是飞Q官方客户端，也不隶属于飞Q官方
- 本项目面向 Android，目标是兼容 FeiQ / IPMsg 局域网通信，并在移动端交互上做增强
- 它保留飞Q那种轻量、直接、局域网优先的体验，同时补上更适合手机的聊天与文件交互界面

## Tribute

This repository is built with respect for the original FeiQ workflow and the wider IPMsg ecosystem. It is not trying to replace FeiQ itself. Instead, it extends that LAN-first communication model onto Android and adapts it to a mobile form factor.

## Why

FeiQ and IPMsg still work well inside local networks, but they are mostly desktop-first. This repository explores a practical Android client that can join that same LAN messaging world without turning it into a cloud chat service or a browser bridge.

## Highlights

- Join an existing FeiQ / IPMsg LAN as a real Android client
- Exchange messages and files directly with Windows FeiQ clients on the same LAN
- Discover desktop peers on the local network
- Exchange text messages with desktop FeiQ clients
- Send and receive files
- Use it in office LAN environments to move files between phone, PC, and coworkers without routing everything through WeChat
- Use a mobile-first UI inspired by familiar chat apps
- Keep the implementation simple: native Android app, Java, no heavy UI framework

## 中文简介

这是一个面向 Android 的飞Q / IPMsg 兼容客户端项目。它参考飞Q的使用方式，遵循局域网通信思路，重点实现移动端设备发现、文字聊天和文件互传。

如果你熟悉 Windows 上的飞Q，可以把它理解成一个“能加入现有飞Q局域网、但更适合手机使用”的增强版本。这个项目的出发点不是重做一个云 IM，而是把飞Q那种在办公室、宿舍、实验室等局域网环境里非常高效的协作体验延续到 Android 设备上。

手机和局域网内 Windows 版飞Q可以直接互发消息、互传文件，不需要再绕微信、企业微信之类的中转通道。对于办公局域网场景，它更适合用来在手机、电脑、同事之间快速传资料、截图、文档，减少聊天软件中转和本地硬盘重复落地带来的空间占用。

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

![Latest UI](docs/screenshots/search-real-current.png)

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

## Roadmap

- Persist chat history across app restarts
- Improve file transfer success and failure feedback
- Refine online/offline detection
- Polish tabs, unread states, and transfer progress UI

## Development Notes

- Main UI: [app/src/main/java/com/local/feiqandroid/MainActivity.java](app/src/main/java/com/local/feiqandroid/MainActivity.java)
- Network and protocol handling: [app/src/main/java/com/local/feiqandroid/net/LanNode.java](app/src/main/java/com/local/feiqandroid/net/LanNode.java)
- File transfer server: [app/src/main/java/com/local/feiqandroid/net/FileTransferServer.java](app/src/main/java/com/local/feiqandroid/net/FileTransferServer.java)
- Protocol self-test: [tests/ProtocolSelfTest.java](tests/ProtocolSelfTest.java)

Design notes live in [docs/dev](docs/dev).

## Contributing

Contribution guidance is in [CONTRIBUTING.md](CONTRIBUTING.md).

## License

This project is released under the [MIT License](LICENSE).

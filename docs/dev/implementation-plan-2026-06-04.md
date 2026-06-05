# FeiQ Android LAN Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Create a first Android APK that can join a FeiQ/IPMsg LAN as a phone node for presence discovery and text messaging.

**Architecture:** The protocol encoder/decoder is pure Java and testable with the Android Studio JBR. The Android layer binds UDP port `2425`, broadcasts presence, maintains a peer list, and displays received messages in a simple Activity.

**Tech Stack:** Java, Android Gradle Plugin, Android SDK, raw UDP sockets, IPMsg-compatible packet format.

---

### File Structure

- Create: `D:\codex-本机相关\feiq-android-lan\settings.gradle`
- Create: `D:\codex-本机相关\feiq-android-lan\build.gradle`
- Create: `D:\codex-本机相关\feiq-android-lan\app\build.gradle`
- Create: `D:\codex-本机相关\feiq-android-lan\app\src\main\AndroidManifest.xml`
- Create: `D:\codex-本机相关\feiq-android-lan\app\src\main\java\com\local\feiqandroid\protocol\*.java`
- Create: `D:\codex-本机相关\feiq-android-lan\app\src\main\java\com\local\feiqandroid\net\*.java`
- Create: `D:\codex-本机相关\feiq-android-lan\app\src\main\java\com\local\feiqandroid\MainActivity.java`
- Create: `D:\codex-本机相关\feiq-android-lan\tests\ProtocolSelfTest.java`
- Create: `D:\codex-本机相关\feiq-android-lan\tools\test-protocol.ps1`
- Create: `D:\codex-本机相关\feiq-android-lan\tools\build-debug-apk.ps1`
- Create: `D:\codex-本机相关\feiq-android-lan\README.md`

### Task 1: Protocol tests

- [x] Write `tests\ProtocolSelfTest.java` against desired APIs.
- [x] Run `tools\test-protocol.ps1`.
- [x] Verify it fails because protocol classes do not exist.

### Task 2: Protocol core

- [x] Implement `IpMsgConstants`, `IpMsgPacket`, `IpMsgCodec`, and `Peer`.
- [x] Run `tools\test-protocol.ps1`.
- [x] Verify protocol tests pass.

### Task 3: Android project

- [x] Add Gradle settings and app module.
- [x] Add Android manifest permissions.
- [x] Add `LanNode` UDP listener/sender.
- [x] Add `MainActivity` UI.

### Task 4: Build verification

- [x] Run `tools\build-debug-apk.ps1`.
- [x] Verify `app\build\outputs\apk\debug\app-debug.apk` exists.
- [x] Document install/test steps.

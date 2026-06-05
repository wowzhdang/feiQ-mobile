# FeiQ Android LAN Design

## Goal

Build an Android app that joins the same LAN as two existing FeiQ desktop clients as a third IPMsg/FeiQ-compatible node.

## MVP scope

The first APK supports:

- Android phone announces itself on LAN UDP port `2425`.
- Android phone receives FeiQ/IPMsg presence packets.
- Android phone replies to desktop presence packets.
- Android phone sends text messages to discovered desktop FeiQ peers.
- Android phone receives text messages from desktop FeiQ peers.

File transfer is intentionally kept for phase 2 because IPMsg file exchange adds TCP file negotiation, file metadata, and storage picker work.

## Architecture

- Android app written in Java with no external UI dependencies.
- `protocol` package contains pure Java IPMsg packet encoding/decoding and constants.
- `net` package owns UDP socket, LAN broadcast, peer table, receive loop, and ACK packets.
- `MainActivity` is a simple UI for peer list, log, message input, and send/refresh buttons.

## Protocol

IPMsg packets use:

```text
version:packetNo:userName:hostName:commandNo:additionalSection
```

MVP commands:

- `BR_ENTRY` for online announcement.
- `ANSENTRY` for online response.
- `SENDMSG | SENDCHECKOPT` for text message.
- `RECVMSG` for message acknowledgement.

Default port: `2425`.

## Android constraints

- The app uses raw UDP sockets; a browser/PWA cannot replace it.
- The app requests network/Wi-Fi permissions and a multicast lock to improve LAN broadcast receive reliability.
- For MVP reliability, the listener runs while the app is open. A foreground service can be added later for always-on background operation.

## Local build environment

- Android SDK: `C:\Users\lige\AppData\Local\Android\Sdk`
- Android Studio JBR: `C:\Program Files\Android\Android Studio\jbr`
- Gradle distribution cache: `C:\Users\lige\.gradle\wrapper\dists\gradle-8.14.3-bin\40dfek2kz346l18gf9ltjsnyd\gradle-8.14.3`


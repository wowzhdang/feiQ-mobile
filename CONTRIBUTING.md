# Contributing

Thanks for taking a look at this project.

## Before You Start

- Use JDK 17
- Use an Android SDK that includes platform 35
- Set `JAVA_HOME`
- Set `ANDROID_HOME` or `ANDROID_SDK_ROOT`

The repo includes `gradlew.bat`, so a separate Gradle install is optional.

## Local Checks

Build the debug APK:

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\build-debug-apk.ps1
```

Run the protocol self-test:

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\test-protocol.ps1
```

## Pull Requests

- Keep changes focused
- Include a short description of what changed and why
- Mention how you verified the change
- Add screenshots when the UI changes

## Good First Areas

- Chat history persistence
- Better file transfer status feedback
- Device online/offline accuracy
- UI polish for tabs, unread states, and progress feedback

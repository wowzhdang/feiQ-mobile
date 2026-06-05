$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot

function Resolve-GradleCommand {
  $wrapper = Join-Path $ProjectRoot "gradlew.bat"
  if (Test-Path -LiteralPath $wrapper) {
    return $wrapper
  }

  foreach ($name in @("gradle.bat", "gradle")) {
    $cmd = Get-Command $name -ErrorAction SilentlyContinue
    if ($cmd) {
      return $cmd.Source
    }
  }

  throw "Gradle wrapper not found and no Gradle executable is available on PATH."
}

function Initialize-JavaAndAndroidSdk {
  if (-not $env:JAVA_HOME) {
    $androidStudioJbr = "C:\Program Files\Android\Android Studio\jbr"
    if (Test-Path -LiteralPath $androidStudioJbr) {
      $env:JAVA_HOME = $androidStudioJbr
    }
  }

  if (-not $env:ANDROID_HOME -and -not $env:ANDROID_SDK_ROOT) {
    $defaultSdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
    if (Test-Path -LiteralPath $defaultSdk) {
      $env:ANDROID_HOME = $defaultSdk
      $env:ANDROID_SDK_ROOT = $defaultSdk
    }
  } elseif ($env:ANDROID_HOME -and -not $env:ANDROID_SDK_ROOT) {
    $env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
  } elseif ($env:ANDROID_SDK_ROOT -and -not $env:ANDROID_HOME) {
    $env:ANDROID_HOME = $env:ANDROID_SDK_ROOT
  }

  if ($env:JAVA_HOME) {
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
  }

  if ($env:ANDROID_HOME) {
    $platformTools = Join-Path $env:ANDROID_HOME "platform-tools"
    if (Test-Path -LiteralPath $platformTools) {
      $env:Path = "$platformTools;$env:Path"
    }
  }
}

Initialize-JavaAndAndroidSdk
$Gradle = Resolve-GradleCommand

Push-Location $ProjectRoot
try {
  & $Gradle --no-daemon assembleDebug
  if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally {
  Pop-Location
}

$Apk = Join-Path $ProjectRoot "app\build\outputs\apk\debug\app-debug.apk"
if (-not (Test-Path $Apk)) {
  throw "APK not found: $Apk"
}
Write-Host "APK: $Apk"

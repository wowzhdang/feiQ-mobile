$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot

function Resolve-JavaTool {
  param(
    [Parameter(Mandatory = $true)]
    [string]$ToolName
  )

  if ($env:JAVA_HOME) {
    $candidate = Join-Path $env:JAVA_HOME "bin\$ToolName"
    if (Test-Path -LiteralPath $candidate) {
      return $candidate
    }
  }

  $androidStudioJbr = "C:\Program Files\Android\Android Studio\jbr\bin\$ToolName"
  if (Test-Path -LiteralPath $androidStudioJbr) {
    return $androidStudioJbr
  }

  $cmd = Get-Command $ToolName -ErrorAction SilentlyContinue
  if ($cmd) {
    return $cmd.Source
  }

  throw "$ToolName not found. Set JAVA_HOME to a JDK 17 installation or install Android Studio."
}

$Javac = Resolve-JavaTool -ToolName "javac.exe"
$Java = Resolve-JavaTool -ToolName "java.exe"
$OutDir = Join-Path $ProjectRoot "build\protocol-test"
Remove-Item -LiteralPath $OutDir -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

$Sources = @()
$MainJava = Join-Path $ProjectRoot "app\src\main\java"
if (Test-Path $MainJava) {
  $Sources += Get-ChildItem -LiteralPath $MainJava -Recurse -Filter "*.java" | Where-Object { $_.FullName -match "\\protocol\\" } | ForEach-Object { $_.FullName }
}
$Sources += Join-Path $ProjectRoot "tests\ProtocolSelfTest.java"

& $Javac -encoding UTF-8 -d $OutDir @Sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $Java -cp $OutDir ProtocolSelfTest
exit $LASTEXITCODE

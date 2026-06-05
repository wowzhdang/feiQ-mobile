$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$Javac = "C:\Program Files\Android\Android Studio\jbr\bin\javac.exe"
$Java = "C:\Program Files\Android\Android Studio\jbr\bin\java.exe"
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

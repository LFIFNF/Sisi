param([switch]$Offline)

$ErrorActionPreference = 'Stop'
$gradleArgs = @(
    ':app:testDebugUnitTest',
    ':app:lintDebug',
    ':app:assembleDebug',
    ':app:assembleDebugAndroidTest'
)
if ($Offline) { $gradleArgs = @('--offline') + $gradleArgs }

Push-Location (Join-Path $PSScriptRoot '..')
try {
    & .\gradlew.bat @gradleArgs
    if ($LASTEXITCODE -ne 0) {
        throw "Debug verification failed with exit code $LASTEXITCODE."
    }
} finally {
    Pop-Location
}

param(
    [Parameter(Mandatory)][ValidatePattern('^emulator-\d+$')][string]$EmulatorSerial,
    [ValidateRange(1, 20)][int]$Samples = 5,
    [string]$AdbPath = "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"
)

$ErrorActionPreference = 'Stop'
function Invoke-TargetAdb {
    & $AdbPath -s $EmulatorSerial @args
    if ($LASTEXITCODE -ne 0) { throw "ADB failed with exit code $LASTEXITCODE." }
}

$isEmulator = Invoke-TargetAdb shell getprop ro.kernel.qemu
if ($isEmulator -ne '1') { throw 'Select an isolated Android emulator.' }

foreach ($sample in 0..$Samples) {
    Invoke-TargetAdb shell am force-stop app.sishi
    $launch = Invoke-TargetAdb shell am start -W -n app.sishi/.MainActivity
    $raw = $launch -join "`n"
    if ($raw -notmatch '(?m)^Status:\s+ok\s*$' -or
        $raw -notmatch '(?m)^LaunchState:\s+COLD\s*$' -or
        $raw -notmatch '(?m)^TotalTime:\s+(\d+)') {
        throw "Expected a successful cold launch. Output: $raw"
    }
    if ($sample -gt 0) {
        [pscustomobject]@{ Sample = $sample; TotalTimeMs = [int]$Matches[1] }
    }
}

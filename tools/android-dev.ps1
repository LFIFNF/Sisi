param(
    [ValidateSet('Start', 'Run', 'Devices', 'Stop')]
    [string]$Action = 'Start'
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$sdkLine = Get-Content (Join-Path $projectRoot 'local.properties') | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
if (-not $sdkLine) { throw 'Configure sdk.dir in local.properties first.' }
$sdk = ($sdkLine.Substring(8).Replace('\:', ':').Replace('\\', '\'))
$emulator = Join-Path $sdk 'emulator\emulator.exe'
$adb = Join-Path $sdk 'platform-tools\adb.exe'
$env:ANDROID_HOME = $sdk
$env:ANDROID_AVD_HOME = Join-Path $projectRoot '.android-local\avd'
$avdName = 'Sishi_API_36_1'
$serial = 'emulator-5580'

function Invoke-Adb {
    & $adb @args
    if ($LASTEXITCODE -ne 0) { throw "adb failed: $args" }
}

if ($Action -eq 'Devices') { Invoke-Adb devices -l; exit 0 }
if ($Action -eq 'Stop') { Invoke-Adb -s $serial emu kill; exit 0 }

$image = Join-Path $sdk 'system-images\android-36.1\google_apis_playstore\x86_64'
if (-not (Test-Path (Join-Path $image 'system.img'))) { throw "System image missing: $image" }
$avdDirectory = Join-Path $env:ANDROID_AVD_HOME "$avdName.avd"
if (-not (Test-Path (Join-Path $avdDirectory 'config.ini'))) {
    New-Item -ItemType Directory -Force $avdDirectory | Out-Null
    @"
avd.ini.encoding=UTF-8
path=$avdDirectory
target=android-36.1
"@ | Set-Content (Join-Path $env:ANDROID_AVD_HOME "$avdName.ini") -Encoding ASCII
    @"
AvdId=$avdName
avd.ini.displayname=Sishi Android 36.1
abi.type=x86_64
hw.cpu.arch=x86_64
hw.cpu.ncore=4
hw.ramSize=2048
hw.lcd.width=1080
hw.lcd.height=1920
hw.lcd.density=420
hw.keyboard=yes
hw.gpu.enabled=yes
hw.gpu.mode=auto
hw.mainKeys=no
hw.sensors.orientation=yes
hw.sensors.proximity=yes
disk.dataPartition.size=4G
image.sysdir.1=$image\
tag.id=google_apis_playstore
tag.display=Google Play
PlayStore.enabled=true
showDeviceFrame=no
"@ | Set-Content (Join-Path $avdDirectory 'config.ini') -Encoding ASCII
}

Invoke-Adb start-server
$devices = & $adb devices
if ($devices -match "(?m)^$serial\s") {
    $runningName = & $adb -s $serial emu avd name
    if ($runningName -notcontains $avdName) { throw "Port 5580 is occupied by another emulator: $runningName" }
} else {
    $logDirectory = Join-Path $projectRoot '.android-local'
    Start-Process -FilePath $emulator -ArgumentList @('-avd', $avdName, '-port', '5580', '-no-boot-anim') -WindowStyle Hidden -RedirectStandardOutput (Join-Path $logDirectory 'emulator.log') -RedirectStandardError (Join-Path $logDirectory 'emulator-error.log') | Out-Null
}
Write-Host 'Waiting for Android to finish booting...'
$deadline = (Get-Date).AddMinutes(4)
do {
    $ErrorActionPreference = 'Continue'
    $booted = & $adb -s $serial shell getprop sys.boot_completed 2>$null
    $ErrorActionPreference = 'Stop'
    if ($booted -eq '1') { break }
    Start-Sleep -Seconds 2
} while ((Get-Date) -lt $deadline)
if ($booted -ne '1') { throw 'Emulator boot timed out. Check .android-local/emulator*.log.' }
Write-Host "Android is ready: $serial"

if ($Action -eq 'Run') {
    Push-Location $projectRoot
    try {
        & .\gradlew.bat :app:assembleDebug
        if ($LASTEXITCODE -ne 0) { throw 'Gradle build failed.' }
        Invoke-Adb -s $serial install -r (Join-Path $projectRoot 'app\build\outputs\apk\debug\app-debug.apk')
        Invoke-Adb -s $serial shell am start -n app.sishi/.MainActivity
    } finally { Pop-Location }
}

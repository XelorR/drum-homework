# Build Drum Homework APK on Windows 10/11. No admin rights needed.
#   build.cmd            -> downloads what is missing (once), builds dist\drum-homework.apk
#   build.cmd --install  -> also installs to a USB-connected phone via adb
# Keep it ASCII and compatible with Windows PowerShell 5.1.

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'   # the progress bar makes downloads many times slower
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
Add-Type -AssemblyName System.IO.Compression.FileSystem

$GradleVersion = '8.10.2'
$CmdlineToolsVersion = '11076708'
$Root = $PSScriptRoot
$Tools = Join-Path $Root '.tools'

function Log($message) { Write-Host "`n==> $message" -ForegroundColor Magenta }
function Die($message) { Write-Host "Error: $message" -ForegroundColor Red; exit 1 }

$Install = $false
foreach ($a in $args) {
    if ($a -eq '--install' -or $a -eq '-install') { $Install = $true }
    else { Die "usage: build.cmd [--install]" }
}

# The Android build tools break on non-English characters in paths
if ($Root -match '[^\x00-\x7F]') { Die "move the project to a folder with English letters only, e.g. C:\dev\drum-homework" }
$Sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
if ($Sdk -match '[^\x00-\x7F]') { Die "the SDK path '$Sdk' has non-English letters. Set ANDROID_HOME to another folder, e.g. C:\dev\android-sdk" }

New-Item -ItemType Directory -Force $Tools | Out-Null
Set-Location $Root

# Downloads a zip and unpacks it into a new folder $destination; a broken run leaves nothing half-done
function Get-Zip($url, $destination) {
    $zip = Join-Path $Tools 'download.zip'
    $tmp = Join-Path $Tools 'unpack'
    if (Test-Path $tmp) { Remove-Item -Recurse -Force $tmp }
    Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $zip
    [IO.Compression.ZipFile]::ExtractToDirectory($zip, $tmp)
    if (Test-Path $destination) { Remove-Item -Recurse -Force $destination }
    New-Item -ItemType Directory -Force (Split-Path $destination) | Out-Null
    Move-Item $tmp $destination
    Remove-Item $zip
}

# 1. A JDK that both Gradle and the Android plugin accept: 17 to 21
function Test-Jdk($path) {
    if (-not $path) { return $false }
    $javac = Join-Path $path 'bin\javac.exe'
    if (-not (Test-Path $javac) -or -not (Test-Path (Join-Path $path 'bin\jlink.exe'))) { return $false }
    if ("$(& $javac -version)" -notmatch 'javac (\d+)') { return $false }
    $v = [int]$Matches[1]
    return ($v -ge 17 -and $v -le 21)
}

function Find-Jdk {
    $candidates = @($env:JAVA_HOME)
    $patterns = @(
        (Join-Path $Tools 'jdk\*'),
        "$env:ProgramFiles\Eclipse Adoptium\*",
        "$env:ProgramFiles\Microsoft\jdk*",
        "$env:ProgramFiles\Java\*",
        "$env:ProgramFiles\Android\Android Studio\jbr"
    )
    foreach ($p in $patterns) {
        $candidates += Get-Item -Path $p -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }
    }
    foreach ($c in $candidates) { if (Test-Jdk $c) { return $c } }
    return $null
}

$Jdk = Find-Jdk
if (-not $Jdk) {
    Log "Downloading Temurin JDK 17 to $Tools\jdk"
    Get-Zip 'https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse' (Join-Path $Tools 'jdk')
    $Jdk = Find-Jdk
    if (-not $Jdk) { Die "no working JDK 17-21 found" }
}
$env:JAVA_HOME = $Jdk
$env:Path = "$Jdk\bin;$env:Path"
Log "Using JDK: $Jdk"

# 2. Gradle (pinned, local to repo)
$GradleHome = Join-Path $Tools "gradle-$GradleVersion"
$Gradle = Join-Path $GradleHome 'bin\gradle.bat'
if (-not (Test-Path $Gradle)) {
    Log "Downloading Gradle $GradleVersion"
    $unpacked = Join-Path $Tools 'gradle-dist'
    Get-Zip "https://services.gradle.org/distributions/gradle-$GradleVersion-bin.zip" $unpacked
    if (Test-Path $GradleHome) { Remove-Item -Recurse -Force $GradleHome }
    Move-Item (Join-Path $unpacked "gradle-$GradleVersion") $GradleHome
    Remove-Item -Recurse -Force $unpacked
}

# 3. Android SDK
$SdkManager = Join-Path $Sdk 'cmdline-tools\latest\bin\sdkmanager.bat'
if (-not (Test-Path $SdkManager)) {
    Log "Downloading Android command-line tools to $Sdk"
    $unpacked = Join-Path $Tools 'cmdline'
    Get-Zip "https://dl.google.com/android/repository/commandlinetools-win-${CmdlineToolsVersion}_latest.zip" $unpacked
    $latest = Join-Path $Sdk 'cmdline-tools\latest'
    if (Test-Path $latest) { Remove-Item -Recurse -Force $latest }
    New-Item -ItemType Directory -Force (Split-Path $latest) | Out-Null
    Move-Item (Join-Path $unpacked 'cmdline-tools') $latest
    Remove-Item -Recurse -Force $unpacked
}
$env:ANDROID_HOME = $Sdk
$Adb = Join-Path $Sdk 'platform-tools\adb.exe'
if (-not (Test-Path "$Sdk\platforms\android-35") -or -not (Test-Path "$Sdk\build-tools\35.0.0") -or -not (Test-Path $Adb)) {
    Log "Installing SDK packages (accepting licenses)"
    (1..100 | ForEach-Object { 'y' }) | & $SdkManager --licenses | Out-Null
    # inner quotes: otherwise the .bat file splits the names at ';'
    & $SdkManager 'platform-tools' '"platforms;android-35"' '"build-tools;35.0.0"'
    if ($LASTEXITCODE -ne 0) { Die "sdkmanager failed" }
}
# forward slashes: a backslash is an escape character in .properties files
Set-Content -Path (Join-Path $Root 'local.properties') -Value "sdk.dir=$($Sdk -replace '\\', '/')" -Encoding ASCII

# 4. Build
Log "Building APK"
& $Gradle --no-daemon assembleDebug
if ($LASTEXITCODE -ne 0) { Die "build failed" }
New-Item -ItemType Directory -Force (Join-Path $Root 'dist') | Out-Null
$Apk = Join-Path $Root 'dist\drum-homework.apk'
Copy-Item -Force (Join-Path $Root 'app\build\outputs\apk\debug\app-debug.apk') $Apk
Log "Done: $Apk"

if ($Install) {
    Log "Installing to device"
    & $Adb install -r $Apk
    if ($LASTEXITCODE -ne 0) {
        Die "check that USB debugging is on and the phone allows this computer. If adb sees no device, Windows may need the phone maker's USB driver"
    }
}

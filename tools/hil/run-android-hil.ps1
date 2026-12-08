<#
.SYNOPSIS
Runs the Android API hardware-in-the-loop (HIL) scenarios on a USB-attached phone against every
Shimmer in a rig file, pulls the reports and prints a pass/fail table. Exits 1 if anything failed.

.DESCRIPTION
One-time setup is in tools/hil/README.md: list each unit, with the transports to test it over, in
tools/hil/rig-android.json (copy rig-android.example.json), pair it with the phone if it is tested over
Bluetooth Classic, and give Gradle a token that can read GitHub Packages.

.EXAMPLE
.\tools\hil\run-android-hil.ps1
Every scenario on every unit, against the newest Java API (driver) release and this checkout's library.

.EXAMPLE
.\tools\hil\run-android-hil.ps1 -AndroidApiVersion 3.2.10_beta -DriverVersion 0.11.9_beta
The published .aar, as a customer app gets it.

.EXAMPLE
.\tools\hil\run-android-hil.ps1 -Scenario midStreamSet -Unit s3r-15bc -Crc 1

.EXAMPLE
.\tools\hil\run-android-hil.ps1 -Unit s3r-15bc -Scenario midStreamSet -CaptureBytes
Also saves every byte exchanged with the unit, per run, as a trace shimmer-logandstream's tests can
replay. Needs the phone's Bluetooth HCI snoop log on (see the README) and Python 3.

.EXAMPLE
.\tools\hil\run-android-hil.ps1 -Report
Before "Release Android API": the full run on this commit, recorded on GitHub as the commit status
"android-hil (driver X)". The release refuses to publish that commit with driver X without a passing one.
#>
param(
    [string]$Rig = (Join-Path $PSScriptRoot 'rig-android.json'),
    [ValidateSet('streamRest', 'midStreamSet', 'reconnectLoop', 'inStream', 'connectReady', 'queueStress', 'samplingRates', 'buttonLogMode', 'resetUnit')]
    [string[]]$Scenario = @('streamRest', 'midStreamSet', 'reconnectLoop', 'inStream', 'connectReady', 'queueStress', 'samplingRates', 'buttonLogMode'),
    [string[]]$Unit,
    [ValidateSet('classic', 'ble')]
    [string[]]$Transport,
    [string]$DriverVersion,
    [string]$AndroidApiVersion,
    [string]$Serial,
    [double]$Rate = 256,
    [int]$Seconds = 30,
    [ValidateSet('off', '1', '2')]
    [string]$Crc = '2',
    [double]$MaxLossPercent = 0.5,
    [switch]$SkipBuild,
    # Run the test APKs already on the phone instead of installing them. For phones that ask before
    # every install over USB (MIUI): install the two APKs once by hand, tapping Install, then use this.
    [switch]$SkipInstall,
    [switch]$Report,
    # With -Report: run only what did not pass in this commit's last -Report run, and report the two
    # together. For a run that failed on one or two scenarios, instead of repeating all of it.
    [switch]$RerunFailed,
    [int]$ScenarioTimeoutSeconds = 600,
    # Pause between runs, so the unit has advertised again and the phone's Bluetooth stack has let go
    # of the last connection before the next one starts.
    [int]$SettleSeconds = 10,
    # Save the bytes exchanged with each unit, from the phone's Bluetooth HCI snoop log, as
    # <unit>_<transport>_<scenario>.bytes.log beside each run's logcat. Adds a bug report (~3 min).
    [switch]$CaptureBytes
)

$ErrorActionPreference = 'Continue'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$gradleRoot = Join-Path $repo 'ShimmerAndroidInstrumentDriver'
$package = 'com.shimmerresearch.hiltest'
$runner = "$package.test/androidx.test.runner.AndroidJUnitRunner"
$deviceReports = "/sdcard/Android/data/$package/files/hil"

function Fail([string]$message) {
    Write-Host "ERROR: $message" -ForegroundColor Red
    exit 2
}

# --- Rig ---------------------------------------------------------------------------------------
if (-not (Test-Path $Rig)) {
    Fail "No rig file at $Rig. Copy tools\hil\rig-android.example.json to rig-android.json and list your units."
}
$rigData = Get-Content $Rig -Raw | ConvertFrom-Json
$units = @($rigData.units)
if ($Unit) { $units = @($units | Where-Object { $Unit -contains $_.name }) }
if ($units.Count -eq 0) { Fail "No units to test (rig: $Rig, -Unit: $Unit)." }
# accelToleranceMs2: how far from 9.81 m/s^2 a unit's accel may read at rest (streamRest), default
# 1.0. Only for a unit whose own calibration is off; README step 4 says when.
foreach ($u in $units) {
    if ($null -ne $u.accelToleranceMs2 -and (($u.accelToleranceMs2 -isnot [ValueType]) -or $u.accelToleranceMs2 -le 0 -or $u.accelToleranceMs2 -gt 3)) {
        Fail "Unit $($u.name): accelToleranceMs2 must be a number above 0 and at most 3 (found '$($u.accelToleranceMs2)')."
    }
}
if (-not $Serial -and $rigData.phone) { $Serial = $rigData.phone }

# Each unit runs over the transports it lists ("classic" needs it paired with the phone; "ble"
# doesn't). They are different code: Classic goes through the Android API's own Shimmer class and
# parser, BLE through Shimmer3BLEAndroid and the driver's parser.
$targets = @(foreach ($u in $units) {
    $unitTransports = @($u.transports)
    if (-not $u.transports) { $unitTransports = @('classic') }
    foreach ($t in $unitTransports) {
        if ($t -ne 'classic' -and $t -ne 'ble') { Fail "Unit $($u.name): transport '$t' is not classic or ble." }
        if (-not $Transport -or $Transport -contains $t) { [pscustomobject]@{ Unit = $u; Transport = $t } }
    }
})
# Every Classic set runs before any BLE set. On the HIL phone (Xiaomi M2006C3LVG, Android 10) a
# Classic connect to a Shimmer3R fails straight after BLE with another unit, and passes after BLE
# with the Shimmer3R itself (DEV-1696).
$targets = @($targets | Where-Object { $_.Transport -eq 'classic' }) + @($targets | Where-Object { $_.Transport -eq 'ble' })
if ($targets.Count -eq 0) { Fail "Nothing to run: no unit lists the transport(s) $($Transport -join ', ')." }
# knownClassicLoss: the Jira issue a unit's packet loss over Classic belongs to. Loss above the limit
# is then reported under it and does not fail the run. Over BLE the unit is still held to the limit.
foreach ($u in $units) {
    if ($null -ne $u.knownClassicLoss -and "$($u.knownClassicLoss)" -cnotmatch '^[A-Z][A-Z0-9]+-\d+$') {
        Fail "Unit $($u.name): knownClassicLoss must be a Jira key such as DEV-1379 (found '$($u.knownClassicLoss)')."
    }
}

# --- adb ---------------------------------------------------------------------------------------
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adbExe = Join-Path $sdk 'platform-tools\adb.exe'
if (-not (Test-Path $adbExe)) { Fail "adb not found at $adbExe. Set ANDROID_HOME." }
$adbTarget = @()
if ($Serial) { $adbTarget = @('-s', $Serial) }
function Adb { & $adbExe @adbTarget @args }

$phones = @(& $adbExe devices | Select-String '\tdevice$' | ForEach-Object { ($_ -split "`t")[0] })
if (-not $Serial -and $phones.Count -ne 1) {
    Fail "Expected one phone on adb, found $($phones.Count): $($phones -join ', '). Pass -Serial."
}
$phoneModel = (Adb shell getprop ro.product.model) -join ''
$phoneAndroid = (Adb shell getprop ro.build.version.release) -join ''
function PhoneMs { [long](((Adb shell date +%s%3N) -join '').Trim()) }

if ($CaptureBytes) {
    # The Bluetooth service reports the snoop mode it started with, which is the one in force: the
    # setting only takes effect when Bluetooth next starts. (adb can't read the setting itself on
    # Android 11.) "filtered" keeps only the start of each data packet, which is no use for replay.
    $snoopLine = @(Adb shell dumpsys bluetooth_manager | Select-String 'mSnoopLogSettingAtEnable = (\S+)') | Select-Object -First 1
    $snoopMode = if ($snoopLine) { $snoopLine.Matches[0].Groups[1].Value } else { ((Adb shell getprop persist.bluetooth.btsnooplogmode) -join '').Trim() }
    if ($snoopMode -ne 'full') {
        Fail ("-CaptureBytes needs the phone's full Bluetooth HCI snoop log, and Bluetooth started with it in mode " +
            "'$snoopMode'. In Developer options turn on 'Enable Bluetooth HCI snoop log' (choose 'Enabled', not " +
            "'Filtered', where it asks), then turn Bluetooth off and on.")
    }
    $python = @(Get-Command python, python3 -CommandType Application -ErrorAction SilentlyContinue) | Select-Object -First 1
    # Windows' "python" can be a Store shortcut that runs nothing, so check that it runs Python 3.
    if ($python) { & $python.Source -c "import sys; sys.exit(sys.version_info[0] != 3)" 2>$null | Out-Null }
    if (-not $python -or $LASTEXITCODE -ne 0) { Fail '-CaptureBytes needs Python 3 on the PATH, to extract the bytes from the snoop log.' }
    $z = ((Adb shell date +%z) -join '').Trim()  # e.g. +0800
    $phoneUtcOffsetMin = [int]($z.Substring(0, 1) + '1') * ([int]$z.Substring(1, 2) * 60 + [int]$z.Substring(3, 2))
}
$windows = @{}

# --- Versions ----------------------------------------------------------------------------------
if (-not $DriverVersion) {
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    $releases = Invoke-RestMethod 'https://api.github.com/repos/ShimmerResearch/Shimmer-Java-Android-API/releases?per_page=100'
    $newest = $releases | Where-Object { $_.tag_name -like 'API_v*' } | Sort-Object created_at -Descending | Select-Object -First 1
    if (-not $newest) { Fail 'Could not find an API_v release; pass -DriverVersion.' }
    $DriverVersion = $newest.tag_name.Substring(5)
}
$apiLabel = $AndroidApiVersion
if (-not $apiLabel) { $apiLabel = 'source ' + ((git -C $repo rev-parse --short HEAD) -join '') }

# --- What -Report vouches for -----------------------------------------------------------------
# The release gate trusts this status, so only report a run that tested exactly what the release
# would build: this commit's library source, unmodified and pushed, every scenario, both device types.
$commit = $null
$githubRepo = $null
if ($Report) {
    if ($AndroidApiVersion) { Fail '-Report tests the library source at a commit; drop -AndroidApiVersion.' }
    if ($PSBoundParameters.ContainsKey('Scenario') -or $Unit -or $Transport) {
        Fail '-Report needs every scenario on every unit and transport in the rig; drop -Scenario, -Unit and -Transport.'
    }
    # The gate's pass criteria are the defaults; a run that changed them, or reused an old build, is
    # not evidence about this commit.
    $shaping = @('Rate', 'Seconds', 'Crc', 'MaxLossPercent', 'SkipBuild') | Where-Object { $PSBoundParameters.ContainsKey($_) }
    if ($shaping) {
        Fail "-Report runs with the default settings and a fresh build; drop $((@($shaping) | ForEach-Object { "-$_" }) -join ', ')."
    }
    $types = @($units | ForEach-Object { $_.type })
    if (-not ($types -contains 'Shimmer3') -or -not ($types -contains 'Shimmer3R')) {
        Fail "-Report needs at least one Shimmer3 and one Shimmer3R in the rig (types found: $($types -join ', '))."
    }
    $transportsCovered = @($targets | ForEach-Object { $_.Transport }) | Sort-Object -Unique
    if (-not ($transportsCovered -contains 'classic') -or -not ($transportsCovered -contains 'ble')) {
        Fail "-Report needs both transports in the rig, Classic and BLE: they run different parsers (found: $($transportsCovered -join ', '))."
    }
    $dirty = (git -C $repo status --porcelain) -join "`n"
    if ($dirty) { Fail "-Report needs a clean working tree, so the tested code is exactly the commit:`n$dirty" }
    $commit = ((git -C $repo rev-parse HEAD) -join '').Trim()
    $origin = ((git -C $repo remote get-url origin) -join '').Trim()
    if ($origin -notmatch 'github\.com[:/](.+?)(\.git)?$') { Fail "origin is not a GitHub remote: $origin" }
    $githubRepo = $Matches[1]
    if (-not (Get-Command gh -ErrorAction SilentlyContinue)) { Fail '-Report posts the result with gh; install it and log in.' }
    gh api "repos/$githubRepo/commits/$commit" --silent 2>$null
    if ($LASTEXITCODE -ne 0) { Fail "Commit $commit is not on GitHub ($githubRepo). Push it first: the release checks the commit it builds." }
}

# -RerunFailed: the passes of this commit's last -Report run stand, and only the rest runs again.
# Same commit, driver, phone, units, transports and scenarios, or it is not the same test.
$carry = @{}
$previousRun = $null
$previous = $null
if ($RerunFailed) {
    if (-not $Report) { Fail '-RerunFailed completes a -Report run; use it with -Report.' }
    foreach ($dir in @(Get-ChildItem (Join-Path $PSScriptRoot 'out') -Directory -ErrorAction SilentlyContinue | Sort-Object Name -Descending)) {
        $file = Join-Path $dir.FullName 'summary.json'
        if (-not (Test-Path $file)) { continue }
        $candidate = Get-Content $file -Raw | ConvertFrom-Json
        if ($candidate.report -and $candidate.commit -eq $commit -and $candidate.driverVersion -eq $DriverVersion) {
            $previous = $candidate
            $previousRun = $dir.Name
            break
        }
    }
    if (-not $previous) { Fail "-RerunFailed found no -Report run of commit $($commit.Substring(0, 8)) with driver $DriverVersion under tools\hil\out. Run -Report alone first." }
    $phoneNow = "$phoneModel (Android $phoneAndroid)"
    if ($previous.phone -ne $phoneNow) { Fail "-RerunFailed: run $previousRun was on $($previous.phone), this phone is $phoneNow." }
    $expected = @(foreach ($target in $targets) { foreach ($s in $Scenario) { "$($target.Unit.name)|$($target.Transport)|$s" } }) | Sort-Object
    $had = @($previous.results | ForEach-Object { "$($_.Unit)|$($_.Transport)|$($_.Scenario)" }) | Sort-Object
    if (($expected -join ',') -ne ($had -join ',')) { Fail "-RerunFailed: run $previousRun did not cover the same units, transports and scenarios as the rig does now." }
    foreach ($r in @($previous.results | Where-Object { $_.Result -eq 'PASS' })) {
        $from = if ($r.PassedIn) { $r.PassedIn } else { $previousRun }
        $carry["$($r.Unit)|$($r.Transport)|$($r.Scenario)"] = [pscustomobject]@{
            Unit = $r.Unit; Transport = $r.Transport; Scenario = $r.Scenario; Result = 'PASS'; Detail = $r.Detail
            Known = [bool]$r.Known; Retries = [int]$r.Retries; Carried = $true; Rerun = [bool]$r.Rerun; PassedIn = $from
        }
    }
    if ($carry.Count -eq $expected.Count) { Fail "-RerunFailed: everything passed in run $previousRun; there is nothing to run again." }
    Write-Host "Rerunning what did not pass in run $previousRun ($($expected.Count - $carry.Count) of $($expected.Count)); its $($carry.Count) passes stand."
}

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$outDir = Join-Path $PSScriptRoot "out\$stamp"
New-Item -ItemType Directory -Force $outDir | Out-Null

Write-Host "Android HIL: $phoneModel (Android $phoneAndroid), Android API $apiLabel, driver $DriverVersion"
Write-Host "Results: $outDir"

# --- Build -------------------------------------------------------------------------------------
$apk = Join-Path $gradleRoot 'shimmerHilTest\build\outputs\apk\debug\shimmerHilTest-debug.apk'
$testApk = Join-Path $gradleRoot 'shimmerHilTest\build\outputs\apk\androidTest\debug\shimmerHilTest-debug-androidTest.apk'
if (-not $SkipBuild) {
    # Gradle needs JDK 17 or newer (AGP 8). Use JAVA_HOME if it qualifies, else a JDK Android Studio ships.
    $saved = @{ JAVA_HOME = $env:JAVA_HOME; ANDROID_HOME = $env:ANDROID_HOME
        GPR_USR = ${env:ORG_GRADLE_PROJECT_gpr.usr}; GPR_KEY = ${env:ORG_GRADLE_PROJECT_gpr.key} }
    try {
        # A fresh checkout has no local.properties (Android Studio writes it), so tell Gradle where
        # the SDK is: the one adb came from.
        if (-not $env:ANDROID_HOME -and -not $env:ANDROID_SDK_ROOT -and -not (Test-Path (Join-Path $gradleRoot 'local.properties'))) {
            $env:ANDROID_HOME = $sdk
        }
        $javaOk = $false
        if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'release'))) {
            $javaOk = (Get-Content (Join-Path $env:JAVA_HOME 'release') -Raw) -match 'JAVA_VERSION="(1[7-9]|[2-9]\d)'
        }
        if (-not $javaOk) {
            $candidates = @(Get-ChildItem "$env:ProgramFiles\Android" -Directory -ErrorAction SilentlyContinue |
                ForEach-Object { Join-Path $_.FullName 'jbr' } | Where-Object { Test-Path (Join-Path $_ 'bin\java.exe') })
            if ($candidates.Count -eq 0) { Fail 'Need JDK 17 or newer: set JAVA_HOME (Android Studio ships one in its jbr folder).' }
            $env:JAVA_HOME = $candidates[-1]
            Write-Host "Using JAVA_HOME=$env:JAVA_HOME"
        }

        # GitHub Packages: gpr.usr/gpr.key from ~/.gradle/gradle.properties if set, else the gh login's
        # token, passed to this Gradle run only (it needs the read:packages scope).
        $userProps = Join-Path $env:USERPROFILE '.gradle\gradle.properties'
        $hasGpr = (Test-Path $userProps) -and ((Get-Content $userProps -Raw) -match '(?m)^\s*gpr\.key\s*=')
        if (-not $hasGpr -and -not $env:TOKEN) {
            if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
                Fail 'No GitHub Packages credentials: set gpr.usr/gpr.key in ~/.gradle/gradle.properties, or install and log in to gh.'
            }
            if (-not ((gh auth status 2>&1 | Out-String) -match 'read:packages')) {
                Fail "The gh login cannot read GitHub Packages. Run: gh auth refresh -h github.com -s read:packages"
            }
            ${env:ORG_GRADLE_PROJECT_gpr.usr} = (gh api user --jq .login)
            ${env:ORG_GRADLE_PROJECT_gpr.key} = (gh auth token)
        }

        $gradleArgs = @(':shimmerHilTest:assembleDebug', ':shimmerHilTest:assembleDebugAndroidTest',
            "-PdriverVersion=$DriverVersion", '-Pandroid.useAndroidX=true',
            '-Dorg.gradle.jvmargs=-Xmx4g -XX:MaxMetaspaceSize=1g', '--console=plain')
        if ($AndroidApiVersion) { $gradleArgs += "-PandroidApiVersion=$AndroidApiVersion" }
        Write-Host 'Building the test APKs...'
        Push-Location $gradleRoot
        & .\gradlew.bat @gradleArgs *> (Join-Path $outDir 'build.log')
        $buildExit = $LASTEXITCODE
        Pop-Location
        if ($buildExit -ne 0) { Fail "Build failed; see $(Join-Path $outDir 'build.log')" }
    } finally {
        $env:JAVA_HOME = $saved.JAVA_HOME
        $env:ANDROID_HOME = $saved.ANDROID_HOME
        ${env:ORG_GRADLE_PROJECT_gpr.usr} = $saved.GPR_USR
        ${env:ORG_GRADLE_PROJECT_gpr.key} = $saved.GPR_KEY
    }
}

# --- Install -----------------------------------------------------------------------------------
# -g pre-grants runtime permissions. Some phones (Xiaomi) refuse it without "USB debugging (Security
# settings)"; the tests need no runtime permission before Android 12, so install without it there.
function Install-Apk([string]$file, [string[]]$flags) {
    ((& $adbExe @adbTarget install @flags $file 2>&1) | ForEach-Object { "$_" }) -join "`n"
}
if ($SkipInstall -and $Report) {
    Fail '-Report needs the APKs built from this commit installed; drop -SkipInstall.'
}
if ($SkipInstall) {
    Write-Host 'Not installing (-SkipInstall): running the test APKs already on the phone.'
}
foreach ($file in @($apk, $testApk)) {
    if ($SkipInstall) { break }
    $result = Install-Apk $file @('-r', '-g')
    if ($result -match 'INSTALL_GRANT_RUNTIME_PERMISSIONS') {
        Write-Host "The phone refused to pre-grant permissions (-g); installing $(Split-Path $file -Leaf) without."
        $result = Install-Apk $file @('-r')
    }
    if ($result -notmatch 'Success') {
        Fail "Installing $(Split-Path $file -Leaf) failed:`n$($result.Trim())`nOn Xiaomi, turn on 'Install via USB' (and on Android 12+ 'USB debugging (Security settings)') in Developer options."
    }
}
# Clear the last run's reports, and make sure they went: the collect step takes any report it finds
# as this run's evidence.
Adb shell rm -rf $deviceReports | Out-Null
$left = (Adb shell "ls $deviceReports 2>/dev/null") -join ''
if ($left.Trim()) { Fail "Could not clear the old reports on the phone ($deviceReports); remove them and run again." }

# --- Run ---------------------------------------------------------------------------------------
# One scenario, with a time limit: the tests guard every API call, but if the whole process still
# never finishes, force-stop it so an unattended run cannot hang.
function Invoke-Instrument([string[]]$arguments, [int]$timeoutSeconds) {
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $adbExe
    $psi.Arguments = (@($adbTarget) + $arguments | ForEach-Object { if ("$_" -match '\s') { '"' + $_ + '"' } else { "$_" } }) -join ' '
    $psi.UseShellExecute = $false
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $p = [System.Diagnostics.Process]::Start($psi)
    $stdout = $p.StandardOutput.ReadToEndAsync()
    $stderr = $p.StandardError.ReadToEndAsync()
    $finished = $p.WaitForExit($timeoutSeconds * 1000)
    if (-not $finished) {
        & $adbExe @adbTarget shell am force-stop $package 2>&1 | Out-Null
        if (-not $p.WaitForExit(15000)) { $p.Kill() }
    }
    [pscustomobject]@{ Output = $stdout.Result + $stderr.Result; TimedOut = (-not $finished) }
}

$results = @()
$runs = 0
foreach ($target in $targets) {
    $u = $target.Unit
    $t = $target.Transport
    # A set whose first scenario could not connect is not run further: the rest would each wait out
    # the same connect. They are reported as not run, which is not a pass.
    $unreachableIn = $null
    $ranInSet = 0
    foreach ($s in $Scenario) {
        $key = "$($u.name)|$t|$s"
        if ($carry.ContainsKey($key)) { $results += $carry[$key]; continue }
        if ($unreachableIn) {
            Write-Host "Skipping $($u.name) $t $s`: the unit did not connect in $unreachableIn." -ForegroundColor Yellow
            $results += [pscustomobject]@{ Unit = $u.name; Transport = $t; Scenario = $s; Result = 'SKIP'; Detail = "not run: the unit did not connect in $unreachableIn"; Known = $false; Retries = 0; Carried = $false; Rerun = [bool]$RerunFailed; PassedIn = '' }
            continue
        }
        if ($runs++ -gt 0) { Start-Sleep -Seconds $SettleSeconds }
        $label = "$($u.name) $t $s"
        Write-Host "Running $label..." -NoNewline
        Adb logcat -c | Out-Null
        $instrumentArgs = @('shell', 'am', 'instrument', '-w', '-r',
            '-e', 'class', "$package.HilScenariosTest#$s",
            '-e', 'mac', $u.mac, '-e', 'unit', $u.name, '-e', 'type', $u.type, '-e', 'transport', $t,
            '-e', 'rate', $Rate, '-e', 'seconds', $Seconds,
            '-e', 'crc', $Crc, '-e', 'maxLossPercent', $MaxLossPercent,
            '-e', 'driverVersion', $DriverVersion, '-e', 'androidApi', ($apiLabel -replace ' ', '_'),
            $runner)
        if ($t -eq 'classic' -and $u.knownClassicLoss) {
            $instrumentArgs = @($instrumentArgs[0..($instrumentArgs.Count - 2)]) + @('-e', 'knownClassicLoss', "$($u.knownClassicLoss)", $instrumentArgs[-1])
        }
        $startMs = if ($CaptureBytes) { PhoneMs } else { 0 }
        if ($null -ne $u.accelToleranceMs2) {
            $instrumentArgs = @($instrumentArgs[0..($instrumentArgs.Count - 2)]) + @('-e', 'accelTolerance', ([double]$u.accelToleranceMs2).ToString([cultureinfo]::InvariantCulture), $instrumentArgs[-1])
        }
        $run = Invoke-Instrument $instrumentArgs $ScenarioTimeoutSeconds
        $output = $run.Output
        $safe = "$($u.name)_$($t)_$s" -replace '[^\w.-]', '_'
        if ($CaptureBytes) { $windows[$safe] = @{ From = $startMs; To = (PhoneMs); Mac = $u.mac; Label = $label } }
        $output | Set-Content (Join-Path $outDir "$safe.instrument.txt")
        Adb logcat -d -v threadtime | Set-Content (Join-Path $outDir "$safe.logcat.txt")

        $codes = [regex]::Matches($output, 'INSTRUMENTATION_STATUS_CODE: (-?\d+)')
        $code = if ($codes.Count -gt 0) { [int]$codes[$codes.Count - 1].Groups[1].Value } else { $null }
        $detail = ''
        switch ($code) {
            0 { $verdict = 'PASS' }
            -2 { $verdict = 'FAIL' }
            -4 { $verdict = 'SKIP' }
            default { $verdict = 'ERROR' }
        }
        $m = [regex]::Match($output, '(?:AssertionError|AssumptionViolatedException|Exception): ([^\r\n]+)')
        if ($run.TimedOut) {
            $verdict = 'TIMEOUT'
            $detail = "did not finish within $ScenarioTimeoutSeconds s; force-stopped (see the logcat)"
        }
        elseif ($m.Success) { $detail = $m.Groups[1].Value }
        elseif ($verdict -eq 'ERROR') { $detail = ($output -split "`n" | Select-Object -Last 3) -join ' ' }
        Write-Host " $verdict" -ForegroundColor $(if ($verdict -eq 'PASS') { 'Green' } elseif ($verdict -eq 'SKIP') { 'Yellow' } else { 'Red' })
        $results += [pscustomobject]@{ Unit = $u.name; Transport = $t; Scenario = $s; Result = $verdict; Detail = $detail; Known = $false; Retries = 0; Carried = $false; Rerun = [bool]$RerunFailed; PassedIn = $(if ($verdict -eq 'PASS') { $stamp } else { '' }) }
        if (++$ranInSet -eq 1 -and $verdict -eq 'FAIL' -and $detail -match 'did not connect') { $unreachableIn = $s }
    }
}

# --- Collect -----------------------------------------------------------------------------------
$reportDir = Join-Path $outDir 'reports'
$pullOutput = & $adbExe @adbTarget pull $deviceReports $reportDir 2>&1 | Out-String
$pullFailed = ($LASTEXITCODE -ne 0)
# Every run that reached its verdict wrote a report, and the gate's status rests on them: a run whose
# report did not come back is an error, not a pass.
$macByUnit = @{}
foreach ($u in $units) { $macByUnit[$u.name] = $u.mac }
$seenByPrefix = @{}
foreach ($r in $results) {
    if ($r.Carried -or ($r.Result -ne 'PASS' -and $r.Result -ne 'FAIL')) { continue }
    $prefix = ($r.Scenario -creplace '([A-Z])', '_$1').ToLower() + "_$($r.Transport)_$($macByUnit[$r.Unit] -replace ':', '')_"
    $found = @(Get-ChildItem $reportDir -Filter "$prefix*.json" -ErrorAction SilentlyContinue | Sort-Object Name)
    if ($found.Count -eq 0) {
        $why = if ($pullFailed) { "adb pull failed: $($pullOutput.Trim())" } else { 'the phone had no report for it' }
        $r.Result = 'ERROR'
        $r.PassedIn = ''
        $r.Detail = (("no report collected ($why). " + $r.Detail).Trim())
        continue
    }
    # A pass that carried a known issue (knownClassicLoss) says so, so the loss stays in view. A
    # scenario run more than once has a report per run, in the order they ran.
    $nth = [int]$seenByPrefix[$prefix]
    $seenByPrefix[$prefix] = $nth + 1
    if ($nth -ge $found.Count) { continue }
    $written = Get-Content $found[$nth].FullName -Raw | ConvertFrom-Json
    if ($r.Result -eq 'PASS') {
        $known = @($written.knownIssues)
        if ($known.Count -gt 0) {
            $r.Known = $true
            $r.Detail = 'known ' + ($known -join '; ')
        }
    }
    # A BLE connect that was tried again (the test retries one the API reports as failed) stays in
    # view too, pass or fail.
    $r.Retries = @($written.connectRetries).Count
    if ($r.Retries -gt 0) {
        $r.Detail = (("$($r.Retries) BLE connect retr$(if ($r.Retries -eq 1) { 'y' } else { 'ies' }). " + $r.Detail).Trim())
    }
}
# The bytes, from the phone's HCI snoop log. Diagnostic only: a problem here never changes a verdict.
if ($CaptureBytes) {
    Write-Host 'Collecting the Bluetooth snoop log through a bug report (about 3 minutes)...'
    $zip = Join-Path $outDir 'bugreport.zip'
    $brOutput = & $adbExe @adbTarget bugreport $zip 2>&1 | Out-String
    $snoopDir = Join-Path $outDir 'btsnoop'
    $logs = @()
    try {
        if (Test-Path $zip) {
            Add-Type -AssemblyName System.IO.Compression.FileSystem
            $archive = [IO.Compression.ZipFile]::OpenRead($zip)
            try {
                New-Item -ItemType Directory -Force $snoopDir | Out-Null
                foreach ($entry in @($archive.Entries | Where-Object { $_.Name -match '^btsnoop_hci\.log(\.last)?$' })) {
                    $dest = Join-Path $snoopDir $entry.Name
                    [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $dest, $true)
                    $logs += $dest
                }
            }
            finally { $archive.Dispose() }
        }
        else {
            Write-Host "The bug report did not arrive: $($brOutput.Trim())" -ForegroundColor Yellow
        }
    }
    catch {
        Write-Host "Could not read the bug report: $($_.Exception.Message)" -ForegroundColor Yellow
        $logs = @()
    }
    finally {
        # A bug report holds the phone's whole state; keep only the snoop log, on the PC and the
        # phone, whether or not reading it worked.
        Remove-Item $zip -ErrorAction SilentlyContinue
        foreach ($onPhone in [regex]::Matches($brOutput, '(/data/user_de/\S+/bugreports/)(bugreport-[^\s/]+?)\.zip')) {
            $dir = $onPhone.Groups[1].Value
            $name = $onPhone.Groups[2].Value
            Adb shell "rm -f $dir$name.zip $dir$name-dumpstate_log-*.txt" | Out-Null
        }
    }
    # The rotated-out file (.last) is older, so it goes first.
    $logs = @($logs | Sort-Object { if ($_ -like '*.last') { 0 } else { 1 } })
    if ($logs.Count -eq 0) {
        Write-Host 'No btsnoop_hci.log in the bug report, so no bytes were saved. Is the snoop log on (Developer options)?' -ForegroundColor Yellow
    }
    else {
        foreach ($safe in $windows.Keys) {
            $w = $windows[$safe]
            $title = "HIL run $($w.Label) on $phoneModel (Android $phoneAndroid), Android API $apiLabel, driver $DriverVersion"
            & $python.Source (Join-Path $PSScriptRoot 'btsnoop_to_trace.py') @logs --mac $w.Mac --from-ms $w.From --to-ms $w.To `
                --utc-offset-min $phoneUtcOffsetMin --title $title --out (Join-Path $outDir "$safe.bytes.log") | Write-Host
            if ($LASTEXITCODE -ne 0) {
                Write-Host "  no bytes for $($w.Label) in the snoop log (it may have rotated past this run)" -ForegroundColor Yellow
            }
        }
    }
}

# Firmware per unit, from the reports the tests wrote; a unit that did not run again keeps the last run's.
$firmware = @{}
if ($previous -and $previous.firmware) { $previous.firmware.PSObject.Properties | ForEach-Object { $firmware[$_.Name] = $_.Value } }
Get-ChildItem $reportDir -Filter '*.json' -ErrorAction SilentlyContinue | ForEach-Object {
    $r = Get-Content $_.FullName -Raw | ConvertFrom-Json
    if ($r.firmware -and $r.args.unit) { $firmware[$r.args.unit] = "$($r.hardware) $($r.firmware)" }
}
$summary = [pscustomobject]@{
    phone = "$phoneModel (Android $phoneAndroid)"; androidApi = $apiLabel; driverVersion = $DriverVersion
    commit = $commit; report = [bool]$Report; rerunOf = $previousRun; firmware = [pscustomobject]$firmware
    rate = $Rate; seconds = $Seconds; crc = $Crc; settleSeconds = $SettleSeconds; captureBytes = [bool]$CaptureBytes
    results = $results
}
if ($CaptureBytes) {
    # Each run's window on the phone's clock, to cut its bytes out of btsnoop/ again later.
    $summary | Add-Member -MemberType NoteProperty -Name captureWindows -Value ([pscustomobject]$windows)
    $summary | Add-Member -MemberType NoteProperty -Name phoneUtcOffsetMin -Value $phoneUtcOffsetMin
}
$summary | ConvertTo-Json -Depth 4 | Set-Content (Join-Path $outDir 'summary.json')

Write-Host ''
$results | Select-Object Unit, Transport, Scenario, Result, @{ n = 'Run'; e = { $_.PassedIn } }, Detail | Format-Table -AutoSize -Wrap | Out-String -Width 200 | Write-Host
# A skipped scenario did not run, so it is not a pass: the exit code and the gate's status agree on that.
$failed = @($results | Where-Object { $_.Result -ne 'PASS' })
$passed = @($results | Where-Object { $_.Result -eq 'PASS' })

if ($Report) {
    # Each unit's firmware, with the transports it ran over.
    $tested = @($units | ForEach-Object {
        $name = $_.name
        $over = (@($targets | Where-Object { $_.Unit.name -eq $name } | ForEach-Object { $_.Transport }) -join '+')
        $what = if ($firmware[$name]) { $firmware[$name] } else { $_.type }
        "$what ($over)"
    }) | Sort-Object -Unique
    $state = if ($passed.Count -eq $results.Count) { 'success' } else { 'failure' }
    $withKnown = @($passed | Where-Object { $_.Known }).Count
    $retries = [int](($results | Measure-Object -Property Retries -Sum).Sum)
    $notes = @()
    if ($withKnown -gt 0) { $notes += "$withKnown with known loss" }
    if ($retries -gt 0) { $notes += "$retries BLE connect retr$(if ($retries -eq 1) { 'y' } else { 'ies' })" }
    $rerun = @($passed | Where-Object { $_.Rerun }).Count
    if ($rerun -gt 0) { $notes += "$rerun on a rerun" }
    $knownNote = if ($notes) { " ($($notes -join ', '))" } else { '' }
    $description = "$($passed.Count)/$($results.Count) passed$knownNote on $phoneModel`: $($tested -join ', ')"
    $widened = @($units | Where-Object { $null -ne $_.accelToleranceMs2 -and $_.accelToleranceMs2 -gt 1 } |
        ForEach-Object { "$($_.name) +/-$(([double]$_.accelToleranceMs2).ToString([cultureinfo]::InvariantCulture))" })
    if ($widened) { $description += "; accel tolerance $($widened -join ', ')" }
    if ($description.Length -gt 140) { $description = $description.Substring(0, 137) + '...' }
    $context = "android-hil (driver $DriverVersion)"
    gh api -X POST "repos/$githubRepo/statuses/$commit" -f state=$state -f context=$context -f description=$description --silent
    if ($LASTEXITCODE -ne 0) {
        Write-Host "Could not post the commit status; the release will not see this run." -ForegroundColor Red
        exit 2
    }
    Write-Host "Posted '$context' = $state on $githubRepo@$($commit.Substring(0, 8)): $description"
}

if ($failed.Count -gt 0) {
    Write-Host "$($failed.Count) of $($results.Count) did not pass. Reports, logcat and instrument output: $outDir" -ForegroundColor Red
    exit 1
}
$withKnown = @($passed | Where-Object { $_.Known }).Count
if ($withKnown -gt 0) {
    Write-Host "All $($results.Count) passed, $withKnown with a known issue reported (see Detail). Reports: $outDir" -ForegroundColor Yellow
    exit 0
}
Write-Host "All $($results.Count) passed. Reports: $outDir" -ForegroundColor Green
exit 0

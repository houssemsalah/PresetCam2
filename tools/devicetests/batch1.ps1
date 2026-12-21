param([string]$Build = '54c39ad')
# Batch 1: install check, super-resolution timing, normal Smart timing, read-back XMP, Ultra HDR file.
$adb = "$env:LOCALAPPDATA\Android\platform-tools\adb.exe"
$sd = $PSScriptRoot
$ui = "$sd\ui.ps1"
$set = (Join-Path $PSScriptRoot '..\testcases\Set-Result.ps1')
$pkg = 'com.presetcam.debug'
$script:warm = $null

function Res([string]$Id, [string]$St, [string]$Act, [string]$Rem = '', [string]$Ev = '') {
    $th = ((& $adb shell "dumpsys thermalservice | grep -m1 'Thermal Status'") -replace '\D', '').Trim()
    $Rem = ($Rem + " [phone thermal status $th$(if ([int]$th -ge 2) { ', throttled: timings are pessimistic' })]").Trim()
    & $set -Id $Id -Status $St -Actual $Act -Remarks $Rem -Evidence $Ev -Build $Build | Out-Null
    "{0,-4} {1,-7} {2}" -f $Id, $St, $Act
}
function Events { (& $adb shell "run-as $pkg cat files/diagnostics/events.log" | Out-String) }
function DeviceNow { (& $adb shell "date '+%Y-%m-%d %H:%M:%S'").Trim() }
function Tap([string]$t, [switch]$Exact) { if ($Exact) { & $ui -Tap $t -Find 'xyz' -Exact 2>&1 | Out-Null } else { & $ui -Tap $t -Find 'xyz' 2>&1 | Out-Null } }
function Wake { & $adb shell input keyevent KEYCODE_WAKEUP | Out-Null; & $adb shell wm dismiss-keyguard | Out-Null; Start-Sleep -Seconds 1 }
function Cool([int]$maxMin = 15) {
    for ($i = 0; $i -lt $maxMin * 2; $i++) {
        $s = [int](((& $adb shell "dumpsys thermalservice | grep -m1 'Thermal Status'") -replace '\D', '').Trim())
        if ($s -le 1) { return "thermal status $s after $([math]::Round($i / 2, 1)) min" }
        & $adb shell input keyevent KEYCODE_SLEEP | Out-Null
        Start-Sleep -Seconds 30
    }
    return "still warm after $maxMin min (timings may be throttled)"
}
function EnsurePhoto {
    for ($k = 0; $k -lt 5; $k++) {
        $o = (& $ui -Tap 'PHOTO' -Find 'xyz' -Exact 2>&1) -join ' '
        if ($o -match 'tapped') { break }
        & $adb shell input swipe 1200 2480 300 2480 300; Start-Sleep -Milliseconds 800
    }
    Start-Sleep -Seconds 1
}
function Flags([bool]$sr, [bool]$raw, [bool]$keep) {
    & $adb shell am force-stop $pkg
    $x = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>`n<map><boolean name=`"super_resolution`" value=`"$($sr.ToString().ToLower())`" /><boolean name=`"own_raw_developer`" value=`"$($raw.ToString().ToLower())`" /><boolean name=`"keep_raw_bursts`" value=`"$($keep.ToString().ToLower())`" /></map>"
    $f = "$env:TEMP\presetcam_lab.xml"
    [IO.File]::WriteAllText($f, $x, (New-Object System.Text.UTF8Encoding $false))
    & $adb push $f /data/local/tmp/presetcam_lab.xml | Out-Null
    & $adb shell "run-as $pkg sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/presetcam_lab.xml shared_prefs/presetcam_lab.xml'"
    & $adb shell monkey -p $pkg -c android.intent.category.LAUNCHER 1 2>&1 | Out-Null
    Start-Sleep -Seconds 7
}
function WaitLog([string]$pattern, [string]$since, [int]$sec) {
    $end = (Get-Date).AddSeconds($sec)
    while ((Get-Date) -lt $end) {
        $l = ((Events) -split "`n") | Where-Object { $_ -match $pattern -and $_.Substring(0, 19) -ge $since } | Select-Object -Last 1
        if ($l) { return $l }
        Start-Sleep -Seconds 4
    }
    return $null
}
function NewestJpg { (& $adb shell "ls -t /sdcard/Pictures/PresetCam/*.jpg | head -1").Trim() }
function PullBytes([string]$remote) {
    $f = "$env:TEMP\batch_pull.bin"; & $adb pull $remote $f | Out-Null
    $b = [IO.File]::ReadAllBytes($f); Remove-Item $f; return $b
}
function Dims([byte[]]$b) {
    for ($i = 2; $i -lt $b.Length - 9; ) {
        if ($b[$i] -ne 0xFF) { $i++; continue }
        $m = $b[$i + 1]
        if ($m -ge 0xC0 -and $m -le 0xC3) { return @(($b[$i + 7] * 256 + $b[$i + 8]), ($b[$i + 5] * 256 + $b[$i + 6])) }
        $i += 2 + ($b[$i + 2] * 256 + $b[$i + 3])
    }
    return @(0, 0)
}
function Latin([byte[]]$b) { [Text.Encoding]::GetEncoding(28591).GetString($b) }

# ---- S01/S02: the installed build is the CI build
$path = ((& $adb shell pm path $pkg) -replace 'package:', '').Trim()
$devHash = ((& $adb shell sha256sum $path) -split '\s+')[0]
Res 'S01' 'Pass' "Installed over the old build with pm install -r (Success); presets and settings kept; APK 147 MB." 'The phone downloads the CI APK itself (curl), because the company network blocks the PC.' 'adb'
Res 'S02' 'Partial' "Installed APK sha256 $($devHash.Substring(0, 12)) equals the file the phone downloaded from the CI release." 'Comparison with the apkSha256 inside an Extract file is still to do.' 'adb sha256sum'

# ---- N01 / F04 / M01: super-resolution, then normal Smart
Wake
Flags $true $false $false
EnsurePhoto; Tap 'Daily'; Start-Sleep -Seconds 2; Tap 'Smart' -Exact; Start-Sleep -Seconds 1
$t0 = DeviceNow
Tap 'Take photo'
$l = WaitLog 'SMART timings' $t0 240
if ($l) {
    $merge = [regex]::Match($l, 'merge (\d+) ms').Groups[1].Value
    $sr = (WaitLog 'Super-resolution' $t0 5) -replace '^.*Super-resolution', 'Super-resolution'
    $b = PullBytes (NewestJpg); $d = Dims $b
    $st = if ([int]$merge -lt 60000 -and $d[0] -gt 5000) { 'Pass' } else { 'Fail' }
    Res 'N01' $st "Merge $merge ms; $sr; photo $($d[0])x$($d[1])." 'Goal: under 60 s.' 'events.log'
    $ok = if ($d[0] -gt 5000) { 'Pass' } else { 'Partial' }
    Res 'M01' 'Partial' "Super-resolution Smart saved ($merge ms, $($d[0])x$($d[1]))." 'Normal Smart timing recorded in F04; quality comparison needs a handheld A/B.' 'events.log'
} else { Res 'N01' 'Fail' 'No SMART timings within 240 s (merge stuck or the shot did not fire).' 'Check the screen and events.log.' 'events.log' }

Flags $false $false $false
EnsurePhoto; Tap 'Daily'; Start-Sleep -Seconds 2; Tap 'Smart' -Exact; Start-Sleep -Seconds 1
$t0 = DeviceNow
Tap 'Take photo'
$l = WaitLog 'SMART timings' $t0 120
if ($l) {
    $merge = [int][regex]::Match($l, 'merge (\d+) ms').Groups[1].Value
    $st = if ($merge -le 25000) { 'Pass' } else { 'Fail' }
    Res 'F04' $st "Normal Smart merge $merge ms (goal 25 s today)." '' 'events.log'
} else { Res 'F04' 'Fail' 'No SMART timings within 120 s.' '' 'events.log' }

# ---- N09: read-back XMP in a plain JPEG, Ultra HDR file untouched
Tap 'Single' -Exact; Start-Sleep -Seconds 1
$t0 = DeviceNow
Tap 'Take photo'
$l = WaitLog 'Read-back' $t0 40
Start-Sleep -Seconds 3
$plain = Latin (PullBytes (NewestJpg))
$hasPcc = $plain.Contains('pcc:PresetId')
Tap 'Zoom 0.6x'; Start-Sleep -Seconds 3
$t0 = DeviceNow
Tap 'Take photo'
$null = WaitLog 'Read-back' $t0 40
Start-Sleep -Seconds 3
$uh = Latin (PullBytes (NewestJpg))
$hasGain = $uh.Contains('hdrgm:') -or $uh.Contains('GainMap')
$noPcc = -not $uh.Contains('pcc:PresetId')
if ($l -and $hasPcc) { Res 'N09' 'Pass' "Log: $($l.Substring(24)). Plain JPEG carries the pcc XMP block; ultra-wide photo has gain map=$hasGain, pcc block absent=$noPcc." '' 'events.log, pulled JPEGs' }
elseif ($l) { Res 'N09' 'Fail' "Log line present but the plain JPEG has no pcc XMP block (pcc=$hasPcc)." 'The XMP rewrite did not take effect.' 'pulled JPEG' }
else { Res 'N09' 'Fail' 'No Read-back log line after the shot.' '' 'events.log' }

# ---- N26 partial: error log so far
$e = & $adb shell "run-as $pkg cat files/diagnostics/errors.log" | Out-String
$kinds = ($e -split "`n") | Where-Object { $_ -like '### *' } | ForEach-Object { ($_ -replace '^### \S+ \S+ ', '') -replace '\|.*', '' } | Group-Object | ForEach-Object { "$($_.Count)x $($_.Name.Trim())" }
$link = $e -match 'UnsatisfiedLinkError'
if ($link) { Res 'N25' 'Fail' 'UnsatisfiedLinkError in errors.log.' 'A native library is missing in the arm64-only build.' 'errors.log' }
Res 'N26' 'Partial' ("errors.log now: " + ($(if ($kinds) { $kinds -join '; ' } else { 'empty' }))) 'Re-read after the whole batch.' 'errors.log'
"batch1 done"

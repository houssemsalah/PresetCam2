param([string]$Build = 'latest')
# Batch 2: lens lock per zoom pill, Tripod night RAW with kept bursts, noise profile, kill mid-capture,
# 15 captures in a row, error log summary.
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
function Pull([string]$remote, [string]$local) { & $adb pull $remote $local | Out-Null }
function TiffInfo([string]$file) {
    $fs = [IO.File]::OpenRead($file); $b = New-Object byte[] 262144; [void]$fs.Read($b, 0, $b.Length); $fs.Close()
    $le = $b[0] -eq 73
    function u16($p) { if ($le) { $b[$p] + 256 * $b[$p + 1] } else { 256 * $b[$p] + $b[$p + 1] } }
    function u32($p) { if ($le) { [uint32]$b[$p] + 256 * [uint32]$b[$p + 1] + 65536 * [uint32]$b[$p + 2] + 16777216 * [uint32]$b[$p + 3] } else { 16777216 * [uint32]$b[$p] + 65536 * [uint32]$b[$p + 1] + 256 * [uint32]$b[$p + 2] + [uint32]$b[$p + 3] } }
    $ifd = u32 4; $cnt = u16 $ifd; $focal = 0; $noise = $false
    for ($i = 0; $i -lt $cnt; $i++) {
        $e = $ifd + 2 + 12 * $i; $tag = u16 $e
        if ($tag -eq 37386) { $off = u32 ($e + 8); $focal = [math]::Round((u32 $off) / (u32 ($off + 4)), 2) }
        if ($tag -eq 51041) { $noise = $true }
    }
    return @($focal, $noise)
}
function ListNames([string]$dir) { (& $adb shell "ls $dir 2>/dev/null") -split "`n" | ForEach-Object { $_.Trim() } | Where-Object { $_ } }

Wake
Flags $false $false $false

# ---- N27 / C03: RAW at each zoom pill
$pills = @('Zoom 0.6x', 'Zoom 1x', 'Zoom 3x', 'Zoom 5x')
EnsurePhoto; Tap 'All'; Start-Sleep -Seconds 1; Tap 'Daylight RAW'; Start-Sleep -Seconds 2
$focals = @{}
foreach ($p in $pills) {
    Tap $p; Start-Sleep -Seconds 3
    $before = ListNames '/sdcard/Pictures/PresetCam' | Where-Object { $_ -like '*.dng' }
    Tap 'Take photo'; Start-Sleep -Seconds 7
    $after = ListNames '/sdcard/Pictures/PresetCam' | Where-Object { $_ -like '*.dng' }
    $new = $after | Where-Object { $_ -notin $before } | Select-Object -First 1
    if ($new) {
        $f = "$env:TEMP\lens_$($p -replace '\D', '').dng"; Pull "/sdcard/Pictures/PresetCam/$new" $f
        $r = TiffInfo $f; $focals[$p] = $r[0]; Remove-Item $f
    } else { $focals[$p] = 'no file' }
}
$summary = ($pills | ForEach-Object { "$($_ -replace 'Zoom ', '') = $($focals[$_]) mm" }) -join ', '
$distinct = @($focals.Values | Where-Object { $_ -ne 'no file' } | Sort-Object -Unique).Count
$st = if ($distinct -ge 4) { 'Pass' } elseif ($distinct -eq 3) { 'Partial' } else { 'Fail' }
Res 'N27' $st "DNG focal lengths: $summary." 'Expect four different lenses (about 2.2, 6.3, 9, 15 mm).' 'DNG tag 37386'
Res 'C03' $st "Lens lock per zoom pill: $summary." '' 'DNG tag 37386'

# ---- N13 / N14: Tripod night RAW with kept bursts
Flags $false $false $true
$bursts0 = ListNames '/sdcard/Pictures/PresetCam/Bursts'
EnsurePhoto; Tap 'All'; Start-Sleep -Seconds 1; Tap 'Tripod night RAW'; Start-Sleep -Seconds 3
$t0 = DeviceNow
Tap 'Take photo'
$null = WaitLog 'Kept \d+ burst|RAW merge' $t0 420
Start-Sleep -Seconds 5
$e = Events; $lines = ($e -split "`n") | Where-Object { $_.Length -gt 19 -and $_.Substring(0, 19) -ge $t0 -and $_ -match 'RAW burst|RAW merge|Kept \d+ burst|Merge' }
$kept = ($lines | Where-Object { $_ -match 'Kept (\d+) burst' } | Select-Object -Last 1)
$keptN = if ($kept) { [int][regex]::Match($kept, 'Kept (\d+)').Groups[1].Value } else { 0 }
$folders = ListNames '/sdcard/Pictures/PresetCam/Bursts' | Where-Object { $_ -notin $bursts0 }
$files = if ($folders) { ListNames "/sdcard/Pictures/PresetCam/Bursts/$($folders | Select-Object -First 1)" } else { @() }
if ($keptN -gt 0 -and @($files).Count -eq $keptN) { Res 'N14' 'Pass' "Kept $keptN burst frames in Bursts/$($folders | Select-Object -First 1)." 'Re-merge (N15) still needs the Camera Lab screen.' 'adb ls, events.log' }
elseif ($keptN -gt 0) { Res 'N14' 'Partial' "Log says kept $keptN, folder holds $(@($files).Count)." '' 'events.log' }
else { Res 'N14' 'Fail' "No kept burst frames. Log: $($lines -join ' / ')" 'Check the preset and the capture.' 'events.log' }
$dng = (ListNames '/sdcard/Pictures/PresetCam' | Where-Object { $_ -like '*.dng' } | Sort-Object | Select-Object -Last 1)
if ($dng) {
    $f = "$env:TEMP\night.dng"; Pull "/sdcard/Pictures/PresetCam/$dng" $f
    $r = TiffInfo $f; $merged = $lines | Where-Object { $_ -match 'RAW merge:' } | Select-Object -Last 1
    $st = if ($merged) { 'Partial' } else { 'Fail' }
    Res 'N13' $st "Merged DNG $dng. $(if ($merged) { $merged.Substring(24) } else { 'No RAW merge line in the log.' }) NoiseProfile tag in main IFD: $($r[1])." 'Noise comparison against one frame still needs a viewer.' 'events.log'
    Remove-Item $f
} else { Res 'N13' 'Fail' 'No DNG saved.' '' 'adb ls' }

# ---- R05: kill mid-capture
Flags $false $false $false
EnsurePhoto; Tap 'All'; Start-Sleep -Seconds 1; EnsurePhoto; Tap 'Daily'; Start-Sleep -Seconds 2; Tap 'Smart' -Exact; Start-Sleep -Seconds 1
$before = ListNames '/sdcard/Pictures/PresetCam' | Where-Object { $_ -like '*.jpg' }
Tap 'Take photo'; Start-Sleep -Milliseconds 1500
& $adb shell am force-stop $pkg; Start-Sleep -Seconds 2
$after = ListNames '/sdcard/Pictures/PresetCam' | Where-Object { $_ -like '*.jpg' }
$new = @($after | Where-Object { $_ -notin $before })
$zero = @($new | Where-Object { [int]((& $adb shell "stat -c %s /sdcard/Pictures/PresetCam/$_").Trim()) -lt 1000 })
if ($zero.Count -eq 0) { Res 'R05' 'Pass' "App killed 1.5 s into a Smart burst: $($new.Count) new file(s), none truncated." 'Session restore not checked.' 'adb ls, stat' }
else { Res 'R05' 'Fail' "Truncated files after the kill: $($zero -join ', ')." '' 'adb stat' }
Flags $false $false $false

# ---- R07 / F03: 15 photos in a row
EnsurePhoto; Tap 'All'; Start-Sleep -Seconds 1; EnsurePhoto; Tap 'Daily'; Start-Sleep -Seconds 2; Tap 'Single' -Exact; Start-Sleep -Seconds 1
$t0 = DeviceNow; $before = ListNames '/sdcard/Pictures/PresetCam' | Where-Object { $_ -like '*.jpg' }
1..15 | ForEach-Object { Tap 'Take photo'; Start-Sleep -Milliseconds 1800 }
Start-Sleep -Seconds 6
$after = ListNames '/sdcard/Pictures/PresetCam' | Where-Object { $_ -like '*.jpg' }
$n = @($after | Where-Object { $_ -notin $before }).Count
$mem = ((& $adb shell "dumpsys meminfo $pkg | grep -m1 'TOTAL PSS'") -replace '\s+', ' ').Trim()
$alive = (& $adb shell pidof $pkg)
if ($n -ge 14 -and $alive) { Res 'R07' 'Pass' "15 presses, $n photos saved, app alive. $mem" '' 'adb ls, meminfo' }
else { Res 'R07' 'Fail' "15 presses, $n photos saved, alive=$([bool]$alive). $mem" '' 'adb ls' }

# ---- N25 / N26: error scan after the batch
$err = (& $adb shell "run-as $pkg cat files/diagnostics/errors.log" | Out-String)
$kinds = ($err -split "`n") | Where-Object { $_ -like '### *' } | ForEach-Object { ($_ -replace '^### \S+ \S+ ', '') -replace '\|.*', '' } | Group-Object | ForEach-Object { "$($_.Count)x $($_.Name.Trim())" }
if ($err -match 'UnsatisfiedLinkError') { Res 'N25' 'Fail' 'UnsatisfiedLinkError in errors.log.' '' 'errors.log' } else { Res 'N25' 'Partial' 'No missing-library error after the camera, merges, RAW and super-resolution ran.' 'ML Kit faces and LiteRT AI not exercised in the batch.' 'errors.log' }
Res 'N26' 'Partial' ("errors.log: " + ($(if ($kinds) { $kinds -join '; ' } else { 'empty' }))) 'Judge after the full batch.' 'errors.log'
"batch2 done"

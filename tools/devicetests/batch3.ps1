param([string]$Build = 'latest', [int]$From = 1, [int]$To = 51, [bool]$SkipFront = $true)
# Batch 3: every built-in preset. Select it, shoot one photo (or record 6 s), check the saved file,
# the log and the screen warnings, and record P01..P51.
$adb = "$env:LOCALAPPDATA\Android\platform-tools\adb.exe"
$set = 'C:\Users\salahhou.LS\PresetCam2\tools\testcases\Set-Result.ps1'
$pkg = 'com.presetcam.debug'
$script:front = $false

function Th { ((& $adb shell "dumpsys thermalservice | grep -m1 'Thermal Status'") -replace '\D', '').Trim() }
function Res([string]$Id, [string]$St, [string]$Act, [string]$Rem = '', [string]$Ev = '') {
    $Rem = ($Rem + " [thermal $(Th)]").Trim()
    & $set -Id $Id -Status $St -Actual $Act -Remarks $Rem -Evidence $Ev -Build $Build | Out-Null
    "{0,-4} {1,-7} {2}" -f $Id, $St, $Act
}
function Events { (& $adb shell "run-as $pkg cat files/diagnostics/events.log" | Out-String) }
function Errors { (& $adb shell "run-as $pkg cat files/diagnostics/errors.log" | Out-String) }
function DeviceNow { (& $adb shell "date '+%Y-%m-%d %H:%M:%S'").Trim() }
function Nodes {
    & $adb shell uiautomator dump /sdcard/ui.xml 2>&1 | Out-Null
    & $adb pull /sdcard/ui.xml "$env:TEMP\ui3.xml" 2>&1 | Out-Null
    ([xml](Get-Content "$env:TEMP\ui3.xml" -Raw -Encoding UTF8)).SelectNodes('//node') | Where-Object { $_.text -or $_.'content-desc' }
}
function Center($n) { $b = [regex]::Matches($n.bounds, '\d+') | ForEach-Object { [int]$_.Value }; return @([int](($b[0] + $b[2]) / 2), [int](($b[1] + $b[3]) / 2)) }
function TapNode($n) { $c = Center $n; & $adb shell input tap $c[0] $c[1] }
function Norm([string]$s) { ($s -replace '[^\p{L}\p{N}/&.+ -]', '').Trim() }
function Warnings { (Nodes | Where-Object { $_.text -match "instead|can.t|crop of|records|falls|slower than|too dark|limit|not available|unavailable|without" } | ForEach-Object { $_.text.Trim() } | Select-Object -Unique) -join ' / ' }
function ErrCount([string]$since) { @((Errors) -split "`n" | Where-Object { $_ -like '### *' -and $_.Substring(4, 19) -ge $since }).Count }
function LogSince([string]$since, [string]$pattern) { ((Events) -split "`n") | Where-Object { $_.Length -gt 24 -and $_.Substring(0, 19) -ge $since -and $_ -match $pattern } }
function Dims([byte[]]$b) {
    for ($i = 2; $i -lt $b.Length - 9; ) {
        if ($b[$i] -ne 0xFF) { $i++; continue }
        $m = $b[$i + 1]
        if ($m -ge 0xC0 -and $m -le 0xC3) { return @(($b[$i + 7] * 256 + $b[$i + 8]), ($b[$i + 5] * 256 + $b[$i + 6])) }
        $i += 2 + ($b[$i + 2] * 256 + $b[$i + 3])
    }
    return @(0, 0)
}
function Be32([byte[]]$b, [int]$p) { [long]$b[$p] * 16777216 + $b[$p + 1] * 65536 + $b[$p + 2] * 256 + $b[$p + 3] }
function Mp4Info([byte[]]$b) {
    $s = [Text.Encoding]::GetEncoding(28591).GetString($b)
    $dur = 0; $w = 0; $h = 0
    $m = $s.IndexOf('mvhd'); if ($m -gt 0) { $ts = Be32 $b ($m + 16); $d = Be32 $b ($m + 20); if ($ts -gt 0) { $dur = [math]::Round($d / $ts, 1) } }
    $pos = 0
    while (($t = $s.IndexOf('tkhd', $pos)) -gt 0) { $ww = [int]((Be32 $b ($t + 4 + 76)) / 65536); $hh = [int]((Be32 $b ($t + 4 + 80)) / 65536); if ($ww -gt 0) { $w = $ww; $h = $hh; break }; $pos = $t + 4 }
    return @($dur, $w, $h)
}
function ListNew([string]$dir, [string]$ext, [string[]]$before) { @((& $adb shell "ls -t $dir 2>/dev/null") -split "`n" | ForEach-Object { $_.Trim() } | Where-Object { $_ -like "*.$ext" -and $_ -notin $before }) }
function ListAll([string]$dir, [string]$ext) { @((& $adb shell "ls -t $dir 2>/dev/null") -split "`n" | ForEach-Object { $_.Trim() } | Where-Object { $_ -like "*.$ext" }) }
function Shutter { Nodes | Where-Object { $_.'content-desc' -match '^(Take photo|Start recording|Stop recording)' } | Select-Object -First 1 }

function SetContext([string]$ctx) {
    $wantFront = $ctx -like 'front*'
    $isFront = -not (Nodes | Where-Object { $_.'content-desc' -like 'Switch to front*' })
    if ($isFront -ne $wantFront) { $n = Nodes | Where-Object { $_.'content-desc' -like 'Switch to*camera*' } | Select-Object -First 1; if ($n) { TapNode $n; Start-Sleep -Seconds 3 } }
    $mode = if ($ctx -like '*video') { 'VIDEO' } else { 'PHOTO' }
    # Photo and Video sit near the start of the mode strip: swipe right first, then left.
    for ($k = 0; $k -lt 10; $k++) {
        $n = Nodes | Where-Object { $_.text -eq $mode } | Select-Object -First 1
        if ($n) { TapNode $n; Start-Sleep -Seconds 2; break }
        if ($k -lt 4) { & $adb shell input swipe 300 2480 1200 2480 300 } else { & $adb shell input swipe 1200 2480 300 2480 300 }
        Start-Sleep -Milliseconds 800
    }
}
function SelectPreset([string]$name) {
    $want = Norm $name
    $n = Nodes | Where-Object { (Norm $_.text) -eq $want } | Select-Object -First 1
    if (-not $n) {
        $all = Nodes | Where-Object { $_.text -match '^All( \d+)?$' -or $_.'content-desc' -match '^All( \d+)?$' } | Select-Object -First 1
        if ($all) { TapNode $all; Start-Sleep -Seconds 1 }
        # The strip scrolls: go to its start, then swipe left step by step looking for the preset.
        $strip = Nodes | Where-Object { $_.text -match '^(Daily|Daylight RAW|Night|Action|Landscape|Food|Portrait 3x|Video 4K30|Reels 1080p|Cinematic|Smooth 60|Slow-mo|Vlog|HDR 60|Smart photo|Moon|Vivid|Mono street|Film 400)' } | Select-Object -First 1
        $y = if ($strip) { (Center $strip)[1] } else { 2300 }
        for ($k = 0; $k -lt 4; $k++) { & $adb shell input swipe 300 $y 1300 $y 200 | Out-Null }
        Start-Sleep -Milliseconds 600
        for ($k = 0; $k -lt 16 -and -not $n; $k++) {
            $n = Nodes | Where-Object { (Norm $_.text) -eq $want } | Select-Object -First 1
            if (-not $n) { & $adb shell input swipe 1260 $y 560 $y 900 | Out-Null; Start-Sleep -Milliseconds 900 }
        }
    }
    if ($n) { Start-Sleep -Milliseconds 500; $n2 = Nodes | Where-Object { (Norm $_.text) -eq $want } | Select-Object -First 1; if ($n2) { $n = $n2 }; TapNode $n; Start-Sleep -Seconds 2; return $true }
    return $false
}

# id, name, context, max seconds to wait for a photo to finish
$plan = @(
 @('P01', 'Daily', 'rear-photo', 20), @('P02', 'Daylight RAW', 'rear-photo', 20), @('P03', 'Portrait 3x', 'rear-photo', 25), @('P04', 'Night', 'rear-photo', 40),
 @('P05', 'Tripod night RAW', 'rear-photo', 240), @('P06', 'Action', 'rear-photo', 20), @('P07', 'Zoom 5x', 'rear-photo', 20), @('P08', 'Video 4K30', 'rear-video', 0),
 @('P09', 'Golden hour', 'rear-photo', 20), @('P10', 'Landscape', 'rear-photo', 20), @('P11', 'Architecture 0.6x', 'rear-photo', 20), @('P12', 'Portrait 3x warm', 'rear-photo', 25),
 @('P13', 'Food', 'rear-photo', 20), @('P14', 'Close-up / macro', 'rear-photo', 20), @('P15', 'Concert', 'rear-photo', 25), @('P16', 'Kids & pets', 'rear-photo', 20),
 @('P17', 'Night city', 'rear-photo', 30), @('P18', 'Selfie natural', 'front-photo', 20), @('P19', 'Selfie bright', 'front-photo', 20), @('P20', 'Selfie warm glow', 'front-photo', 20),
 @('P21', 'Selfie portrait', 'front-photo', 20), @('P22', 'Selfie beauty', 'front-photo', 20), @('P23', 'Selfie night', 'front-photo', 30), @('P24', 'Reels 1080p', 'rear-video', 0),
 @('P25', 'Vlog selfie', 'front-video', 0), @('P26', 'Cinematic 24', 'rear-video', 0), @('P27', 'Cinematic flat', 'rear-video', 0), @('P28', 'Cinematic night', 'rear-video', 0),
 @('P29', 'Smooth 60', 'rear-video', 0), @('P30', 'Slow-mo 240', 'rear-video', 0), @('P31', 'Slow-mo 120', 'rear-video', 0), @('P32', 'Beauty portrait', 'rear-photo', 25),
 @('P33', 'Vivid everyday', 'rear-photo', 20), @('P34', 'True tone', 'rear-photo', 20), @('P35', 'Mono street', 'rear-photo', 20), @('P36', 'Film 400', 'rear-photo', 20),
 @('P37', 'Vivid', 'rear-photo', 20), @('P38', 'Muted fade', 'rear-photo', 20), @('P39', 'Selfie B&W', 'front-photo', 20), @('P40', 'Cinematic B&W', 'rear-video', 0),
 @('P41', 'Cinematic film', 'rear-video', 0), @('P42', 'HDR 60', 'rear-video', 0), @('P43', 'Vlog walk', 'rear-video', 0), @('P44', 'Moon', 'rear-photo', 20),
 @('P45', 'Sport 5x', 'rear-photo', 20), @('P46', 'Street zone focus', 'rear-photo', 20), @('P47', 'Backlit portrait', 'rear-photo', 25), @('P48', 'Snow & beach', 'rear-photo', 20),
 @('P49', 'Smart photo', 'rear-photo', 60), @('P50', 'Night stack', 'rear-photo', 120), @('P51', 'HDR merge', 'rear-photo', 60)
)
# Run contexts together to limit camera switching.
$order = $plan | Sort-Object { switch ($_[2]) { 'rear-photo' { 0 } 'rear-video' { 1 } 'front-photo' { 2 } default { 3 } } }, { [int]($_[0] -replace 'P', '') }
& $adb shell input keyevent KEYCODE_WAKEUP | Out-Null; & $adb shell wm dismiss-keyguard | Out-Null
& $adb shell am force-stop $pkg; & $adb shell monkey -p $pkg -c android.intent.category.LAUNCHER 1 2>&1 | Out-Null; Start-Sleep -Seconds 7
$curCtx = ''
foreach ($p in $order) {
    $id = $p[0]; $name = $p[1]; $ctx = $p[2]; $wait = $p[3]; $num = [int]($id -replace 'P', '')
    if ($num -lt $From -or $num -gt $To) { continue }
    if ($SkipFront -and $ctx -like 'front*') { Res $id 'Not run' 'Skipped: front-camera tests are switched off for now (your request).' 'Run later with -SkipFront:$false.' ''; continue }
    try {
        if ($ctx -ne $curCtx) { SetContext $ctx; $curCtx = $ctx }
        if (-not (SelectPreset $name)) { Res $id 'Blocked' "Preset '$name' not found in the $ctx list." 'Screen automation could not select it.' 'ui dump'; continue }
        $warn = Warnings
        $isVideo = $ctx -like '*video'
        $t0 = DeviceNow
        if ($isVideo) {
            $before = ListAll '/sdcard/Movies/PresetCam' 'mp4'
            $s = Shutter; if (-not $s) { Res $id 'Blocked' 'No shutter button found.' '' 'ui dump'; continue }
            TapNode $s; Start-Sleep -Seconds 6
            $s = Shutter; if ($s) { TapNode $s }; Start-Sleep -Seconds 4
            $new = ListNew '/sdcard/Movies/PresetCam' 'mp4' $before
            if ($new) {
                $f = "$env:TEMP\v.mp4"; & $adb pull "/sdcard/Movies/PresetCam/$(@($new)[0])" $f 2>&1 | Out-Null
                $b = [IO.File]::ReadAllBytes($f); Remove-Item $f
                $i = Mp4Info $b; $kb = [int]($b.Length / 1024)
                $ec = ErrCount $t0
                $st = if ($ec -eq 0 -and $i[0] -ge 3) { 'Partial' } else { 'Fail' }
                Res $id $st "Recorded $(@($new)[0]): $($i[0]) s, $($i[1])x$($i[2]), $kb KB, $ec new errors. Warnings on screen: $(if ($warn) { $warn } else { 'none' })." 'Saved and error-free; frame rate, codec and picture not judged (no ffprobe).' 'adb pull, mp4 header'
            } else { Res $id 'Fail' "No video saved. Warnings: $warn" 'Tap-to-start/tap-to-stop may not be how this preset records.' 'adb ls' }
        } else {
            $before = ListAll '/sdcard/Pictures/PresetCam' 'jpg'; $beforeD = ListAll '/sdcard/Pictures/PresetCam' 'dng'
            $s = Shutter; if (-not $s) { Res $id 'Blocked' 'No shutter button found.' '' 'ui dump'; continue }
            TapNode $s
            $end = (Get-Date).AddSeconds($wait); $fin = $null
            while ((Get-Date) -lt $end -and -not $fin) { Start-Sleep -Seconds 3; $fin = LogSince $t0 'Photo .*finished in|saved content' | Select-Object -Last 1 }
            Start-Sleep -Seconds 3
            $new = ListNew '/sdcard/Pictures/PresetCam' 'jpg' $before; $newD = ListNew '/sdcard/Pictures/PresetCam' 'dng' $beforeD
            $ec = ErrCount $t0
            $bound = (LogSince $t0 'Bound|Capture ' | Select-Object -First 1); $rb = (LogSince $t0 'Read-back' | Select-Object -Last 1)
            if ($new -or $newD) {
                $info = ''
                if ($new) {
                    $f = "$env:TEMP\p.jpg"; & $adb pull "/sdcard/Pictures/PresetCam/$(@($new)[0])" $f 2>&1 | Out-Null
                    $b = [IO.File]::ReadAllBytes($f); Remove-Item $f; $d = Dims $b
                    $info = "$(@($new)[0]) $($d[0])x$($d[1]) $([int]($b.Length / 1024)) KB"
                }
                if ($newD) { $info += " + DNG $(@($newD)[0])" }
                $st = if ($ec -eq 0) { 'Partial' } else { 'Fail' }
                $rbs = if ($rb) { ($rb -replace '^.*Read-back ', 'read-back ') } else { 'no read-back line' }
                Res $id $st "Saved $info; $ec new errors; $rbs; $(if ($bound) { ($bound -replace '^\S+ \S+ \S+ \[\w+\] ', '').Substring(0, [Math]::Min(150, ($bound -replace '^\S+ \S+ \S+ \[\w+\] ', '').Length)) }). Warnings on screen: $(if ($warn) { $warn } else { 'none' })." 'Saved and error-free; exposure, colour and the look were not judged by eye.' 'adb pull, events.log'
            } else { Res $id 'Fail' "No photo saved within $wait s. $ec new errors. Warnings: $warn" '' 'events.log' }
        }
    } catch { Res $id 'Blocked' "Script error: $($_.Exception.Message)" '' '' }
}
"batch3 done"

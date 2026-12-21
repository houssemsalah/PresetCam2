param([string]$Build = '64fc83c')
# Front-camera presets. The app exposes no accessibility nodes on the front camera, so presets are
# found by OCR of a screenshot and the shutter is tapped by position.
$adb = "$env:LOCALAPPDATA\Android\platform-tools\adb.exe"
$sd = 'C:\Users\salahhou.LS\AppData\Local\Temp\claude\072ea45479ddb219\50c572c8-5c2d-4efa-bffa-441baeeb5513\scratchpad'
$set = 'C:\Users\salahhou.LS\PresetCam2\tools\testcases\Set-Result.ps1'
$pkg = 'com.presetcam.debug'
$shutter = @(720, 2760)
$stripY = 2356

function Ocr { & "$sd\ocr.ps1" }
function Now { (& $adb shell "date '+%Y-%m-%d %H:%M:%S'").Trim() }
function Events { (& $adb shell "run-as $pkg cat files/diagnostics/events.log" | Out-String) -split "`n" }
function Errs([string]$since) { @((& $adb shell "run-as $pkg cat files/diagnostics/errors.log" | Out-String) -split "`n" | Where-Object { $_ -like '### *' -and $_.Substring(4, 19) -ge $since }).Count }
function Names([string]$dir, [string]$ext) { @((& $adb shell "ls $dir 2>/dev/null") -split "`n" | ForEach-Object { $_.Trim() } | Where-Object { $_ -like "*.$ext" }) }
function Find([string]$name) {
    # Strip to its start, then step through it.
    for ($k = 0; $k -lt 4; $k++) { & $adb shell input swipe 300 $stripY 1300 $stripY 200 | Out-Null }
    Start-Sleep -Milliseconds 700
    for ($k = 0; $k -lt 14; $k++) {
        $hit = Ocr | Where-Object { $_.Y -gt 2300 -and $_.Y -lt 2420 -and ($_.Text -replace '[^\w&/ ]', '').Trim() -eq $name } | Select-Object -First 1
        if ($hit) { return $hit }
        & $adb shell input swipe 1260 $stripY 560 $stripY 900 | Out-Null; Start-Sleep -Milliseconds 900
    }
    return $null
}
function Mode([string]$m) {
    for ($k = 0; $k -lt 6; $k++) {
        $hit = Ocr | Where-Object { $_.Text -eq $m -and $_.Y -gt 2440 -and $_.Y -lt 2530 } | Select-Object -First 1
        if ($hit) { & $adb shell input tap $hit.X $hit.Y | Out-Null; Start-Sleep -Seconds 2; return $true }
        & $adb shell input swipe 300 2483 1200 2483 300 | Out-Null; Start-Sleep -Milliseconds 800
    }
    return $false
}
function Rec([string]$id, [string]$st, [string]$act) {
    & $set -Id $id -Status $st -Build $Build -Actual $act -Remarks 'Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera.' -Evidence 'events.log, saved file' | Out-Null
    "{0,-4} {1,-7} {2}" -f $id, $st, $act
}

$plan = @(@('P18', 'Selfie natural', 'PHOTO'), @('P19', 'Selfie bright', 'PHOTO'), @('P20', 'Selfie warm glow', 'PHOTO'), @('P21', 'Selfie portrait', 'PHOTO'),
    @('P22', 'Selfie beauty', 'PHOTO'), @('P23', 'Selfie night', 'PHOTO'), @('P39', 'Selfie B&W', 'PHOTO'), @('P25', 'Vlog selfie', 'VIDEO'))
& $adb shell input keyevent KEYCODE_WAKEUP | Out-Null
foreach ($p in $plan) {
    $id, $name, $mode = $p
    $null = Mode $mode
    $hit = Find $name
    if (-not $hit) { Rec $id 'Blocked' "Preset '$name' not found on the front strip by OCR."; continue }
    & $adb shell input tap $hit.X $hit.Y | Out-Null; Start-Sleep -Seconds 3
    $t0 = Now
    if ($mode -eq 'VIDEO') {
        $before = Names '/sdcard/Movies/PresetCam' 'mp4'
        & $adb shell input tap $shutter[0] $shutter[1] | Out-Null; Start-Sleep -Seconds 6
        & $adb shell input tap $shutter[0] $shutter[1] | Out-Null; Start-Sleep -Seconds 5
        $new = @(Names '/sdcard/Movies/PresetCam' 'mp4' | Where-Object { $_ -notin $before })
        $rb = (Events | Where-Object { $_.Length -gt 24 -and $_.Substring(0, 19) -ge $t0 -and $_ -match 'Recording (started|saved)|finaliz' }) -join ' / '
        $st = if ($new.Count) { 'Partial' } else { 'Fail' }
        Rec $id $st "New video: $(if ($new.Count) { @($new)[0] } else { 'none' }); $(Errs $t0) new errors; log: $($rb.Substring(0, [Math]::Min(200, $rb.Length)))"
    } else {
        $before = Names '/sdcard/Pictures/PresetCam' 'jpg'
        & $adb shell input tap $shutter[0] $shutter[1] | Out-Null
        $new = @()
        for ($i = 0; $i -lt 15 -and -not $new.Count; $i++) { Start-Sleep -Seconds 2; $new = @(Names '/sdcard/Pictures/PresetCam' 'jpg' | Where-Object { $_ -notin $before }) }
        Start-Sleep -Seconds 2
        $rb = Events | Where-Object { $_.Length -gt 24 -and $_.Substring(0, 19) -ge $t0 -and $_ -match 'Read-back' } | Select-Object -Last 1
        $rbText = if ($rb) { $rb.Substring(24).Trim() } else { 'no read-back line' }
        $asPlanned = $rb -match [regex]::Escape($name)
        $st = if ($new.Count -and $asPlanned) { 'Partial' } elseif ($new.Count) { 'Partial' } else { 'Fail' }
        Rec $id $st "New photo: $(if ($new.Count) { @($new)[0] } else { 'none' }); $(Errs $t0) new errors; $rbText"
    }
}
"front done"

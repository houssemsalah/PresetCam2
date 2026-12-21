param([string]$Build = 'cd6c89f')
# Editor tools: N16 areas (Exposure with Top / sky), N17 Defringe, N18 Moire, N19 Halation. Each: open tool, apply, save, check a new JPEG.
$adb = "$env:LOCALAPPDATA\Android\platform-tools\adb.exe"
$set = 'C:\Users\salahhou.LS\PresetCam2\tools\testcases\Set-Result.ps1'
$pkg = 'com.presetcam.debug'

function Nodes {
    & $adb shell uiautomator dump /sdcard/ui.xml 2>&1 | Out-Null
    & $adb pull /sdcard/ui.xml "$env:TEMP\ed.xml" 2>&1 | Out-Null
    [xml]$x = Get-Content "$env:TEMP\ed.xml" -Raw -Encoding UTF8
    $x.SelectNodes('//node')
}
function Center($n) { $b = [regex]::Matches($n.bounds, '\d+'); @([int](([int]$b[0].Value + [int]$b[2].Value) / 2), [int](([int]$b[1].Value + [int]$b[3].Value) / 2)) }
# Tap the LOWEST node whose text or description matches (the tool row sits under the sliders).
function TapLow([string]$pattern) {
    $n = Nodes | Where-Object { $_.text -match $pattern -or $_.'content-desc' -match $pattern } | Sort-Object { (Center $_)[1] } | Select-Object -Last 1
    if (-not $n) { return $false }
    $c = Center $n; & $adb shell input tap $c[0] $c[1] | Out-Null; Start-Sleep -Milliseconds 1200; return $true
}
function Has([string]$pattern) { [bool](Nodes | Where-Object { $_.text -match $pattern -or $_.'content-desc' -match $pattern }) }
function NewestJpg { (& $adb shell "ls -t /sdcard/Pictures/PresetCam/*.jpg | head -1").Trim() }
function OpenEditor([string]$tab) {
    & $adb shell am force-stop $pkg | Out-Null
    & $adb shell monkey -p $pkg -c android.intent.category.LAUNCHER 1 2>&1 | Out-Null
    Start-Sleep -Seconds 5
    $null = TapLow '^Edit last photo'
    Start-Sleep -Seconds 4
    $null = TapLow "^$tab$"
    Start-Sleep -Seconds 1
}
function FindTool([string]$pattern) {
    for ($k = 0; $k -lt 4; $k++) {
        if (TapLow $pattern) { return $true }
        # scroll the tool row left
        $row = Nodes | Where-Object { $_.text -match '^(Defringe|Noise|Exposure|Brightness|Vibrance|Texture|Vignette|Grain)$' } | Select-Object -First 1
        $y = if ($row) { (Center $row)[1] } else { 2600 }
        & $adb shell input swipe 1200 $y 300 $y 300 | Out-Null; Start-Sleep -Milliseconds 800
    }
    return $false
}
function RunTool([string]$id, [string]$tab, [string]$tool, [string]$area) {
    OpenEditor $tab
    if (-not (FindTool "^$tool")) { & $set -Id $id -Status Fail -Build $Build -Actual "Tool '$tool' not found on the $tab tab." -Remarks '' -Evidence 'uiautomator' | Out-Null; "$id Fail: $tool not found"; return }
    Start-Sleep -Seconds 1
    $chips = Has '^Whole photo$'
    $areaOk = $true
    if ($area) { $areaOk = TapLow ([regex]::Escape($area)) }
    $applied = TapLow "^Apply $tool"
    Start-Sleep -Seconds 2
    $before = NewestJpg
    $saved = TapLow '^Save$'
    $after = $before
    for ($i = 0; $i -lt 15 -and $after -eq $before; $i++) { Start-Sleep -Seconds 2; $after = NewestJpg }
    $err = & $adb shell "run-as $pkg tail -n 5 files/diagnostics/errors.log" | Out-String
    $ok = $applied -and ($after -ne $before)
    $st = if ($ok -and (-not $area -or ($chips -and $areaOk))) { 'Pass' } elseif ($ok) { 'Partial' } else { 'Fail' }
    $act = "Opened $tool on the $tab tab; area chips shown=$chips; area '$area' picked=$areaOk; applied=$applied; saved new file=$($after -ne $before) ($after)."
    & $set -Id $id -Status $st -Build $Build -Actual $act -Remarks 'Automated through the UI; visual quality of the effect not judged.' -Evidence 'uiautomator, saved JPEG' | Out-Null
    "$id $st $act"
}
& $adb shell input keyevent KEYCODE_WAKEUP | Out-Null
RunTool 'N16' 'Light' 'Exposure' 'Top / sky'
RunTool 'N17' 'Detail' 'Defringe' ''
RunTool 'N18' 'Detail' 'Moir' ''
RunTool 'N19' 'Detail' 'Halation' ''
"editor done"

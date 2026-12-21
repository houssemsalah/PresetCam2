param([string]$Tap = "", [string]$Find = "", [int]$Swipe = 0, [int]$Max = 60, [switch]$Exact)
# Drives the phone: optional tap on the first element whose text or description contains $Tap,
# optional swipes up, then lists what is on screen (filtered by $Find).
$adb = "$env:LOCALAPPDATA\Android\platform-tools\adb.exe"
function Dump {
    & $adb shell uiautomator dump /sdcard/ui.xml | Out-Null
    & $adb pull /sdcard/ui.xml "$env:TEMP\ui.xml" | Out-Null
    $x = [xml](Get-Content "$env:TEMP\ui.xml" -Raw -Encoding UTF8)
    $x.SelectNodes('//node') | Where-Object { $_.text -or $_.'content-desc' }
}
if ($Tap) {
    $node = if ($Exact) {
        Dump | Where-Object { $_.text -eq $Tap -or $_.'content-desc' -eq $Tap } | Select-Object -First 1
    } else {
        Dump | Where-Object { $_.text -like "*$Tap*" -or $_.'content-desc' -like "*$Tap*" } | Select-Object -First 1
    }
    if (-not $node) { "NOT FOUND: $Tap" } else {
        $b = [regex]::Matches($node.bounds, '\d+') | ForEach-Object { [int]$_.Value }
        & $adb shell input tap ([int](($b[0] + $b[2]) / 2)) ([int](($b[1] + $b[3]) / 2))
        "tapped: $($node.text)$($node.'content-desc')"
        Start-Sleep -Seconds 2
    }
}
for ($i = 0; $i -lt $Swipe; $i++) { & $adb shell input swipe 720 2200 720 900 300; Start-Sleep -Milliseconds 700 }
Dump | Where-Object { -not $Find -or $_.text -like "*$Find*" -or $_.'content-desc' -like "*$Find*" } | Select-Object -First $Max | ForEach-Object { "$($_.text)|$($_.'content-desc')" }

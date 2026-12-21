# Appends Appendix A (index) and Appendix B (every non-Pass test in full, with evidence images) to
# docs/FIX_PLAN.md, from docs/test-cases.csv. Run after every test round; it replaces the old appendices.
# Images: 640-px copies in docs/evidence (make them from the phone files first).
param([string]$Repo = (Resolve-Path "$PSScriptRoot\..\..").Path)
$plan = Join-Path $Repo 'docs\FIX_PLAN.md'
$csv = Join-Path $Repo 'docs\test-cases.csv'
$evidence = Join-Path $Repo 'docs\evidence'

$map = @{}
function M($r, $ids) { foreach ($i in $ids -split ' ') { $map[$i] = $r } }
M 'R23 - look photos save the LUT atlas' 'P09 P13 P17 P19 P20 P22 P32 P33 P34 P35 P36 P37 P38 P39 L03 L04 L05 L07 L08 L09 L10 L11 L12 L13 L14 L15 L16 L17 L18 L19 L20'
M 'R24 - Portrait 3x saves a 1x photo' 'P03'
M 'R1 - out of memory (three paths, two crashes)' 'F04 F05 F09 M02 M06 C01 P49 P50 N02 N13 M08 M01'
M 'R2 - editor tools unreachable' 'N16 N17 N18 N19 E06 E04'
M 'R3 - 3x lens refused for RAW' 'C03 N27'
M 'R4 - manual still hangs / slowest-shutter clamp' 'C07 ST23'
M 'R5 - video label vs saved file' 'V01 V10 N11 P08 P24 P40'
M 'R6 - slow motion encodes too few frames' 'V04'
M 'R7 - Ultra HDR and lens fallback' 'C04 ST06 ST08'
M 'R8 - megapixel choice saves 1920x1440' 'C06 ST17'
M 'R9 - capture while the camera reopens' 'P05'
M 'R10 - front camera exposes no accessibility tree' 'C14 P25 P18 P21 P23'
M 'R11 - hold-for-burst stops at 0 photos' 'ST19 C11 F03'
M 'R13 - skin under looks' 'L21 L22 ST13'
M 'R14 - smaller defects' 'N15 C18 ST32 N26 F02 C16'
M 'R15 - RAW developer orientation and brightness' 'N05 N06'
M 'R16 - 5x darker and more saturated (looks part withdrawn)' 'Q18 L01 L02 L06'
M 'R17 - heat guard too eager' 'R04'
M 'R18 - long recordings stop early' 'V09'
M 'R19 - works, core claim unproven' 'G02 G08 G09 G10 G11 G12 G13 G14 G15 G16 G17 G18 G19 G20 G21 C12 K06 ST33 ST34 V03 ST09 C08'
M 'Test harness - rerun, not an app bug' 'P26 P27 P28 P29 P30 P31 P41 P42 P43 P12'
M 'Needs you in person' 'N03 N08 M04 M05 R03 Q20 ST25'
$qz = @{ Q14 = '0.6'; Q15 = '0.6'; Q18 = '5' }

function Cut($s, $n) { $s = ($s -replace '\s+', ' ' -replace '\|', '/').Trim(); if ($s.Length -gt $n) { $s.Substring(0, $n) + '...' } else { $s } }
function Clean($s) { ($s -replace "`r", '').Trim() }

$text = [IO.File]::ReadAllText($plan)
$cut = $text.IndexOf('## Appendix A')
if ($cut -gt 0) { $text = $text.Substring(0, $text.LastIndexOf('---', $cut)).TrimEnd() }

$c = Import-Csv $csv -Encoding UTF8
$order = @{ 'Fail' = 0; 'Blocked' = 1; 'Skipped' = 2; 'Not run' = 3; 'Partial' = 4 }
$rows = $c | Where-Object { $_.Status -ne 'Pass' } | Sort-Object { $order[$_.Status] }, ID
$sb = New-Object Text.StringBuilder
[void]$sb.AppendLine("`n`n---`n`n## Appendix A - index of every test that is not a plain Pass`n")
[void]$sb.AppendLine("Generated from ``docs/test-cases.csv`` on $(Get-Date -Format 'yyyy-MM-dd HH:mm') ($($rows.Count) tests). Cause = root cause above; ``-`` = works, only the open check in *Gap* is missing.`n")
[void]$sb.AppendLine('| ID | Status | Test | What happened | Gap / finding | Cause | Build |')
[void]$sb.AppendLine('|---|---|---|---|---|---|---|')
foreach ($r in $rows) { $cause = if ($map.ContainsKey($r.ID)) { $map[$r.ID].Split(' ')[0] } else { '-' }; [void]$sb.AppendLine("| [$($r.ID)](#$($r.ID.ToLower())) | $($r.Status) | $(Cut $r.Title 40) | $(Cut $r.'Actual result' 220) | $(Cut $r.Remarks 150) | $cause | $($r.Build) |") }

[void]$sb.AppendLine("`n---`n`n## Appendix B - every non-Pass test in full, with its images`n")
[void]$sb.AppendLine("Images are 640-px copies in ``docs/evidence/`` (front-camera shots are kept out of git). Full-resolution originals, the Samsung pairs and all diagnostic logs are on the PC in ``C:\Users\salahhou.LS\PresetCamEvidence``. Videos were not kept.`n")
foreach ($r in $rows) {
    $cause = if ($map.ContainsKey($r.ID)) { $map[$r.ID] } else { 'none - the feature worked; only the gap below is open' }
    [void]$sb.AppendLine("### $($r.ID)`n")
    [void]$sb.AppendLine("**$(Clean $r.Title)** - **$($r.Status)** · Priority $($r.Priority) · $($r.Area) · Root cause: $cause · Build $($r.Build) · Tested $($r.'Tested on') · $($r.Who) · Spec $($r.'Spec ref')`n")
    [void]$sb.AppendLine("**What it checks.** $(Clean $r.Description)`n")
    if ($r.Preconditions) { [void]$sb.AppendLine("**Preconditions.** $(Clean $r.Preconditions)`n") }
    [void]$sb.AppendLine("**Steps.**`n"); (Clean $r.Steps) -split "`n" | ForEach-Object { [void]$sb.AppendLine("    $_") }; [void]$sb.AppendLine()
    [void]$sb.AppendLine("**Expected.** $(Clean $r.'Expected result')`n")
    [void]$sb.AppendLine("**What happened.**`n"); (Clean $r.'Actual result') -split "`n" | ForEach-Object { [void]$sb.AppendLine("> $_") }; [void]$sb.AppendLine()
    if ($r.Remarks) { [void]$sb.AppendLine("**Remarks / gap.** $(Clean $r.Remarks)`n") }
    if ($r.Evidence) { [void]$sb.AppendLine("**Evidence.** $(Clean $r.Evidence)`n") }
    $all = $r.'Actual result' + ' ' + $r.Evidence
    $pics = @([regex]::Matches($all, 'PC_[A-Z_]*\d{8}_\d{6}(_\d+)?\.jpg') | ForEach-Object Value | Select-Object -Unique | Where-Object { Test-Path (Join-Path $evidence $_) } | ForEach-Object { "![$_](evidence/$_)" })
    if ($r.ID -like 'Q*' -and $r.ID -notin 'Q17', 'Q20') { $z = if ($qz.ContainsKey($r.ID)) { $qz[$r.ID] } else { '1' }; $pics += "![Samsung ${z}x](evidence/Q_samsung_$z.jpg)"; $pics += "![PresetCam ${z}x](evidence/Q_presetcam_$z.jpg)" }
    $other = @([regex]::Matches($all, 'PC_[A-Z_]*\d{8}_\d{6}(_\d+)?\.(dng|mp4)') | ForEach-Object Value | Select-Object -Unique)
    if ($pics.Count) { [void]$sb.AppendLine("**Images.**`n"); [void]$sb.AppendLine(($pics -join ' ')); [void]$sb.AppendLine() }
    if ($other.Count) { [void]$sb.AppendLine("**Other files (full size on the PC):** $($other -join ', ')`n") }
}
[IO.File]::WriteAllText($plan, $text + $sb.ToString(), (New-Object Text.UTF8Encoding $false))
"Appendix rebuilt: $($rows.Count) tests"

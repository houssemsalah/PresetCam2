# Writes docs/TEST_RESULTS.md from docs/test-cases.csv: totals, a table per area, every failure and
# partial result with its actual result and remarks.
$csv = Join-Path $PSScriptRoot '..\..\docs\test-cases.csv'
$out = Join-Path $PSScriptRoot '..\..\docs\TEST_RESULTS.md'
$rows = Import-Csv -Path $csv -Encoding UTF8
$states = 'Pass', 'Fail', 'Partial', 'Blocked', 'Not run', 'Skipped'
$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine('# Test results')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('Generated from `docs/test-cases.csv` by `tools/testcases/Build-Report.ps1`. Record a result with')
[void]$sb.AppendLine('`tools/testcases/Set-Result.ps1`. Details of every case (description, steps, expected result) are in the CSV.')
[void]$sb.AppendLine('')
[void]$sb.AppendLine("Total: $($rows.Count) cases. " + (($states | ForEach-Object { $n = @($rows | Where-Object Status -eq $_).Count; "$_ $n" }) -join ', ') + '.')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('| Area | Cases | Pass | Fail | Partial | Blocked | Not run | Skipped |')
[void]$sb.AppendLine('|---|---:|---:|---:|---:|---:|---:|---:|')
foreach ($g in ($rows | Group-Object Area)) {
    $c = $states | ForEach-Object { $s = $_; @($g.Group | Where-Object Status -eq $s).Count }
    [void]$sb.AppendLine("| $($g.Name) | $($g.Count) | $($c -join ' | ') |")
}
foreach ($s in 'Fail', 'Partial', 'Blocked', 'Skipped') {
    $list = @($rows | Where-Object Status -eq $s)
    if ($list.Count -eq 0) { continue }
    [void]$sb.AppendLine('')
    [void]$sb.AppendLine("## $s ($($list.Count))")
    [void]$sb.AppendLine('')
    foreach ($r in $list) {
        [void]$sb.AppendLine("- **$($r.ID) $($r.Title)** (build $($r.Build), $($r.'Tested on')): $($r.'Actual result')" + $(if ($r.Remarks) { " *$($r.Remarks)*" } else { '' }))
    }
}
[IO.File]::WriteAllText((Resolve-Path (Split-Path $out)).Path + '\TEST_RESULTS.md', $sb.ToString(), (New-Object System.Text.UTF8Encoding $false))
"docs/TEST_RESULTS.md updated"

# ---- docs/TEST_TABLE.md: the same cases as readable tables to tick off and review with an AI.
$icon = @{
    'Pass' = [string][char]0x2705; 'Fail' = [string][char]0x274C; 'Partial' = [string][char]0x26A0
    'Blocked' = [string][char]0x26D4; 'Not run' = [string][char]0x2610; 'Skipped' = 'K'
}
function Cell([string]$s) { ($s -replace '\|', '/' -replace "`r?`n", '<br>').Trim() }
$tb = New-Object System.Text.StringBuilder
[void]$tb.AppendLine('# Test table')
[void]$tb.AppendLine('')
[void]$tb.AppendLine('Generated from `docs/test-cases.csv`. Tick, fail or comment on a row, or paste a section to an AI and ask it')
[void]$tb.AppendLine('to check the results against the logs. Status: ' + (($states | ForEach-Object { "$($icon[$_]) $_" }) -join ', ') + '.')
[void]$tb.AppendLine('**Who:** Auto = run over USB by the assistant, You = needs you physically, Both = you set up, it checks.')
[void]$tb.AppendLine('')
[void]$tb.AppendLine("Total: $($rows.Count) cases. " + (($states | ForEach-Object { $n = @($rows | Where-Object Status -eq $_).Count; "$($icon[$_]) $n" }) -join '  '))
[void]$tb.AppendLine('')
foreach ($g in ($rows | Group-Object Area)) {
    [void]$tb.AppendLine("## $($g.Name) ($($g.Count))")
    [void]$tb.AppendLine('')
    [void]$tb.AppendLine('| Done | ID | Test | Steps | Expected result | Who | Status | Result and remarks |')
    [void]$tb.AppendLine('|:-:|---|---|---|---|---|:-:|---|')
    foreach ($r in $g.Group) {
        $test = "**$(Cell $r.Title)**<br>$(Cell $r.Description)"
        if ($r.Preconditions) { $test += "<br>*Needs:* $(Cell $r.Preconditions)" }
        $res = Cell $r.'Actual result'
        if ($r.Remarks) { $res += "<br>*$(Cell $r.Remarks)*" }
        if ($r.Build) { $res += "<br>build $($r.Build), $($r.'Tested on')" }
        $done = if ($r.Status -eq 'Pass') { '[x]' } else { '[ ]' }
        [void]$tb.AppendLine("| $done | $($r.ID) | $test | $(Cell $r.Steps) | $(Cell $r.'Expected result') | $($r.Who) | $($icon[$r.Status]) | $res |")
    }
    [void]$tb.AppendLine('')
}
[IO.File]::WriteAllText((Resolve-Path (Split-Path $out)).Path + '\TEST_TABLE.md', $tb.ToString(), (New-Object System.Text.UTF8Encoding $false))
"docs/TEST_TABLE.md updated"

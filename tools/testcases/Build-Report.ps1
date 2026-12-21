# Writes docs/TEST_RESULTS.md from docs/test-cases.csv: totals, a table per area, every failure and
# partial result with its actual result and remarks.
$csv = Join-Path $PSScriptRoot '..\..\docs\test-cases.csv'
$out = Join-Path $PSScriptRoot '..\..\docs\TEST_RESULTS.md'
$rows = Import-Csv -Path $csv -Encoding UTF8
$states = 'Pass', 'Fail', 'Partial', 'Blocked', 'Not run'
$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine('# Test results')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('Generated from `docs/test-cases.csv` by `tools/testcases/Build-Report.ps1`. Record a result with')
[void]$sb.AppendLine('`tools/testcases/Set-Result.ps1`. Details of every case (description, steps, expected result) are in the CSV.')
[void]$sb.AppendLine('')
[void]$sb.AppendLine("Total: $($rows.Count) cases. " + (($states | ForEach-Object { $n = @($rows | Where-Object Status -eq $_).Count; "$_ $n" }) -join ', ') + '.')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('| Area | Cases | Pass | Fail | Partial | Blocked | Not run |')
[void]$sb.AppendLine('|---|---:|---:|---:|---:|---:|---:|')
foreach ($g in ($rows | Group-Object Area)) {
    $c = $states | ForEach-Object { $s = $_; @($g.Group | Where-Object Status -eq $s).Count }
    [void]$sb.AppendLine("| $($g.Name) | $($g.Count) | $($c -join ' | ') |")
}
foreach ($s in 'Fail', 'Partial', 'Blocked') {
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

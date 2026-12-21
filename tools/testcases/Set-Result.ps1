# Records the result of one test case in docs/test-cases.csv and refreshes docs/TEST_RESULTS.md.
# Example: .\Set-Result.ps1 -Id N01 -Status Pass -Actual "Merge 34 s, 5774x4330" -Build 5f0e112
param(
    [Parameter(Mandatory)][string]$Id,
    [Parameter(Mandatory)][ValidateSet('Not run', 'Pass', 'Fail', 'Partial', 'Blocked', 'Skipped')][string]$Status,
    [string]$Actual = '',
    [string]$Remarks = '',
    [string]$Evidence = '',
    [string]$Build = ''
)
$csv = Join-Path $PSScriptRoot '..\..\docs\test-cases.csv'
$rows = Import-Csv -Path $csv -Encoding UTF8
$r = $rows | Where-Object { $_.ID -eq $Id }
if (-not $r) { throw "No test case $Id" }
$r.Status = $Status
if ($Actual) { $r.'Actual result' = $Actual }
if ($Remarks) { $r.Remarks = $Remarks }
if ($Evidence) { $r.Evidence = $Evidence }
if ($Build) { $r.Build = $Build }
$r.'Tested on' = Get-Date -Format 'yyyy-MM-dd HH:mm'
$rows | Export-Csv -Path $csv -NoTypeInformation -Encoding UTF8
& (Join-Path $PSScriptRoot 'Build-Report.ps1') | Out-Null
"$Id -> $Status"

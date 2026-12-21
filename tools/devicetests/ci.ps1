param([string]$Sha, [switch]$Wait)
# Reports the PresetCam Android CI run for a commit: steps and failure annotations.
# Uses the GitHub login stored for git (never printed).
$f = "$env:TEMP\gcin.txt"
[System.IO.File]::WriteAllText($f, "protocol=https`nhost=github.com`n`n", (New-Object System.Text.ASCIIEncoding))
$env:GCM_INTERACTIVE = 'never'
$out = cmd /c "git credential fill < `"$f`"" 2>&1
Remove-Item $f
$tok = (($out | Where-Object { $_ -like 'password=*' }) -replace '^password=', '')
$h = @{ 'User-Agent' = 'presetcam-ci-check'; Authorization = "Bearer $tok" }
$api = 'https://api.github.com/repos/houssemsalah/PresetCam2'
$run = $null
for ($i = 0; $i -lt 30 -and -not $run; $i++) {
    $runs = Invoke-RestMethod -Uri "$api/actions/runs?branch=claude/presetcam-0.14.0-auto-colour&per_page=10" -Headers $h
    $run = $runs.workflow_runs | Where-Object { $_.head_sha -like "$Sha*" -and $_.name -eq 'PresetCam Android' } | Select-Object -First 1
    if (-not $run) { Start-Sleep -Seconds 10 }
}
if (-not $run) { "no run for $Sha"; exit 0 }
$jobs = $null
for ($i = 0; $i -lt 120; $i++) {
    $r = Invoke-RestMethod -Uri "$api/actions/runs/$($run.id)" -Headers $h
    $jobs = Invoke-RestMethod -Uri "$api/actions/runs/$($run.id)/jobs" -Headers $h
    $built = $jobs.jobs[0].steps | Where-Object { $_.name -eq 'Build debug APK' -and $_.status -eq 'completed' }
    if (-not $Wait -or $r.status -eq 'completed' -or $built) { break }
    Start-Sleep -Seconds 20
}
"run $($run.id) $($r.status) $($r.conclusion)"
foreach ($s in $jobs.jobs[0].steps) { if ($s.conclusion -or $s.status -ne 'queued') { "  $($s.name): $($s.status) $($s.conclusion)" } }
$a = Invoke-RestMethod -Uri "$api/check-runs/$($jobs.jobs[0].id)/annotations" -Headers $h
$a | Where-Object { $_.annotation_level -eq 'failure' -and $_.message -notlike 'Process completed*' } | ForEach-Object { "FAIL $($_.title) :: $($_.message)" }

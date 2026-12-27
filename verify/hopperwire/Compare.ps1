param(
    [Parameter(Mandatory=$true)][string] $PaperClasspath,
    [Parameter(Mandatory=$true)][string] $CoreJar,
    [string] $JdkBin = "$env:JAVA_HOME/bin"
)
$ErrorActionPreference = 'Stop'
$folder = Join-Path ([System.IO.Path]::GetTempPath()) ('pg-hopperwire-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $folder | Out-Null
$core = (Resolve-Path -LiteralPath $CoreJar).Path
& "$JdkBin/javac.exe" -proc:none -cp "$PaperClasspath" -d "$folder" "$PSScriptRoot/Real.java"
if ($LASTEXITCODE) { throw 'Could not compile the Paper fixture' }
$results = @{}
foreach ($kind in @('base','core')) {
    $options = @()
    if ($kind -eq 'core') { $options = @("-javaagent:$core") }
    $log = Join-Path $folder "$kind.log"
    & "$JdkBin/java.exe" @options -Xmx768M -cp "$folder;$PaperClasspath" Real > "$log"
    if ($LASTEXITCODE) { throw "Fixture failed. Inspect $log" }
    $rows = Get-Content -LiteralPath $log
    $report = @($rows | Where-Object {$_ -match '^RESULT '})
    if ($report.Count -ne 3 -or $rows -notcontains 'OK') { throw "Incomplete report in $log" }
    if ($kind -eq 'core' -and $rows -notcontains 'ACTIVE hopper=2 wire=2 errors=0') { throw "Core coverage failed in $log" }
    $results[$kind] = $report -join [Environment]::NewLine
    Write-Output $report
}
if ($results.base -cne $results.core) { throw "Paper and Core results differ in $folder" }
Write-Output "PASS $folder"

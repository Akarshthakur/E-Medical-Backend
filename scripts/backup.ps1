# Backs up the database and the uploaded files. Run it once a day, see the README.
# Settings come from environment variables or the .env file, the same ones the backend uses.
param(
    [string]$BackupDir,
    [int]$KeepDays = 14
)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
if (-not $BackupDir) { $BackupDir = Join-Path $project 'backups' }

$settings = @{}
$envFile = Join-Path $project '.env'
if (Test-Path $envFile) {
    foreach ($line in Get-Content $envFile -Encoding UTF8) {
        if ($line -match '^\s*([A-Za-z_]+)\s*=\s*(.*)$') { $settings[$Matches[1]] = $Matches[2] }
    }
}
function Get-Setting($name, $default) {
    $value = [Environment]::GetEnvironmentVariable($name)
    if (-not $value) { $value = $settings[$name] }
    if ($value) { $value } else { $default }
}

$url = Get-Setting 'DB_URL' 'jdbc:postgresql://localhost:5432/emedical'
if ($url -notmatch '^jdbc:postgresql://([^:/]+)(?::(\d+))?/([^?]+)') { throw "Cannot understand DB_URL: $url" }
$server = $Matches[1]
$port = if ($Matches[2]) { $Matches[2] } else { '5432' }
$database = $Matches[3]

# pg_dump comes with PostgreSQL. Use the one on the PATH, or else the newest installed one.
$pgDump = (Get-Command pg_dump -ErrorAction SilentlyContinue).Source
if (-not $pgDump) {
    $pgDump = Get-ChildItem "$env:ProgramFiles\PostgreSQL\*\bin\pg_dump.exe" -ErrorAction SilentlyContinue |
        Sort-Object { [int]($_.Directory.Parent.Name -replace '\D') } -Descending |
        Select-Object -First 1 -ExpandProperty FullName
}
if (-not $pgDump) { throw 'pg_dump was not found. Install PostgreSQL or add its bin folder to the PATH.' }

New-Item -ItemType Directory -Force $BackupDir | Out-Null
$stamp = Get-Date -Format 'yyyy-MM-dd_HHmmss'
$dump = Join-Path $BackupDir "medora-$stamp.dump"
$zip = Join-Path $BackupDir "medora-$stamp-uploads.zip"

# The database goes first, so every report it lists is already on the disk when the files are copied.
# It is called .partial until it is complete, so half a backup is never mistaken for a good one.
$oldPassword = $env:PGPASSWORD
$env:PGPASSWORD = Get-Setting 'DB_PASSWORD' 'emedical_dev'
try {
    & $pgDump --no-password -h $server -p $port -U (Get-Setting 'DB_USERNAME' 'emedical') -F c -f "$dump.partial" $database
    if ($LASTEXITCODE -ne 0) { throw "pg_dump failed with code $LASTEXITCODE. No backup was made." }
} catch {
    Remove-Item "$dump.partial" -ErrorAction SilentlyContinue
    throw
} finally {
    $env:PGPASSWORD = $oldPassword
}
Move-Item "$dump.partial" $dump
Write-Output "Saved $dump"

$uploads = Get-Setting 'UPLOAD_DIR' 'uploads'
if (-not [IO.Path]::IsPathRooted($uploads)) { $uploads = Join-Path $project $uploads }
if ((Test-Path $uploads) -and (Get-ChildItem $uploads -File -Recurse | Select-Object -First 1)) {
    Compress-Archive -Path (Join-Path $uploads '*') -DestinationPath $zip
    Write-Output "Saved $zip"
} else {
    Write-Output "No uploaded files in $uploads"
}

# Only reached when the new backup is complete
Get-ChildItem $BackupDir -File |
    Where-Object { $_.Name -match '^medora-\d{4}-\d\d-\d\d_\d{6}(\.dump|-uploads\.zip)$' -and $_.LastWriteTime -lt (Get-Date).AddDays(-$KeepDays) } |
    Remove-Item

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$artifactDirectory = Join-Path $projectRoot 'artifacts'
New-Item -ItemType Directory -Path $artifactDirectory -Force | Out-Null
$apk = Join-Path $projectRoot 'app/build/outputs/apk/debug/app-debug.apk'
if (-not (Test-Path -LiteralPath $apk)) { throw 'Run gradlew :app:assembleDebug first.' }
$destination = Join-Path $artifactDirectory 'CrystalQuarry-0.2.0-debug.apk'
Copy-Item -LiteralPath $apk -Destination $destination -Force
$hash = Get-FileHash -LiteralPath $destination -Algorithm SHA256
Set-Content -LiteralPath (Join-Path $artifactDirectory 'SHA256SUMS.txt') -Value ($hash.Hash.ToLowerInvariant() + '  ' + [IO.Path]::GetFileName($destination)) -Encoding ascii
$included = @('app/src', 'app/build.gradle.kts', 'art', 'docs', 'gradle',
    'gradlew', 'gradlew.bat', 'settings.gradle.kts', 'build.gradle.kts',
    'gradle.properties', 'README.md', 'THIRD_PARTY_NOTICES.md', '.gitignore', '.gitattributes',
    'tools/package.ps1', 'tools/reference/package.json', 'tools/reference/package-lock.json', 'tools/reference/generate.mjs',
    'tools/reference/check-device.mjs', 'tools/device_probe.py', 'tools/device_actions.py', 'tools/device_scenarios.py', 'tools/device_restore.py', 'tools/campaign_device_checks.py')
Push-Location $projectRoot
try {
    & tar.exe -a -cf (Join-Path $artifactDirectory 'CrystalQuarry-0.2.0-source.zip') @included
    if ($LASTEXITCODE -ne 0) { throw 'Source archive failed.' }
} finally { Pop-Location }
$sourceArchive = Join-Path $artifactDirectory 'CrystalQuarry-0.2.0-source.zip'
$sourceHash = Get-FileHash -LiteralPath $sourceArchive -Algorithm SHA256
Add-Content -LiteralPath (Join-Path $artifactDirectory 'SHA256SUMS.txt') -Value ($sourceHash.Hash.ToLowerInvariant() + '  ' + [IO.Path]::GetFileName($sourceArchive)) -Encoding ascii
Write-Output "Packaged APK and editable source in $artifactDirectory"

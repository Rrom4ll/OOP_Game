param([Parameter(Mandatory=$true)][string]$Destination)
$ErrorActionPreference = 'Stop'
$projectRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$packetPath = [IO.Path]::GetFullPath($Destination)
if (Test-Path -LiteralPath $packetPath) { throw "Preserve existing packets: destination already exists ($packetPath)." }
$commit = (& git -C $projectRoot rev-parse HEAD | Out-String).Trim()
if ($LASTEXITCODE -ne 0) { throw 'Export requires a committed checkout.' }
$dirty = & git -C $projectRoot status --porcelain
if ($dirty) { throw 'Commit source/docs before exporting a versioned playtest packet.' }
$releasePath = Join-Path $projectRoot 'release'
$recordPath = Join-Path $projectRoot 'build/verification.json'
if (-not(Test-Path -LiteralPath $recordPath)) { throw 'Run Build.ps1 -VerifyAll first.' }
$record = Get-Content -LiteralPath $recordPath -Raw | ConvertFrom-Json
$jarPath = Join-Path $releasePath 'game.jar'
$hash = (Get-FileHash -LiteralPath $jarPath -Algorithm SHA256).Hash
if (-not $record.VerifiedAll -or $record.SourceCommit -ne $commit -or $record.JarSha256 -ne $hash -or $record.Suites.Count -lt 21) {
    throw 'The successful verification record must match this commit and JAR. Rebuild with -VerifyAll.'
}
foreach ($file in @('runtime/bin/java.exe','runtime/bin/javaw.exe','Play.vbs','Play.cmd','ReviewScenarios.vbs','ReviewScenarios.cmd','Launch.ps1','README.txt','OFL.txt')) {
    if (-not(Test-Path -LiteralPath (Join-Path $releasePath $file))) { throw "Incomplete release: $file" }
}
New-Item -ItemType Directory -Path $packetPath | Out-Null
Get-ChildItem -LiteralPath $releasePath | Copy-Item -Destination $packetPath -Recurse
if (Test-Path -LiteralPath (Join-Path $projectRoot 'build/endless-previews')) {
    Copy-Item -LiteralPath (Join-Path $projectRoot 'build/endless-previews') -Destination (Join-Path $packetPath 'Previews') -Recurse
}
if (Test-Path -LiteralPath (Join-Path $projectRoot 'build/item-art-previews')) {
    $previewRoot = Join-Path $packetPath 'Previews'
    New-Item -ItemType Directory -Path $previewRoot -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $projectRoot 'build/item-art-previews') -Destination (Join-Path $previewRoot 'Items') -Recurse
}
if (Test-Path -LiteralPath (Join-Path $projectRoot 'build/audio-integration-previews')) {
    New-Item -ItemType Directory -Path (Join-Path $packetPath 'Previews') -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $projectRoot 'build/audio-integration-previews') -Destination (Join-Path $packetPath 'Previews/Audio') -Recurse
}
if (Test-Path -LiteralPath (Join-Path $projectRoot 'build/skill-inventory-previews')) {
    $previewRoot = Join-Path $packetPath 'Previews'
    New-Item -ItemType Directory -Path $previewRoot -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $projectRoot 'build/skill-inventory-previews') -Destination (Join-Path $previewRoot 'SkillInventory') -Recurse
}
if (Test-Path -LiteralPath (Join-Path $projectRoot 'build/warden-previews')) {
    $previewRoot = Join-Path $packetPath 'Previews'
    New-Item -ItemType Directory -Path $previewRoot -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $projectRoot 'build/warden-previews') -Destination (Join-Path $previewRoot 'Warden') -Recurse
}
if (Test-Path -LiteralPath (Join-Path $projectRoot 'build/merchant-previews')) {
    $previewRoot = Join-Path $packetPath 'Previews'
    New-Item -ItemType Directory -Path $previewRoot -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $projectRoot 'build/merchant-previews') -Destination (Join-Path $previewRoot 'Merchant') -Recurse
}
if (Test-Path -LiteralPath (Join-Path $projectRoot 'build/fusion-previews')) {
    $previewRoot = Join-Path $packetPath 'Previews'
    New-Item -ItemType Directory -Path $previewRoot -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $projectRoot 'build/fusion-previews') -Destination (Join-Path $previewRoot 'Fusion') -Recurse
}
if (Test-Path -LiteralPath (Join-Path $projectRoot 'build/boss-intro-previews')) {
    $previewRoot = Join-Path $packetPath 'Previews'
    New-Item -ItemType Directory -Path $previewRoot -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $projectRoot 'build/boss-intro-previews') -Destination (Join-Path $previewRoot 'BossIntro') -Recurse
}
Copy-Item -LiteralPath (Join-Path $projectRoot 'docs/PLAYTEST_GUIDE.md') -Destination (Join-Path $packetPath 'TEST-THIS.txt')
[IO.File]::WriteAllText((Join-Path $packetPath 'RESULT.txt'), @'
สถานะ: ยังไม่ได้ทดสอบโดยผู้ใช้
รุ่น/BUILD-INFO:
หน้าจอ/Windows scaling:
Seed / ชั้น / เลเวล:
สิ่งที่ลอง:
ผลที่คาด:
ผลที่พบ:
วิธีทำซ้ำ:
ความเห็นเรื่องความยาก / ฟอนต์ / ภาพ / เสียง:
'@)
$branch = (& git -C $projectRoot branch --show-current | Out-String).Trim()
$deviceSmoke = 'NOT_PERFORMED_FOR_THIS_JAR'
$smokePath = Join-Path $projectRoot 'build/audio-playback-smoke.json'
if (Test-Path -LiteralPath $smokePath) {
    $smoke = Get-Content -LiteralPath $smokePath -Raw | ConvertFrom-Json
    if ($smoke.Passed -and $smoke.SourceCommit -eq $commit -and $smoke.JarSha256 -eq $hash) {
        $deviceSmoke = 'PASSED: default device, playback requests, mute/volume, restart, shutdown'
        Copy-Item -LiteralPath $smokePath -Destination (Join-Path $packetPath 'AUDIO-SMOKE.json')
    }
}
$info = [ordered]@{SourceCommit=$commit; Branch=$branch; JarSha256=$hash; VerifiedAll=$record.VerifiedAll;
    Suites=$record.Suites; BuiltAtUtc=$record.BuiltAtUtc; ManualUserTest='NOT_PERFORMED';
    AudioIntegration='Merged from main'; AudioSourceCommit='4eab0cf6506042f448451f48479e0b4e046f1215'; AudioDeviceSmoke=$deviceSmoke}
$info | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $packetPath 'BUILD-INFO.json') -Encoding UTF8
Write-Host "Playtest packet: $packetPath"
Write-Host "SHA-256: $hash"

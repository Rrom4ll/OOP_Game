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
if (-not $record.VerifiedAll -or $record.SourceCommit -ne $commit -or $record.JarSha256 -ne $hash -or $record.Suites.Count -lt 13) {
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
$info = [ordered]@{SourceCommit=$commit; Branch=$branch; JarSha256=$hash; VerifiedAll=$record.VerifiedAll;
    Suites=$record.Suites; BuiltAtUtc=$record.BuiltAtUtc; ManualUserTest='NOT_PERFORMED'; AudioBranch='Separate; not merged'}
$info | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $packetPath 'BUILD-INFO.json') -Encoding UTF8
Write-Host "Playtest packet: $packetPath"
Write-Host "SHA-256: $hash"

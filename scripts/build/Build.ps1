param(
    [string]$JdkHome = '',
    [switch]$RebuildRuntime,
    [switch]$SkipTests,
    [switch]$VerifyAll
)

$ErrorActionPreference = 'Stop'

if ($VerifyAll -and $SkipTests) {
    throw "Cannot combine -VerifyAll and -SkipTests."
}

$rootDir = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..')).TrimEnd('\', '/')

function Remove-SafeBuildDirectory {
    param(
        [Parameter(Mandatory = $true)][string]$TargetPath,
        [Parameter(Mandatory = $true)][string]$WorkspaceRoot
    )

    if ([string]::IsNullOrWhiteSpace($TargetPath) -or [string]::IsNullOrWhiteSpace($WorkspaceRoot)) {
        throw "Refusing deletion: empty path."
    }

    $resolvedRoot = [System.IO.Path]::GetFullPath($WorkspaceRoot).TrimEnd('\', '/')
    $resolvedTarget = [System.IO.Path]::GetFullPath($TargetPath).TrimEnd('\', '/')

    $targetVolumeRoot = [System.IO.Path]::GetPathRoot($resolvedTarget).TrimEnd('\', '/')
    if ([string]::Equals($resolvedTarget, $targetVolumeRoot, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "Refusing deletion: volume root cannot be deleted ($resolvedTarget)."
    }

    if ([string]::Equals($resolvedTarget, $resolvedRoot, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "Refusing deletion: workspace root itself cannot be deleted ($resolvedTarget)."
    }

    $rootPrefix = $resolvedRoot + '\'
    if (-not $resolvedTarget.StartsWith($rootPrefix, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "Refusing deletion: target is outside workspace ($resolvedTarget)."
    }

    $allowedTargets = @(
        [System.IO.Path]::GetFullPath((Join-Path $resolvedRoot 'build\classes')).TrimEnd('\', '/'),
        [System.IO.Path]::GetFullPath((Join-Path $resolvedRoot 'build\test-classes')).TrimEnd('\', '/'),
        [System.IO.Path]::GetFullPath((Join-Path $resolvedRoot 'release\runtime')).TrimEnd('\', '/')
    )

    $isAllowed = $false
    foreach ($allowed in $allowedTargets) {
        if ([string]::Equals($resolvedTarget, $allowed, [System.StringComparison]::OrdinalIgnoreCase)) {
            $isAllowed = $true
            break
        }
    }
    if (-not $isAllowed) {
        throw "Refusing deletion: '$resolvedTarget' is not an allowed build directory."
    }

    # Check workspace root and every path segment inside the workspace down to target for reparse points.
    $relativePart = $resolvedTarget.Substring($rootPrefix.Length)
    $segments = $relativePart.Split('\', [System.StringSplitOptions]::RemoveEmptyEntries)
    $checkPath = $resolvedRoot

    if (Test-Path -LiteralPath $checkPath) {
        $attrs = [System.IO.File]::GetAttributes($checkPath)
        if (($attrs -band [System.IO.FileAttributes]::ReparsePoint) -ne 0) {
            throw "Refusing deletion: reparse point detected at workspace root '$checkPath'."
        }
    }

    foreach ($seg in $segments) {
        $checkPath = Join-Path $checkPath $seg
        if (Test-Path -LiteralPath $checkPath) {
            $attrs = [System.IO.File]::GetAttributes($checkPath)
            if (($attrs -band [System.IO.FileAttributes]::ReparsePoint) -ne 0) {
                throw "Refusing deletion: reparse point detected at '$checkPath'."
            }
        }
    }

    if (Test-Path -LiteralPath $resolvedTarget) {
        Remove-Item -LiteralPath $resolvedTarget -Recurse -Force
    }
}

function Test-RuntimeComplete {
    param([Parameter(Mandatory = $true)][string]$RuntimePath)

    $javaPath = Join-Path $RuntimePath 'bin\java.exe'
    $javawPath = Join-Path $RuntimePath 'bin\javaw.exe'
    $releaseFile = Join-Path $RuntimePath 'release'
    $legalBase = Join-Path $RuntimePath 'legal\java.base'
    $legalDesktop = Join-Path $RuntimePath 'legal\java.desktop'

    if (-not (Test-Path -LiteralPath $javaPath)) { return $false }
    if (-not (Test-Path -LiteralPath $javawPath)) { return $false }
    if (-not (Test-Path -LiteralPath $releaseFile)) { return $false }
    if (-not (Test-Path -LiteralPath $legalBase)) { return $false }
    if (-not (Test-Path -LiteralPath $legalDesktop)) { return $false }

    $releaseContent = Get-Content -LiteralPath $releaseFile -Raw
    if ($releaseContent -notmatch 'java\.desktop') { return $false }

    return $true
}

if ([string]::IsNullOrWhiteSpace($JdkHome)) {
    $jdkCandidates = @()
    if ($env:JAVA_HOME) { $jdkCandidates += $env:JAVA_HOME }
    $javacCommand = Get-Command javac.exe -ErrorAction SilentlyContinue
    if ($javacCommand) { $jdkCandidates += Split-Path (Split-Path $javacCommand.Source -Parent) -Parent }
    foreach ($jdkParent in @((Join-Path $env:ProgramFiles 'Java'), (Join-Path $env:ProgramFiles 'Eclipse Adoptium'))) {
        if (Test-Path -LiteralPath $jdkParent) {
            $jdkCandidates += @(Get-ChildItem -LiteralPath $jdkParent -Directory -Filter 'jdk*' | Sort-Object Name -Descending | ForEach-Object { $_.FullName })
        }
    }
    foreach ($candidate in $jdkCandidates) {
        if ((Test-Path -LiteralPath (Join-Path $candidate 'bin\javac.exe')) -and
            (Test-Path -LiteralPath (Join-Path $candidate 'bin\jar.exe')) -and
            (Test-Path -LiteralPath (Join-Path $candidate 'bin\jlink.exe'))) {
            $JdkHome = $candidate
            break
        }
    }
}
if ([string]::IsNullOrWhiteSpace($JdkHome)) { throw 'A full JDK 21+ is required. Set JAVA_HOME or pass -JdkHome <path>.' }
foreach ($jdkTool in @('javac.exe', 'jar.exe', 'jlink.exe')) {
    if (-not (Test-Path -LiteralPath (Join-Path $JdkHome ('bin\' + $jdkTool)))) { throw "Missing JDK tool: $jdkTool in $JdkHome" }
}

$javacExe = Join-Path $JdkHome 'bin\javac.exe'
$jarExe   = Join-Path $JdkHome 'bin\jar.exe'
$jlinkExe = Join-Path $JdkHome 'bin\jlink.exe'
$compilerVersion = (& $javacExe --version | Out-String).Trim()
if ($LASTEXITCODE -ne 0 -or $compilerVersion -notmatch '^javac\s+(\d+)') { throw 'Cannot determine the JDK compiler version.' }
$jdkMajor = [int]$Matches[1]
if ($jdkMajor -lt 21) { throw "JDK 21+ required; found $compilerVersion." }
$runtimeCompression = if ($jdkMajor -ge 25) { 'zip-6' } else { '2' }

$srcDir         = Join-Path $rootDir 'src'
$resourcesDir   = Join-Path $rootDir 'resources'
$testDir        = Join-Path $rootDir 'test'
$launcherDir    = Join-Path $rootDir 'scripts\launch'
$buildDir       = Join-Path $rootDir 'build'
$classesDir     = Join-Path $buildDir 'classes'
$testClassesDir = Join-Path $buildDir 'test-classes'
$releaseDir     = Join-Path $rootDir 'release'
$runtimeDir     = Join-Path $releaseDir 'runtime'
$rootJarPath    = Join-Path $rootDir 'game.jar'
$releaseJarPath = Join-Path $releaseDir 'game.jar'

Write-Host "[1/5] Preparing build directories..."
Remove-SafeBuildDirectory -TargetPath $classesDir -WorkspaceRoot $rootDir
New-Item -ItemType Directory -Path $classesDir -Force | Out-Null
New-Item -ItemType Directory -Path $releaseDir -Force | Out-Null
[IO.File]::WriteAllText((Join-Path $buildDir 'verification.json'), '{"VerifiedAll":false}')

Write-Host "[2/5] Compiling Java sources (--release 21)..."
$javaFiles = @(Get-ChildItem -LiteralPath $srcDir -Filter '*.java' -Recurse | ForEach-Object { $_.FullName })
if ($javaFiles.Count -eq 0) {
    Write-Error "No Java source files found in $srcDir"
    exit 1
}
& $javacExe --release 21 -encoding UTF-8 -d $classesDir @javaFiles
if ($LASTEXITCODE -ne 0) {
    Write-Error "Compilation failed with exit code $LASTEXITCODE"
    exit $LASTEXITCODE
}

$swingMainClass = Join-Path $classesDir 'dungeon\swing\SwingMain.class'
if (-not (Test-Path -LiteralPath $swingMainClass)) {
    Write-Error "Required main class dungeon.swing.SwingMain was not produced (expected $swingMainClass)."
    exit 1
}
$scenarioLauncherClass = Join-Path $classesDir 'dungeon\swing\ReviewScenarioLauncherMain.class'
if (-not (Test-Path -LiteralPath $scenarioLauncherClass)) {
    Write-Error "Required scenario launcher class dungeon.swing.ReviewScenarioLauncherMain was not produced (expected $scenarioLauncherClass)."
    exit 1
}

if (Test-Path -LiteralPath $resourcesDir) {
    Copy-Item -Path (Join-Path $resourcesDir '*') -Destination $classesDir -Recurse -Force
}
$requiredResources = @(
    'fonts\PixelifySans.ttf',
    'fonts\OFL-PixelifySans.txt'
)
foreach ($resRel in $requiredResources) {
    $resOut = Join-Path $classesDir $resRel
    if (-not (Test-Path -LiteralPath $resOut)) {
        Write-Error "Missing required bundled resource in build classes: $resOut"
        exit 1
    }
}

Write-Host "[3/5] Building executable JAR (Main-Class: dungeon.swing.SwingMain)..."
& $jarExe --create --date=2026-01-01T00:00:00Z --file $rootJarPath --main-class dungeon.swing.SwingMain -C $classesDir .
if ($LASTEXITCODE -ne 0) {
    Write-Error "JAR creation failed with exit code $LASTEXITCODE"
    exit $LASTEXITCODE
}
Copy-Item -LiteralPath $rootJarPath -Destination $releaseJarPath -Force

function Get-Sha256Hex {
    param([Parameter(Mandatory = $true)][string]$FilePath)
    $sha = [System.Security.Cryptography.SHA256]::Create()
    $stream = [System.IO.File]::OpenRead($FilePath)
    try {
        $hashBytes = $sha.ComputeHash($stream)
        return ([System.BitConverter]::ToString($hashBytes)).Replace('-', '')
    } finally {
        $stream.Dispose()
        $sha.Dispose()
    }
}

$rootHash = Get-Sha256Hex -FilePath $rootJarPath
$releaseHash = Get-Sha256Hex -FilePath $releaseJarPath
if ($rootHash -ne $releaseHash) {
    Write-Error "JAR hash mismatch between root ($rootHash) and release ($releaseHash)."
    exit 1
}

Write-Host "[4/5] Preparing minimal jlink runtime (java.desktop + dependencies)..."
$runtimeComplete = Test-RuntimeComplete -RuntimePath $runtimeDir

if ($RebuildRuntime -or -not $runtimeComplete) {
    Remove-SafeBuildDirectory -TargetPath $runtimeDir -WorkspaceRoot $rootDir
    & $jlinkExe `
        --add-modules java.desktop `
        --strip-debug `
        --no-man-pages `
        --no-header-files `
        --compress=$runtimeCompression `
        --output $runtimeDir
    if ($LASTEXITCODE -ne 0) {
        Write-Error "jlink failed with exit code $LASTEXITCODE"
        exit $LASTEXITCODE
    }
    if (-not (Test-RuntimeComplete -RuntimePath $runtimeDir)) {
        Write-Error "Generated runtime failed completeness check (javaw.exe, java.desktop, or legal notices missing)."
        exit 1
    }
} else {
    Write-Host "      Reusing existing complete runtime at $runtimeDir"
}

Write-Host "[5/5] Copying launchers, README, and font license to release..."
$releaseFiles = @('Play.cmd', 'Play.vbs', 'ReviewScenarios.cmd', 'ReviewScenarios.vbs', 'Launch.ps1', 'README.txt')
foreach ($fileName in $releaseFiles) {
    $srcFile = if ($fileName -eq 'ReviewScenarios.vbs') {
        Join-Path $rootDir $fileName
    } else {
        Join-Path $launcherDir $fileName
    }
    if (-not (Test-Path -LiteralPath $srcFile)) {
        Write-Error "Missing launcher asset: $srcFile"
        exit 1
    }
    Copy-Item -LiteralPath $srcFile -Destination (Join-Path $releaseDir $fileName) -Force
}
$oflSource = Join-Path $resourcesDir 'fonts\OFL-PixelifySans.txt'
if (-not (Test-Path -LiteralPath $oflSource)) {
    Write-Error "Missing font license file: $oflSource"
    exit 1
}
Copy-Item -LiteralPath $oflSource -Destination (Join-Path $releaseDir 'OFL.txt') -Force

if (-not $SkipTests) {
    if (-not (Test-Path -LiteralPath $testDir)) {
        Write-Error "Required test directory not found: $testDir"
        exit 1
    }
    $winRouteFixture = Join-Path $testDir 'data\win-route.txt'
    if (-not (Test-Path -LiteralPath $winRouteFixture)) {
        Write-Error "Required regression fixture missing: $winRouteFixture"
        exit 1
    }
    $testFiles = @(Get-ChildItem -LiteralPath $testDir -Filter '*.java' -Recurse | ForEach-Object { $_.FullName })
    if ($testFiles.Count -eq 0) {
        Write-Error "No verification test source files found in $testDir"
        exit 1
    }

    Write-Host "[TEST] Compiling verification tests (--release 21)..."
    Remove-SafeBuildDirectory -TargetPath $testClassesDir -WorkspaceRoot $rootDir
    New-Item -ItemType Directory -Path $testClassesDir -Force | Out-Null
    # Compile together to avoid javac ZIP filesystem failures on Windows.
    # Test execution below still loads the packaged game.jar first.
    & $javacExe --release 21 -encoding UTF-8 -d $testClassesDir @javaFiles @testFiles
    if ($LASTEXITCODE -ne 0) {
        Write-Error "Test compilation failed with exit code $LASTEXITCODE"
        exit $LASTEXITCODE
    }

    $bundledJava = Join-Path $runtimeDir 'bin\java.exe'
    $testClasspath = "$releaseJarPath;$testClassesDir"
    $testJavaArgs = @('-Djava.awt.headless=true', ('-Doop.projectRoot=' + $rootDir), '-cp', $testClasspath)

    $requiredSuites = @(
        @{ Name = 'RuleVerifier'; Label = 'RuleVerifier'; OutDir = $null },
        @{ Name = 'SwingVerification'; Label = 'SwingVerification (headless)'; OutDir = $null },
        @{ Name = 'MonsterVisualVerifier'; Label = 'MonsterVisualVerifier (continuous approach)'; OutDir = (Join-Path $rootDir 'build\monster-visual-previews') },
        @{ Name = 'ManaSkillVerification'; Label = 'ManaSkillVerification (headless)'; OutDir = $null },
        @{ Name = 'RewardVerification'; Label = 'RewardVerification (headless)'; OutDir = (Join-Path $rootDir 'build\reward-previews') },
        @{ Name = 'ChestVerification'; Label = 'ChestVerification (headless)'; OutDir = (Join-Path $rootDir 'build\chest-previews') },
        @{ Name = 'SkillPoolVerification'; Label = 'SkillPoolVerification (headless)'; OutDir = (Join-Path $rootDir 'build\skill-previews') },
        @{ Name = 'EnemyTurnVerification'; Label = 'EnemyTurnVerification (headless)'; OutDir = (Join-Path $rootDir 'build\enemy-turn-previews') },
        @{ Name = 'DungeonGenerationVerification'; Label = 'DungeonGenerationVerification (headless)'; OutDir = (Join-Path $rootDir 'build\dungeon-gen-previews') },
        @{ Name = 'RiskRewardVerification'; Label = 'RiskRewardVerification (headless)'; OutDir = (Join-Path $rootDir 'build\risk-reward-previews') },
        @{ Name = 'FinalIntegrationVerification'; Label = 'FinalIntegrationVerification (headless)'; OutDir = (Join-Path $rootDir 'build\final-release-previews') },
        @{ Name = 'dungeon.RarityCurveVerification'; Label = 'Current-level rarity / singleton-pool statistical regression'; OutDir = $null },
        @{ Name = 'dungeon.EndlessProgressionVerification'; Label = 'Endless floors / ten-floor bots / skills / roles'; OutDir = $null },
        @{ Name = 'dungeon.AudioIntegrationVerification'; Label = 'Merged audio / skill hotkeys 1-4 / typed cues and animation beats'; OutDir = $null },
        @{ Name = 'dungeon.swing.render.ItemArtSeedSizeVerification'; Label = 'Unique item art / progressive sizes / replay codes'; OutDir = $null },
        @{ Name = 'dungeon.InventoryCapacityVerification'; Label = 'Per-item capacity / atomic replace / skill status / dismissible chests'; OutDir = $null },
        @{ Name = 'dungeon.WardenVerification'; Label = 'Warden arena / charge warning / pillar cover / enrage / Swing'; OutDir = (Join-Path $rootDir 'build/warden-previews') },
        @{ Name = 'dungeon.DragonVerification'; Label = 'Boss rotation / Dragon breath / Burn / lava'; OutDir = $null },
        @{ Name = 'dungeon.BossIntroVerification'; Label = 'Boss introductions / modal input / room music'; OutDir = (Join-Path $rootDir 'build/boss-intro-previews') },
        @{ Name = 'dungeon.MerchantVerification'; Label = 'Wandering merchant / fixed stock / atomic trade / Swing'; OutDir = (Join-Path $rootDir 'build/merchant-previews') },
        @{ Name = 'dungeon.game.AccessoryVerification'; Label = 'Accessory effects, chest odds, character controls and workshops'; OutDir = $null }
        @{ Name = 'dungeon.FusionVerification'; Label = 'Fusion placement / exact matches / rarity / Swing'; OutDir = (Join-Path $rootDir 'build/fusion-previews') }
    )

    foreach ($suite in $requiredSuites) {
        $suiteClass = Join-Path $testClassesDir ($suite.Name.Replace('.', [IO.Path]::DirectorySeparatorChar) + '.class')
        if (-not (Test-Path -LiteralPath $suiteClass)) {
            Write-Error "Required verification suite missing: $($suite.Name) (expected $suiteClass)"
            exit 1
        }
    }

    foreach ($suite in $requiredSuites) {
        Write-Host "[TEST] Running $($suite.Label)..."
        if ($null -ne $suite.OutDir) {
            & $bundledJava @testJavaArgs $suite.Name $suite.OutDir
        } else {
            & $bundledJava @testJavaArgs $suite.Name
        }
        if ($LASTEXITCODE -ne 0) {
            Write-Error "$($suite.Name) failed with exit code $LASTEXITCODE"
            exit $LASTEXITCODE
        }
    }
}

Write-Host ""
$sourceCommit = ''
if (Get-Command git -ErrorAction SilentlyContinue) {
    try {
        $commitProbe = (& git -C $rootDir rev-parse HEAD 2>$null | Out-String).Trim()
        if ($LASTEXITCODE -eq 0) { $sourceCommit = $commitProbe }
    } catch { $sourceCommit = '' }
}
$verification = [ordered]@{
    VerifiedAll = (-not $SkipTests.IsPresent)
    SourceCommit = $sourceCommit
    JarSha256 = $rootHash
    Suites = @(if (-not $SkipTests) { $requiredSuites | ForEach-Object { $_.Name } })
    BuiltAtUtc = [DateTime]::UtcNow.ToString('o')
}
$verification | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $buildDir 'verification.json') -Encoding UTF8
Write-Host "Build succeeded!"
Write-Host "  JAR     : $rootJarPath"
Write-Host "  SHA-256 : $rootHash"
Write-Host "  Release : $releaseDir"

$ErrorActionPreference = 'Stop'

$baseDir = [System.IO.Path]::GetFullPath($PSScriptRoot).TrimEnd('\', '/')
$useRepoRoot = $args -contains '--repo-root'
if ($useRepoRoot) {
    $baseDir = [System.IO.Path]::GetFullPath((Join-Path $baseDir '../..'))
    $runtimeDir = Join-Path $baseDir 'release\runtime\bin'
} else {
    $runtimeDir = Join-Path $baseDir 'runtime\bin'
}
$javaExe = Join-Path $runtimeDir 'java.exe'
$javawExe = Join-Path $runtimeDir 'javaw.exe'
if ($useRepoRoot -and -not (Test-Path -LiteralPath $javaExe)) {
    $systemJava = Get-Command java.exe -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($systemJava) { $javaExe = $systemJava.Source }
}
if ($useRepoRoot -and -not (Test-Path -LiteralPath $javawExe)) {
    $systemJavaw = Get-Command javaw.exe -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($systemJavaw) { $javawExe = $systemJavaw.Source }
}
$jarPath = Join-Path $baseDir 'game.jar'
$logFile = Join-Path $baseDir 'launch-error.log'

function Format-Win32Arg {
    param([string]$Value)
    if ($null -eq $Value -or $Value.Length -eq 0) {
        return '""'
    }
    if ($Value -notmatch '[\s"]') {
        return $Value
    }
    $escaped = [System.Text.RegularExpressions.Regex]::Replace($Value, '(\\*)"', '$1$1\"')
    $escaped = [System.Text.RegularExpressions.Regex]::Replace($escaped, '(\\+)$', '$1$1')
    return '"' + $escaped + '"'
}

function Write-LaunchErrorLog {
    param([string]$Message)
    $timestamp = (Get-Date).ToString('yyyy-MM-dd HH:mm:ss')
    $entry = "[$timestamp] $Message"
    try {
        Add-Content -LiteralPath $logFile -Value $entry -Encoding UTF8
        return $logFile
    } catch {
        $fallback = Join-Path ([System.IO.Path]::GetTempPath()) 'sunken-ward-launch-error.log'
        try {
            Add-Content -LiteralPath $fallback -Value $entry -Encoding UTF8
            return $fallback
        } catch {
            return $null
        }
    }
}

function Show-LaunchError {
    param(
        [string]$Message,
        [switch]$AllowDialog
    )
    $writtenLog = Write-LaunchErrorLog -Message $Message
    $displayMsg = $Message
    if ($writtenLog) {
        $displayMsg = "$Message`r`n`r`nDetails logged to:`r`n$writtenLog"
    }

    if ($AllowDialog -and [Environment]::UserInteractive) {
        try {
            $wshell = New-Object -ComObject WScript.Shell
            [void]$wshell.Popup($displayMsg, 0, 'Floor 1: The Sunken Ward - Launch Error', 16)
            return
        } catch {
            # Fall back to console error output below.
        }
    }
    [Console]::Error.WriteLine($displayMsg)
}

$rawArgs = @($args)
$useCliMode = $false
$useReviewLauncher = $false
$useConsoleOutput = $false
$cliArgs = New-Object System.Collections.ArrayList

foreach ($a in $rawArgs) {
    $argStr = [string]$a
    if ($argStr -eq '--repo-root') { continue }
    if ($argStr -eq '--cli') {
        $useCliMode = $true
        continue
    }
    if ($argStr -eq '--review-launcher') {
        $useReviewLauncher = $true
        continue
    }
    if ($argStr -eq '--plain' -or $argStr -eq '--script' -or $argStr -eq '--state' -or $argStr -eq '--dump-frame' -or $argStr -eq '--size' -or $argStr -like '--size=*') {
        $useCliMode = $true
    }
    if ($argStr -eq '--list-scenarios' -or $argStr -eq '--help' -or $argStr -eq '-h') {
        $useConsoleOutput = $true
    }
    [void]$cliArgs.Add($argStr)
}

if (-not (Test-Path -LiteralPath $jarPath)) {
    Show-LaunchError -Message "Game archive not found at: $jarPath" -AllowDialog:(-not $useCliMode -and -not $useConsoleOutput)
    exit 1
}

if ($useCliMode -or $useConsoleOutput) {
    if (-not (Test-Path -LiteralPath $javaExe)) {
        Show-LaunchError -Message "Bundled Java runtime not found at: $javaExe"
        exit 1
    }

    $entryClass = if ($useCliMode) {
        'dungeon.Main'
    } elseif ($useReviewLauncher) {
        'dungeon.swing.ReviewScenarioLauncherMain'
    } else {
        'dungeon.swing.SwingMain'
    }

    $javaCliArgs = New-Object System.Collections.ArrayList
    [void]$javaCliArgs.Add('-Dfile.encoding=UTF-8')
    [void]$javaCliArgs.Add('-Djava.awt.headless=true')
    [void]$javaCliArgs.Add('-cp')
    [void]$javaCliArgs.Add($jarPath)
    [void]$javaCliArgs.Add($entryClass)
    foreach ($item in $cliArgs) {
        [void]$javaCliArgs.Add($item)
    }

    & $javaExe @javaCliArgs
    exit $LASTEXITCODE
}

if (-not (Test-Path -LiteralPath $javawExe)) {
    Show-LaunchError -Message "Java launcher (javaw.exe) not found. Install Java 21 or use the portable build." -AllowDialog
    exit 1
}

$argParts = New-Object System.Collections.ArrayList
[void]$argParts.Add((Format-Win32Arg '-Dfile.encoding=UTF-8'))
if ($useReviewLauncher) {
    [void]$argParts.Add((Format-Win32Arg '-cp'))
    [void]$argParts.Add((Format-Win32Arg $jarPath))
    [void]$argParts.Add((Format-Win32Arg 'dungeon.swing.ReviewScenarioLauncherMain'))
} else {
    [void]$argParts.Add((Format-Win32Arg '-jar'))
    [void]$argParts.Add((Format-Win32Arg $jarPath))
}
foreach ($item in $cliArgs) {
    [void]$argParts.Add((Format-Win32Arg $item))
}
$joinedArgs = ($argParts.ToArray()) -join ' '

$tempErrFile = Join-Path ([System.IO.Path]::GetTempPath()) ("sunken-ward-stderr-" + [System.Guid]::NewGuid().ToString('N') + '.log')

try {
    $proc = Start-Process `
        -FilePath $javawExe `
        -ArgumentList $joinedArgs `
        -WorkingDirectory $baseDir `
        -WindowStyle Hidden `
        -RedirectStandardError $tempErrFile `
        -PassThru
} catch {
    Remove-Item -LiteralPath $tempErrFile -Force -ErrorAction SilentlyContinue
    Show-LaunchError -Message ("Failed to start javaw.exe: " + $_.Exception.Message) -AllowDialog
    exit 1
}

# Wait briefly to catch immediate startup failures without blocking a running GUI session.
$exitedEarly = $false
try {
    $exitedEarly = $proc.WaitForExit(1500)
} catch {
    $exitedEarly = $false
}

if ($exitedEarly) {
    $code = $proc.ExitCode
    $stderrText = ''
    if (Test-Path -LiteralPath $tempErrFile) {
        try {
            $stderrText = (Get-Content -LiteralPath $tempErrFile -Raw -ErrorAction SilentlyContinue)
        } catch {
            $stderrText = ''
        }
        Remove-Item -LiteralPath $tempErrFile -Force -ErrorAction SilentlyContinue
    }

    if ($code -ne 0) {
        $detail = "Game process exited immediately with code $code."
        if (-not [string]::IsNullOrWhiteSpace($stderrText)) {
            $detail = "$detail`r`n`r`n$($stderrText.Trim())"
        }
        Show-LaunchError -Message $detail -AllowDialog
        exit $code
    }
}

exit 0

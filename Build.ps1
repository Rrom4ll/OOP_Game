# Compatibility entry point. Build implementation lives under scripts/build.
param([string]$JdkHome = '', [switch]$RebuildRuntime, [switch]$SkipTests, [switch]$VerifyAll)
& (Join-Path $PSScriptRoot 'scripts/build/Build.ps1') @PSBoundParameters
exit $LASTEXITCODE

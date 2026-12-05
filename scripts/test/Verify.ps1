param([string]$JdkHome = '')
$ErrorActionPreference = 'Stop'
& (Join-Path $PSScriptRoot '../build/Build.ps1') -VerifyAll -JdkHome $JdkHome
exit $LASTEXITCODE

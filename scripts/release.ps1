[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Mod,
    [string]$Version,
    [ValidateSet('1.21.1', '26.1.2', '26.3', '26.4.1')][string]$MinecraftVersion,
    [ValidateSet('neoforge', 'fabric', 'forge')][string]$Loader,
    [string]$Ref,
    [ValidateSet('alpha', 'beta', 'release')][string]$ReleaseType,
    [switch]$DryRun,
    [switch]$BuildOnly,
    [switch]$ChangelogOnly,
    [switch]$Publish,
    [switch]$Finalize,
    [switch]$ManualRelease,
    [switch]$UpdateChangelog,
    [switch]$ConfirmNoUpload,
    [switch]$Offline,
    [string]$ApprovedChangelog,
    [long]$RecoverFileId
)

$ErrorActionPreference = 'Stop'
$python = Get-Command python -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $python) {
    throw 'Install Python 3.9 or later and put python on PATH.'
}
$releaseArgs = @('-B', (Join-Path $PSScriptRoot 'release.py'), '--mod', $Mod)
if ($MinecraftVersion) { $releaseArgs += @('--minecraft-version', $MinecraftVersion) }
if ($Loader) { $releaseArgs += @('--loader', $Loader) }
if ($Ref) { $releaseArgs += @('--ref', $Ref) }
if ($Version) { $releaseArgs += @('--version', $Version) }
if ($ReleaseType) { $releaseArgs += @('--release-type', $ReleaseType) }
if ($ApprovedChangelog) { $releaseArgs += @('--approved-changelog', $ApprovedChangelog) }
if ($PSBoundParameters.ContainsKey('RecoverFileId')) { $releaseArgs += @('--recover-file-id', "$RecoverFileId") }
if ($DryRun) { $releaseArgs += '--dry-run' }
if ($BuildOnly) { $releaseArgs += '--build-only' }
if ($ChangelogOnly) { $releaseArgs += '--changelog-only' }
if ($Publish) { $releaseArgs += '--publish' }
if ($Finalize) { $releaseArgs += '--finalize' }
if ($ManualRelease) { $releaseArgs += '--manual-release' }
if ($UpdateChangelog) { $releaseArgs += '--update-changelog' }
if ($ConfirmNoUpload) { $releaseArgs += '--confirm-no-upload' }
if ($Offline) { $releaseArgs += '--offline' }

& $python.Source @releaseArgs
exit $LASTEXITCODE

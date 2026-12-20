#Requires -Version 5.1
<#
.SYNOPSIS
  Bump WidgetForge version, write CHANGELOG, optionally commit/tag/push for GitHub Release CI.

.DESCRIPTION
  Default bump is patch (1.0.0 -> 1.0.1). versionCode always +1.
  Without -Yes: prints the planned version and changelog section, writes nothing.
  With -Yes: updates files, commits, creates annotated tag vX.Y.Z, pushes branch + tag
  (triggers .github/workflows/release.yml).

  Version source is app/build.gradle.kts (versionCode / versionName).
  Legacy 2-part versionName values (e.g. "1.0") are treated as X.Y.0 for the bump.

.PARAMETER Bump
  patch (default), minor, or major.

.PARAMETER Yes
  Commit, tag, and push. Required to mutate the repo.
#>
[CmdletBinding()]
param(
    [ValidateSet("patch", "minor", "major")]
    [string] $Bump = "patch",
    [switch] $Yes
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

function Get-RepoRoot {
    $here = if ($PSScriptRoot) { $PSScriptRoot } else { Split-Path -Parent $MyInvocation.MyCommand.Path }
    return (Resolve-Path (Join-Path $here "..")).Path
}

function Invoke-Git {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]] $GitArgs)
    & git @GitArgs
    if ($LASTEXITCODE -ne 0) {
        throw "git $($GitArgs -join ' ') failed with exit $LASTEXITCODE"
    }
}

function Read-WidgetForgeVersion {
    param([string] $BuildGradlePath)
    $text = Get-Content -Raw -Path $BuildGradlePath
    if ($text -notmatch 'versionCode\s*=\s*(\d+)') {
        throw "versionCode not found in $BuildGradlePath"
    }
    $code = [int]$Matches[1]
    if ($text -match 'versionName\s*=\s*"(\d+)\.(\d+)\.(\d+)"') {
        return [pscustomobject]@{
            Code     = $code
            Major    = [int]$Matches[1]
            Minor    = [int]$Matches[2]
            Patch    = [int]$Matches[3]
            Name     = "$($Matches[1]).$($Matches[2]).$($Matches[3])"
            RawName  = "$($Matches[1]).$($Matches[2]).$($Matches[3])"
            IsLegacy = $false
        }
    }
    if ($text -match 'versionName\s*=\s*"(\d+)\.(\d+)"') {
        $major = [int]$Matches[1]
        $minor = [int]$Matches[2]
        return [pscustomobject]@{
            Code     = $code
            Major    = $major
            Minor    = $minor
            Patch    = 0
            Name     = "$major.$minor.0"
            RawName  = "$major.$minor"
            IsLegacy = $true
        }
    }
    throw "versionName not found in $BuildGradlePath (expected `"X.Y`" or `"X.Y.Z`")"
}

function Get-BumpedVersion {
    param($Current, [string] $Kind)
    $major = $Current.Major
    $minor = $Current.Minor
    $patch = $Current.Patch
    switch ($Kind) {
        "major" { $major++; $minor = 0; $patch = 0 }
        "minor" { $minor++; $patch = 0 }
        default { $patch++ }
    }
    return [pscustomobject]@{
        Code  = $Current.Code + 1
        Major = $major
        Minor = $minor
        Patch = $patch
        Name  = "$major.$minor.$patch"
    }
}

function Get-UnreleasedBody {
    param([string] $ChangelogPath)
    if (-not (Test-Path -LiteralPath $ChangelogPath)) {
        return @()
    }
    $lines = Get-Content -Path $ChangelogPath
    $body = [System.Collections.Generic.List[string]]::new()
    $inUnreleased = $false
    foreach ($line in $lines) {
        if ($line -match '^## \[Unreleased\]') {
            $inUnreleased = $true
            continue
        }
        if ($inUnreleased -and $line -match '^## \[') {
            break
        }
        if ($inUnreleased) {
            $body.Add($line)
        }
    }
    while ($body.Count -gt 0 -and [string]::IsNullOrWhiteSpace($body[0])) {
        $body.RemoveAt(0)
    }
    while ($body.Count -gt 0 -and [string]::IsNullOrWhiteSpace($body[$body.Count - 1])) {
        $body.RemoveAt($body.Count - 1)
    }
    return $body
}

function Get-CommitSections {
    param([string] $SinceTag)
    $range = if ($SinceTag) { "$SinceTag..HEAD" } else { "HEAD" }
    $raw = & git log $range --pretty=format:"%s" 2>$null
    if (-not $raw) { return @() }
    $added = [System.Collections.Generic.List[string]]::new()
    $fixed = [System.Collections.Generic.List[string]]::new()
    $changed = [System.Collections.Generic.List[string]]::new()
    foreach ($subject in ($raw -split "`n")) {
        $s = $subject.Trim()
        if ([string]::IsNullOrWhiteSpace($s)) { continue }
        if ($s -match '^(docs|test|chore|ci|build|style)(\(.+\))?(!)?:') { continue }
        if ($s -match '^feat(\(.+\))?(!)?:\s*(.+)$') {
            $added.Add("- $($Matches[3].Trim())")
        } elseif ($s -match '^fix(\(.+\))?(!)?:\s*(.+)$') {
            $fixed.Add("- $($Matches[3].Trim())")
        } elseif ($s -match '^(refactor|perf)(\(.+\))?(!)?:\s*(.+)$') {
            $changed.Add("- $($Matches[4].Trim())")
        }
    }
    $out = [System.Collections.Generic.List[string]]::new()
    if ($added.Count -gt 0) {
        $out.Add("### Added"); $out.Add("")
        $added | ForEach-Object { $out.Add($_) }
        $out.Add("")
    }
    if ($fixed.Count -gt 0) {
        $out.Add("### Fixed"); $out.Add("")
        $fixed | ForEach-Object { $out.Add($_) }
        $out.Add("")
    }
    if ($changed.Count -gt 0) {
        $out.Add("### Changed"); $out.Add("")
        $changed | ForEach-Object { $out.Add($_) }
        $out.Add("")
    }
    return $out
}

function Build-ChangelogSection {
    param(
        [string] $NewName,
        [string] $Date,
        [int] $NewCode,
        $UnreleasedBody,
        $CommitSections
    )
    $sb = [System.Text.StringBuilder]::new()
    [void]$sb.AppendLine("## [$NewName] — $Date")
    [void]$sb.AppendLine()
    $hasBody = $false
    foreach ($line in $UnreleasedBody) {
        [void]$sb.AppendLine($line)
        $hasBody = $true
    }
    if ($hasBody) { [void]$sb.AppendLine() }
    foreach ($line in $CommitSections) {
        [void]$sb.AppendLine($line)
        $hasBody = $true
    }
    $text = $sb.ToString()
    if ($text -notmatch '(?m)^### Changed\s*$') {
        [void]$sb.AppendLine("### Changed")
        [void]$sb.AppendLine()
    }
    [void]$sb.AppendLine("- Version **$NewName** (versionCode $NewCode)")
    [void]$sb.AppendLine()
    return $sb.ToString().TrimEnd() + "`n`n"
}

$root = Get-RepoRoot
Set-Location $root

$buildGradlePath = Join-Path $root "app\build.gradle.kts"
$changelogPath = Join-Path $root "CHANGELOG.md"

$status = (& git status --porcelain)
if ($status) {
    throw "Working tree is dirty. Commit or stash before releasing.`n$status"
}

$branch = (& git rev-parse --abbrev-ref HEAD).Trim()
if ($branch -ne "main") {
    throw "Must run on main (current branch: $branch)."
}

$current = Read-WidgetForgeVersion -BuildGradlePath $buildGradlePath
$latestTag = (& git tag -l "v*" --sort=-v:refname | Select-Object -First 1)
if ($latestTag) {
    $latestTag = $latestTag.Trim()
    $tagVersion = $latestTag.TrimStart("v")
    if ($tagVersion -ne $current.Name -and $tagVersion -ne $current.RawName) {
        throw "versionName $($current.RawName) does not match latest tag $latestTag. Align app/build.gradle.kts with the last release first."
    }
} else {
    Write-Warning "No v* tags found; continuing from versionName $($current.RawName)."
}

$next = Get-BumpedVersion -Current $current -Kind $Bump
$date = Get-Date -Format "yyyy-MM-dd"
$newTag = "v$($next.Name)"

$unreleased = Get-UnreleasedBody -ChangelogPath $changelogPath
$commitSections = Get-CommitSections -SinceTag $latestTag
$section = Build-ChangelogSection `
    -NewName $next.Name `
    -Date $date `
    -NewCode $next.Code `
    -UnreleasedBody $unreleased `
    -CommitSections $commitSections

Write-Host "Release plan:"
Write-Host "  bump:        $Bump"
Write-Host "  versionName: $($current.RawName) -> $($next.Name)"
Write-Host "  versionCode: $($current.Code) -> $($next.Code)"
Write-Host "  tag:         $newTag"
Write-Host ""
Write-Host "Draft CHANGELOG section:"
Write-Host $section

if (-not $Yes) {
    Write-Host "Dry run only (no files changed). Re-run with -Yes to commit, tag, and push."
    exit 0
}

$gradleText = Get-Content -Raw -Path $buildGradlePath
$gradleText = $gradleText -replace "versionCode\s*=\s*$($current.Code)", "versionCode = $($next.Code)"
$gradleText = $gradleText -replace "versionName\s*=\s*`"$([regex]::Escape($current.RawName))`"", "versionName = `"$($next.Name)`""
Set-Content -Path $buildGradlePath -Value $gradleText -NoNewline

if (-not (Test-Path -LiteralPath $changelogPath)) {
    $scaffold = "# Changelog`n`n## [Unreleased]`n`n$section"
    Set-Content -Path $changelogPath -Value $scaffold -NoNewline
} else {
    $cl = Get-Content -Raw -Path $changelogPath
    if ($cl -notmatch '(?m)^## \[Unreleased\]\s*\r?\n') {
        throw "CHANGELOG.md missing ## [Unreleased] heading"
    }
    $cl = [regex]::Replace(
        $cl,
        '(?ms)^## \[Unreleased\]\s*\r?\n.*?(?=^## \[)',
        "## [Unreleased]`n`n$section",
        1
    )
    Set-Content -Path $changelogPath -Value $cl -NoNewline
}

Invoke-Git add -- $buildGradlePath $changelogPath
Invoke-Git commit -m "chore: release $($next.Name)"
Invoke-Git tag -a $newTag -m "WidgetForge $($next.Name)"
Invoke-Git push origin main
Invoke-Git push origin $newTag

Write-Host "Released $($next.Name). GitHub Actions Release workflow should build the APK."

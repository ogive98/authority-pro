# H09 machine-B drill runner (owner-gated, interactive).
#
# Runs the machine-B side of docs/15-FOUNDATION-9.5/phase-8/02-H09-MAIN-OFFSITE-RECOVERY-DOSSIER.md:
# clone the repository at the drill commit, install the pinned tooling, prepare the
# isolated Docker environment, verify the manifest signature, restore the archive
# into the disposable drill database and, on copies, run the provenance negatives.
#
# This script never creates, reads, stores or prints a passphrase or private key.
# The archive passphrase is typed by the owner into the masked prompt of
# `npm run backup:verify` (read from the sealed envelope only). The drill private
# key stays on the source host; machine B only uses the public key pinned in the
# checked-out commit.
#
# Usage (from any folder, on the isolated machine B):
#   .\h09-machine-b.ps1 -Archive "D:\AUTHORITY-BACKUPS\h09-2026-12\authority_pro-v1-....dump.apb"
#   .\h09-machine-b.ps1 -Archive "<abs path>" -Commit <full-sha> -WorkDir "C:\Users\me\authority-pro-h09"
#   .\h09-machine-b.cmd            (double-click; asks for the archive path)
#
# Options:
#   -Archive <absolute path>  archive file; its .json manifest and .json.sig
#                             signature must sit beside it (outside the clone)
#   -Commit <sha>             drill commit; default: default-branch HEAD at clone time
#   -WorkDir <absolute dir>   clone folder; default: %USERPROFILE%\authority-pro-h09
#   -SkipNegatives            skip the copy-only provenance refusal cases

param(
  [string]$Archive = '',
  [string]$Commit = '',
  [string]$WorkDir = '',
  [switch]$SkipNegatives
)

$ErrorActionPreference = 'Stop'

function Fail {
  param([string]$Token, [string]$Message)
  Write-Host ('FAIL ' + $Token + ': ' + $Message)
  exit 2
}

function Get-UtcStamp { (Get-Date).ToUniversalTime().ToString('yyyy-MM-ddTHH:mm:ssZ') }

function Get-Captured {
  param([string]$Exe, [string[]]$Arguments)
  $out = & $Exe @Arguments 2>$null
  if ($LASTEXITCODE -ne 0) { return $null }
  if ($null -eq $out) { return '' }
  return (($out | ForEach-Object { [string]$_ }) -join "`n").Trim()
}

$repoUrl = 'https://github.com/ogive98/authority-pro.git'
$mainPattern = '^authority_pro-v1-[0-9]{8}T[0-9]{6}Z-[0-9a-f]{8}\.dump\.apb$'
$startedUtc = Get-UtcStamp

Write-Host 'H09 MACHINE-B DRILL - isolated second machine only'
Write-Host ('Started: ' + $startedUtc + '  Host: ' + $env:COMPUTERNAME)

# ---------- interactive console and parameters ----------
$inputRedirected = $false
try { $inputRedirected = [Console]::IsInputRedirected } catch { $inputRedirected = $false }
if ($inputRedirected) {
  Fail 'INTERACTIVE_CONSOLE_REQUIRED' 'Run in a real PowerShell/cmd console; the hidden passphrase prompt needs a terminal and stdin must not be piped.'
}

if (-not $Archive) {
  Write-Host ''
  Write-Host 'The three files must be together on this machine, outside the repository clone:'
  Write-Host '  <name>.dump.apb  <name>.dump.apb.json  <name>.dump.apb.json.sig'
  $Archive = Read-Host 'Absolute path of the .dump.apb archive'
}
$Archive = ([string]$Archive).Trim().Trim('"')
if (-not $Archive) { Fail 'ARCHIVE_REQUIRED' 'No archive path given.' }

if (-not $WorkDir) { $WorkDir = Join-Path $env:USERPROFILE 'authority-pro-h09' }
if (-not [IO.Path]::IsPathRooted($WorkDir)) { Fail 'WORKDIR_NOT_ABSOLUTE' 'WorkDir must be an absolute path.' }
$WorkDir = [IO.Path]::GetFullPath($WorkDir)
if (-not $Commit) { $CommitLabel = 'default branch HEAD at clone time' } else { $CommitLabel = $Commit }

Write-Host ('Archive   : ' + $Archive)
Write-Host ('WorkDir   : ' + $WorkDir)
Write-Host ('Commit    : ' + $CommitLabel)
Write-Host ''
Write-Host 'This must be the isolated second machine (own Docker daemon, own DPAPI store,'
Write-Host 'never the source host, never a share of the source host Docker or store).'
$confirm = Read-Host 'Type MACHINE-B to continue'
if ($confirm -cne 'MACHINE-B') { Fail 'OWNER_GATE_REFUSED' 'Confirmation MACHINE-B not given; nothing was executed.' }

# ---------- prerequisites ----------
if ($env:OS -ne 'Windows_NT') { Fail 'WINDOWS_REQUIRED' 'environment:prepare uses Windows DPAPI.' }

$node = Get-Command node -ErrorAction SilentlyContinue
if (-not $node) { Fail 'NODE_MISSING' 'Node.js 24 is required (engines: >=24 <25).' }
$nodeVersion = Get-Captured 'node' @('-v')
if (-not $nodeVersion -or $nodeVersion -notmatch '^v24\.') {
  Fail 'NODE_VERSION' ('Found ' + [string]$nodeVersion + '; Node.js 24 is required (>=24 <25).')
}

$npmCommand = Get-Command npm.cmd -ErrorAction SilentlyContinue
if (-not $npmCommand) { $npmCommand = Get-Command npm -ErrorAction SilentlyContinue }
if (-not $npmCommand) { Fail 'NPM_MISSING' 'npm was not found.' }
$npm = $npmCommand.Source
$npmVersion = Get-Captured $npm @('-v')

$git = Get-Command git -ErrorAction SilentlyContinue
if (-not $git) { Fail 'GIT_MISSING' 'Git for Windows is required.' }
$gitVersion = Get-Captured 'git' @('--version')

$docker = Get-Command docker -ErrorAction SilentlyContinue
if (-not $docker) { Fail 'DOCKER_MISSING' 'Docker Desktop with its local daemon is required.' }
if ($env:DOCKER_HOST -and -not $env:DOCKER_HOST.StartsWith('npipe://')) {
  Fail 'REMOTE_DOCKER_FORBIDDEN' 'DOCKER_HOST points at a non-local daemon; machine B must use its own local Docker daemon.'
}
$dockerContext = Get-Captured 'docker' @('context', 'show')
if (-not $dockerContext) { Fail 'DOCKER_CONTEXT_UNAVAILABLE' 'docker context show failed.' }
$dockerEndpoint = Get-Captured 'docker' @('context', 'inspect', '--format', '{{.Endpoints.docker.Host}}', $dockerContext)
if (-not $dockerEndpoint -or -not $dockerEndpoint.StartsWith('npipe://')) {
  Fail 'REMOTE_DOCKER_CONTEXT' 'The active Docker context is not the local Windows daemon (npipe://).'
}
$dockerId = Get-Captured 'docker' @('info', '--format', '{{.ID}}')
if (-not $dockerId) { Fail 'DOCKER_DAEMON_UNAVAILABLE' 'The local Docker daemon is not answering; start Docker Desktop.' }

$freeKb = [int64]0
try {
  $osInfo = Get-CimInstance Win32_OperatingSystem
  $freeKb = [int64]$osInfo.FreePhysicalMemory
} catch {
  $freeKb = 0
}
if ($freeKb -gt 0 -and $freeKb -lt 655360) {
  Fail 'MEMORY_GUARD_REFUSED' ('Free memory ' + [math]::Round($freeKb / 1024) + ' MiB is below the 640 MiB floor; nothing was started.')
}

Write-Host ('Prerequisites ok: node ' + $nodeVersion + ', npm ' + $npmVersion + ', ' + $gitVersion + ', docker local daemon.')

# ---------- archive trio preflight ----------
$ArchiveFull = [IO.Path]::GetFullPath($Archive)
$archiveName = [IO.Path]::GetFileName($ArchiveFull)
$manifestPath = $ArchiveFull + '.json'
$signaturePath = $manifestPath + '.sig'

if (-not [IO.Path]::IsPathRooted($Archive)) { Fail 'ARCHIVE_NOT_ABSOLUTE' 'The archive path must be absolute.' }
if ($archiveName -notmatch $mainPattern) {
  Fail 'ARCHIVE_NAME_INVALID' 'Expected a main archive named authority_pro-v1-<stamp>-<hash>.dump.apb.'
}
if (-not (Test-Path -LiteralPath $ArchiveFull -PathType Leaf)) { Fail 'ARCHIVE_MISSING' $ArchiveFull }
if (-not (Test-Path -LiteralPath $manifestPath -PathType Leaf)) { Fail 'ARCHIVE_MANIFEST_MISSING' $manifestPath }
if (-not (Test-Path -LiteralPath $signaturePath -PathType Leaf)) { Fail 'SIGNATURE_MISSING' $signaturePath }
$workPrefix = $WorkDir.TrimEnd('\', '/') + [IO.Path]::DirectorySeparatorChar
if ($ArchiveFull.StartsWith($workPrefix, [StringComparison]::OrdinalIgnoreCase)) {
  Fail 'ARCHIVE_INSIDE_REPOSITORY' 'The archive must stay outside the repository clone.'
}

$archiveHash = (Get-FileHash -Algorithm SHA256 -LiteralPath $ArchiveFull).Hash.ToLowerInvariant()
$manifestHash = (Get-FileHash -Algorithm SHA256 -LiteralPath $manifestPath).Hash.ToLowerInvariant()
$archiveBytes = (Get-Item -LiteralPath $ArchiveFull).Length
try {
  $manifest = Get-Content -Raw -LiteralPath $manifestPath | ConvertFrom-Json
} catch {
  Fail 'MANIFEST_UNREADABLE' 'The manifest is not valid JSON.'
}
if ($manifest.sourceKind -ne 'main') {
  Fail 'ARCHIVE_NOT_MAIN' ('sourceKind is ' + [string]$manifest.sourceKind + '; only a main archive belongs to the H09 drill.')
}
if ([string]$manifest.archive -ne $archiveName) {
  Fail 'MANIFEST_NAME_MISMATCH' 'manifest.archive does not match the archive file name.'
}
if ([string]$manifest.archiveSha256 -ne $archiveHash) {
  Fail 'MANIFEST_ARCHIVE_SHA256' 'Archive SHA-256 differs from its manifest.'
}
$createdAt = [DateTimeOffset]::Parse([string]$manifest.createdAt, [Globalization.CultureInfo]::InvariantCulture)
$age = [DateTimeOffset]::UtcNow - $createdAt
if ($age.TotalMilliseconds -lt 0) { Fail 'MANIFEST_DATE_FUTURE' 'The manifest creation date is in the future.' }
if ($age.TotalMilliseconds -gt 86400000) {
  Fail 'H09_RPO_FINDING' ('Archive age ' + [math]::Round($age.TotalHours, 2) + ' h exceeds the 24 h Lite RPO. Record this finding; a fresh archive is required, do not retry into green.')
}

Write-Host ('Archive preflight ok: ' + $archiveName + ' bytes=' + $archiveBytes + ' sha256=' + $archiveHash)
Write-Host ('Manifest: sha256=' + $manifestHash + ' createdAt=' + $manifest.createdAt + ' ageHours=' + [math]::Round($age.TotalHours, 2) + ' withinRpo=True')

# ---------- clone and checkout ----------
if (Test-Path -LiteralPath $WorkDir) {
  if (-not (Test-Path -LiteralPath (Join-Path $WorkDir '.git'))) {
    Fail 'WORKDIR_NOT_A_CLONE' ('WorkDir exists and is not a git clone: ' + $WorkDir)
  }
  $origin = Get-Captured 'git' @('-C', $WorkDir, 'remote', 'get-url', 'origin')
  if ($origin -ne $repoUrl) {
    Fail 'WORKDIR_ORIGIN_MISMATCH' ('Origin is ' + [string]$origin + '; expected ' + $repoUrl)
  }
  Write-Host '== git fetch origin'
  & git -C $WorkDir fetch --prune origin
  if ($LASTEXITCODE -ne 0) { Fail 'GIT_FETCH_FAILED' ('exit code ' + $LASTEXITCODE) }
} else {
  $parent = Split-Path -Parent $WorkDir
  if ($parent -and -not (Test-Path -LiteralPath $parent)) {
    New-Item -ItemType Directory -Path $parent -Force | Out-Null
  }
  Write-Host '== git clone'
  & git clone $repoUrl $WorkDir
  if ($LASTEXITCODE -ne 0) { Fail 'GIT_CLONE_FAILED' ('exit code ' + $LASTEXITCODE) }
}

if ($Commit) { $target = $Commit } else {
  $target = Get-Captured 'git' @('-C', $WorkDir, 'rev-parse', 'origin/HEAD')
  if (-not $target) { $target = 'origin/main' }
}
Write-Host ('== git checkout --detach ' + $target)
& git -C $WorkDir checkout --detach $target
if ($LASTEXITCODE -ne 0) { Fail 'GIT_CHECKOUT_FAILED' ('exit code ' + $LASTEXITCODE) }
$head = Get-Captured 'git' @('-C', $WorkDir, 'rev-parse', 'HEAD')
$dirty = Get-Captured 'git' @('-C', $WorkDir, 'status', '--porcelain')
if ($dirty) { Fail 'WORKTREE_DIRTY' 'The drill checkout has local modifications: ' + $dirty }
Write-Host ('Drill commit: ' + [string]$head)

$keysPath = Join-Path $WorkDir 'tools\backup-provenance-keys.json'
if (-not (Test-Path -LiteralPath $keysPath)) { Fail 'PINNED_KEYS_MISSING' 'tools/backup-provenance-keys.json is absent at this commit.' }
$keys = Get-Content -Raw -LiteralPath $keysPath | ConvertFrom-Json
if (-not $keys.keys -or @($keys.keys).Count -lt 1) {
  Fail 'PINNED_KEYS_EMPTY' 'No pinned provenance key at this commit; choose a commit that includes the pinned drill key.'
}

# ---------- pinned PostgreSQL image ----------
$envSource = Get-Content -Raw -LiteralPath (Join-Path $WorkDir 'tools\local-environment.mjs')
$imageMatch = [regex]::Match($envSource, "const image = '(postgres@sha256:[0-9a-f]{64})';")
if (-not $imageMatch.Success) { Fail 'POSTGRES_IMAGE_PIN_NOT_FOUND' 'Cannot read the pinned image from tools/local-environment.mjs.' }
$image = $imageMatch.Groups[1].Value
& docker image inspect --format '{{.Id}}' $image 2>$null | Out-Null
if ($LASTEXITCODE -ne 0) {
  Write-Host ('== docker pull ' + $image + ' (pinned digest)')
  & docker pull $image
  if ($LASTEXITCODE -ne 0) { Fail 'POSTGRES_IMAGE_PULL_FAILED' ('exit code ' + $LASTEXITCODE) }
}

# ---------- tooling dependencies ----------
Push-Location -LiteralPath $WorkDir
try {
  Write-Host '== npm ci --ignore-scripts'
  & $npm ci --ignore-scripts
  if ($LASTEXITCODE -ne 0) { Fail 'NPM_CI_FAILED' ('exit code ' + $LASTEXITCODE) }

  Write-Host '== npm run environment:prepare'
  & $npm run environment:prepare
  if ($LASTEXITCODE -ne 0) { Fail 'ENVIRONMENT_PREPARE_FAILED' ('exit code ' + $LASTEXITCODE) }

  Write-Host '== npm run environment:verify'
  & $npm run environment:verify
  if ($LASTEXITCODE -ne 0) { Fail 'ENVIRONMENT_VERIFY_FAILED' ('exit code ' + $LASTEXITCODE) }

  Write-Host '== npm run backup:provenance -- verify'
  & $npm run backup:provenance -- verify --archive $ArchiveFull
  if ($LASTEXITCODE -ne 0) { Fail 'PROVENANCE_REFUSED' ('provenance verify exited ' + $LASTEXITCODE) }

  Write-Host ''
  Write-Host '== npm run backup:verify (the archive passphrase is requested now, hidden;'
  Write-Host '   read it from the sealed envelope. Type does not echo and nothing is stored.)'
  & $npm run backup:verify -- --archive $ArchiveFull
  if ($LASTEXITCODE -ne 0) { Fail 'BACKUP_VERIFY_FAILED' ('backup verify exited ' + $LASTEXITCODE) }

  $evidenceDir = Join-Path $WorkDir 'tmp\backup-run'
  $evidence = Get-ChildItem -LiteralPath $evidenceDir -Filter '*.json' -File -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTimeUtc -Descending | Select-Object -First 1
  if (-not $evidence) { Fail 'EVIDENCE_MISSING' 'No evidence record was written under tmp\backup-run.' }
  $rec = Get-Content -Raw -LiteralPath $evidence.FullName | ConvertFrom-Json
  if ($rec.result -ne 'passed') { Fail 'VERIFY_NOT_PASSED' ('evidence result is ' + [string]$rec.result) }

  Write-Host ''
  Write-Host ('H09_MACHINE_B_OK commit=' + [string]$head + ' archive=' + $archiveName + ' archiveSha256=' + $archiveHash)
  Write-Host ('  manifestSha256=' + $manifestHash + ' restoreMs=' + [string]$rec.durationsMs.restore +
    ' withinRto=' + [string]$rec.withinLiteRto + ' withinRpo=' + [string]$rec.windows.withinRpo)
  Write-Host ('  match.catalog=' + [string]$rec.match.catalog + ' match.flyway=' + [string]$rec.match.flyway +
    ' match.audit=' + [string]$rec.match.audit + ' (null when the archive has no audit block)')
  Write-Host ('  evidence=' + $evidence.FullName)

  # ---------- copy-only provenance negatives (S4 subset) ----------
  if (-not $SkipNegatives) {
    Write-Host ''
    Write-Host '== Provenance negatives on copies only (the good pair is never modified)'
    $scratchRoot = Join-Path ([IO.Path]::GetTempPath()) ('h09-machine-b-negatives-' + [Guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Path $scratchRoot -Force | Out-Null
    try {
      $tamperedDir = Join-Path $scratchRoot 'tampered-manifest'
      New-Item -ItemType Directory -Path $tamperedDir -Force | Out-Null
      $tArchive = Join-Path $tamperedDir $archiveName
      Copy-Item -LiteralPath $ArchiveFull -Destination $tArchive
      Copy-Item -LiteralPath $manifestPath -Destination ($tArchive + '.json')
      Copy-Item -LiteralPath $signaturePath -Destination ($tArchive + '.json.sig')
      [IO.File]::AppendAllText(($tArchive + '.json'), ' ')
      & $npm run backup:provenance -- verify --archive $tArchive
      if ($LASTEXITCODE -eq 0) { Fail 'NEGATIVE_NOT_REFUSED' 'A tampered manifest was accepted by provenance verify.' }
      Write-Host ('NEGATIVE_OK tamperedManifest refused exit=' + $LASTEXITCODE)

      $unsignedDir = Join-Path $scratchRoot 'missing-signature'
      New-Item -ItemType Directory -Path $unsignedDir -Force | Out-Null
      $uArchive = Join-Path $unsignedDir $archiveName
      Copy-Item -LiteralPath $ArchiveFull -Destination $uArchive
      Copy-Item -LiteralPath $manifestPath -Destination ($uArchive + '.json')
      & $npm run backup:provenance -- verify --archive $uArchive
      if ($LASTEXITCODE -eq 0) { Fail 'NEGATIVE_NOT_REFUSED' 'A missing signature was accepted by provenance verify.' }
      Write-Host ('NEGATIVE_OK missingSignature refused exit=' + $LASTEXITCODE)
    } finally {
      if (Test-Path -LiteralPath $scratchRoot) {
        Remove-Item -LiteralPath $scratchRoot -Recurse -Force -ErrorAction SilentlyContinue
      }
    }
    Write-Host 'Remaining manual S4 negatives (owner, on copies only): wrong passphrase,'
    Write-Host 'unknown/revoked key, and an archive older than 24 h (record withinRpo=false as a finding).'
  }
} finally {
  Pop-Location
}

Write-Host ''
Write-Host ('H09_MACHINE_B_DONE host=' + $env:COMPUTERNAME + ' finishedUtc=' + (Get-UtcStamp))
Write-Host 'Next: fill section 7 of docs/15-FOUNDATION-9.5/phase-8/02-H09-MAIN-OFFSITE-RECOVERY-DOSSIER.md,'
Write-Host 'run environment:verify on the source host, confirm main Flyway is still 1, and keep the'
Write-Host 'good pair and manifest untouched on the medium. Never copy the passphrase with the archive.'
exit 0

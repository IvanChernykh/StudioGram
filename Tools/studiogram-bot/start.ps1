param(
  [Parameter(Mandatory=$true)]
  [ValidatePattern('(?i)^@?[a-z][a-z0-9_]{3,31}$')]
  [string]$BotUsername,
  [switch]$StoreToken,
  [switch]$Verify,
  [switch]$EnableManagement,
  [ValidateRange(1,10000)]
  [int]$Stars,
  [string]$PaymentSupportUrl
)
$ErrorActionPreference = 'Stop'
$root = Join-Path $env:LOCALAPPDATA 'StudioGram/private/control-bot'
$null = New-Item -ItemType Directory -Force -Path $root
$secret = Join-Path $root 'token.dpapi'
$token = if ($StoreToken) {
  Read-Host -Prompt 'Paste the StudioGram control bot token' -AsSecureString
} elseif (Test-Path -LiteralPath $secret) {
  ConvertTo-SecureString ((Get-Content -LiteralPath $secret -Raw).Trim())
} else {
  throw 'Run this script with -StoreToken to enter the bot token.'
}
$env:STUDIOGRAM_CONTROL_BOT_USERNAME = $BotUsername.TrimStart('@')
$env:STUDIOGRAM_CONTROL_BOT_DB = Join-Path $root 'bot.sqlite'
$settingsFile = Join-Path $root 'settings.json'
if ($PSBoundParameters.ContainsKey('Stars')) {
  $env:STUDIOGRAM_SUBSCRIPTION_STARS = [string]$Stars
  [IO.File]::WriteAllText($settingsFile, (@{ stars = $Stars } | ConvertTo-Json -Compress))
} elseif (Test-Path -LiteralPath $settingsFile) {
  $env:STUDIOGRAM_SUBSCRIPTION_STARS = [string](Get-Content -LiteralPath $settingsFile -Raw | ConvertFrom-Json).stars
}
if ($PaymentSupportUrl) { $env:STUDIOGRAM_PAYMENT_SUPPORT_URL = $PaymentSupportUrl }
$runner = Join-Path $PSScriptRoot 'service.mjs'

try {
  $env:STUDIOGRAM_CONTROL_BOT_TOKEN = [Net.NetworkCredential]::new('', $token).Password
  if ($StoreToken -or $Verify) {
    $actions = @("--verify")
    if ($EnableManagement) { $actions += "--enable-management" }
    $result = node $runner @actions
    if ($LASTEXITCODE) { exit $LASTEXITCODE }
    $identity = (($result -join [Environment]::NewLine) | ConvertFrom-Json)
    if ($identity.username -ine $env:STUDIOGRAM_CONTROL_BOT_USERNAME) { throw 'Unexpected StudioGram bot identity.' }
    if ($StoreToken) {
      [IO.File]::WriteAllText($secret, ($token | ConvertFrom-SecureString))
      [IO.File]::WriteAllText((Join-Path $root 'identity.json'), ($identity | ConvertTo-Json -Compress))
    }
    $identity | ConvertTo-Json -Compress
  }
  if (!$Verify) {
    $actions = @()
    if ($EnableManagement -and !$StoreToken) { $actions += "--enable-management" }
    node $runner @actions
    exit $LASTEXITCODE
  }
} finally {
  Remove-Item Env:STUDIOGRAM_CONTROL_BOT_TOKEN,Env:STUDIOGRAM_CONTROL_BOT_USERNAME,Env:STUDIOGRAM_CONTROL_BOT_DB -ErrorAction SilentlyContinue
}

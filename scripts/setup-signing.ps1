# Run once on your own Windows PC. Never commit the key or password.
$ErrorActionPreference = 'Stop'
$repo = 'vijaysimha0702-prog/wedding-gallery-ai'
if (-not (Get-Command gh -ErrorAction SilentlyContinue)) { throw 'Install GitHub CLI (gh) first, then run gh auth login.' }
if (-not (Get-Command keytool -ErrorAction SilentlyContinue)) { throw 'Install Java JDK 17 or add its bin directory to PATH.' }
gh auth status
if ($LASTEXITCODE -ne 0) { throw 'Run gh auth login first.' }
$existing = gh secret list --repo $repo --json name --jq '.[].name'
if ($LASTEXITCODE -ne 0) { throw 'Cannot read GitHub Actions secret names. Check repository administrator permissions.' }
if ($existing -match '^WEDDING_(KEYSTORE_BASE64|KEYSTORE_PASSWORD|CERT_SHA256)$') { throw 'Signing secrets already exist. Do not rotate the signing key. Contact the maintainer to recover or verify the existing setup.' }
$dir = Join-Path $env:LOCALAPPDATA 'WeddingGallerySigning'
if (Test-Path $dir) { throw "A signing backup already exists at $dir. Do not generate a replacement key." }
New-Item -ItemType Directory -Path $dir | Out-Null
$key = Join-Path $dir 'wedding-signing.p12'
$cert = Join-Path $dir 'wedding-cert.der'
Write-Host 'Choose a strong unique signing password (at least 16 characters) and save it in your private password manager. It is required to restore the key on another computer.'
$secure = Read-Host 'Signing password' -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try { $password = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
if ($password.Length -lt 16) { Remove-Item $dir; throw 'Use a password with at least 16 characters. No signing key was created.' }
$env:WEDDING_LOCAL_PASSWORD = $password
function Set-Secret([string]$name, [string]$value) {
  $info = New-Object System.Diagnostics.ProcessStartInfo
  $info.FileName = (Get-Command gh).Source
  $info.Arguments = "secret set $name --repo $repo"
  $info.UseShellExecute = $false
  $info.RedirectStandardInput = $true
  $p = [System.Diagnostics.Process]::Start($info)
  try { $p.StandardInput.Write($value); $p.StandardInput.Close(); $p.WaitForExit(); if ($p.ExitCode -ne 0) { throw "Failed to configure $name. Keep the existing local key; do not generate another." } } finally { $p.Dispose() }
}
try {
  & keytool -genkeypair -keystore $key -storetype PKCS12 -alias wedding -keyalg RSA -keysize 3072 -validity 36500 -dname 'CN=Wedding Gallery AI, O=Private Gallery' -storepass:env WEDDING_LOCAL_PASSWORD -keypass:env WEDDING_LOCAL_PASSWORD
  if ($LASTEXITCODE -ne 0) { throw 'Key generation failed.' }
  ConvertTo-SecureString $password -AsPlainText -Force | ConvertFrom-SecureString | Set-Content -Path (Join-Path $dir 'password.dpapi') -Encoding ASCII
  & keytool -exportcert -keystore $key -alias wedding -storepass:env WEDDING_LOCAL_PASSWORD -file $cert
  if ($LASTEXITCODE -ne 0) { throw 'Certificate export failed.' }
  $fingerprint = (Get-FileHash -Algorithm SHA256 $cert).Hash.ToLowerInvariant()
  Set-Secret 'WEDDING_KEYSTORE_BASE64' ([Convert]::ToBase64String([IO.File]::ReadAllBytes($key)))
  Set-Secret 'WEDDING_KEYSTORE_PASSWORD' $password
  Set-Secret 'WEDDING_CERT_SHA256' $fingerprint
  Write-Host "Permanent signing configured. Back up wedding-signing.p12 and wedding-cert.der from $dir to your private storage. Keep the password separately in your password manager. Do not share them. The DPAPI password file is only recoverable under the same Windows user profile."
  Write-Host "Certificate SHA256: $fingerprint"
  gh workflow run android.yml --repo $repo --ref main
  if ($LASTEXITCODE -ne 0) { Write-Warning 'Secrets are saved. Start Build Wedding Gallery APK manually from GitHub Actions.' }
} finally {
  Remove-Item Env:WEDDING_LOCAL_PASSWORD -ErrorAction SilentlyContinue
  $password = $null
  $secure.Dispose()
}

# Signs the FocusForge app in this folder with your own private key.
# The first run creates the key. It stays on this computer and is never sent anywhere.
# Needs apksigner.jar, debug.keystore and focusforge-*-unsigned.apk next to this file.
param(
    [string]$KeyFolder = (Join-Path $HOME 'FocusForge-key'),
    [string]$JavaFolder = (Join-Path $env:LOCALAPPDATA 'FocusForge-java')
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue' # Downloads are many times slower with a progress bar.

$key = Join-Path $KeyFolder 'focusforge.keystore'
$proof = Join-Path $KeyFolder 'focusforge.lineage'
$signer = Join-Path $PSScriptRoot 'apksigner.jar'
$testKey = Join-Path $PSScriptRoot 'debug.keystore'

function Find-Java {
    Get-ChildItem $JavaFolder -Recurse -File -ErrorAction SilentlyContinue |
        Where-Object { $_.BaseName -eq 'keytool' } | Select-Object -First 1
}

function Install-Java {
    Write-Host 'Downloading Java (about 50 MB, only the first time)'
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    $address = 'https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jre/hotspot/normal/eclipse'
    $zip = Join-Path ([IO.Path]::GetTempPath()) 'focusforge-java.zip'
    Invoke-WebRequest $address -OutFile $zip -UseBasicParsing
    Expand-Archive $zip $JavaFolder -Force
    Remove-Item $zip
    $java = Get-ChildItem $JavaFolder -Recurse -Filter java.exe | Select-Object -First 1
    $signature = Get-AuthenticodeSignature $java.FullName
    if ($signature.Status -ne 'Valid' -or $signature.SignerCertificate.Subject -notmatch 'Eclipse') {
        Remove-Item $JavaFolder -Recurse
        throw 'The downloaded Java is not signed by Eclipse, so it was deleted.'
    }
}

function Read-Password([string]$prompt) {
    (New-Object Net.NetworkCredential('', (Read-Host $prompt -AsSecureString))).Password
}

function Invoke-Checked([string]$what, [string]$program, [string[]]$arguments) {
    & $program @arguments | Out-Host
    if ($LASTEXITCODE -ne 0) { throw "$what failed. Nothing on your phone has changed." }
}

$unsigned = @(Get-ChildItem $PSScriptRoot -Filter 'focusforge-*-unsigned.apk')
if ($unsigned.Count -ne 1) { throw 'There must be exactly one focusforge-*-unsigned.apk in this folder.' }
$signed = $unsigned[0].FullName -replace '-unsigned\.apk$', '.apk'

if (-not (Find-Java)) { Install-Java }
$keytool = (Find-Java).FullName
$java = Join-Path (Split-Path $keytool) 'java'

try {
    if (Test-Path $key) {
        $env:FOCUSFORGE_PASSWORD = Read-Password 'Password of your key'
        & $keytool -list -keystore $key -storepass:env FOCUSFORGE_PASSWORD | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'That password does not open the key. Run the script again.' }
    } else {
        Write-Host "There is no key in $KeyFolder yet."
        Write-Host 'If you made one before, stop here and copy it back. A second key cannot update your app.'
        if ((Read-Host 'Type NEW to create your key') -ne 'NEW') { throw 'Stopped. No key was created.' }
        $first = Read-Password 'Choose a password (at least 8 English letters, digits or signs)'
        if ($first -cnotmatch '^[!-~]{8,}$') { throw 'Use at least 8 English letters, digits or signs, without spaces.' }
        if ($first -cne (Read-Password 'Type it again')) { throw 'The two passwords differ. Run the script again.' }
        $env:FOCUSFORGE_PASSWORD = $first
        New-Item -ItemType Directory -Force $KeyFolder | Out-Null
        Invoke-Checked 'Creating the key' $keytool @(
            '-genkeypair', '-keystore', $key, '-storetype', 'PKCS12', '-alias', 'focusforge',
            '-keyalg', 'RSA', '-keysize', '4096', '-validity', '18250', '-dname', 'CN=FocusForge',
            '-storepass:env', 'FOCUSFORGE_PASSWORD'
        )
    }

    # The test key vouches for the new key. This is what lets the phone keep the app's data.
    # The test key is public, so it is trusted for nothing else.
    if (-not (Test-Path $proof)) {
        Invoke-Checked 'Linking the new key to the test key' $java @(
            '-jar', $signer, 'rotate', '--out', $proof,
            '--old-signer', '--ks', $testKey, '--ks-pass', 'pass:android',
            '--set-installed-data', 'true', '--set-shared-uid', 'false', '--set-permission', 'false',
            '--set-rollback', 'false', '--set-auth', 'false',
            '--new-signer', '--ks', $key, '--ks-pass', 'env:FOCUSFORGE_PASSWORD'
        )
    }

    Invoke-Checked 'Signing' $java @(
        '-jar', $signer, 'sign', '--v4-signing-enabled', 'false', '--out', $signed, '--lineage', $proof,
        '--ks', $testKey, '--ks-pass', 'pass:android',
        '--next-signer', '--ks', $key, '--ks-pass', 'env:FOCUSFORGE_PASSWORD',
        $unsigned[0].FullName
    )
    Invoke-Checked 'Checking the signature' $java @('-jar', $signer, 'verify', $signed)
} finally {
    $env:FOCUSFORGE_PASSWORD = $null
}

Write-Host ''
Write-Host "Signed: $signed" -ForegroundColor Green
Write-Host "Now copy the folder $KeyFolder to a USB stick or private drive, and save the password elsewhere."

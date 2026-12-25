$ErrorActionPreference = 'Stop'
$mallNacosEnvPath = Join-Path $PSScriptRoot '.env.nacos'
if (Test-Path -LiteralPath $mallNacosEnvPath) {
    throw 'deploy/.env.nacos already exists. It was not overwritten.'
}

$mallNacosRng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $mallNacosTokenBytes = New-Object byte[] 48
    $mallNacosIdentityBytes = New-Object byte[] 32
    $mallNacosRng.GetBytes($mallNacosTokenBytes)
    $mallNacosRng.GetBytes($mallNacosIdentityBytes)
    $mallNacosToken = [Convert]::ToBase64String($mallNacosTokenBytes)
    $mallNacosIdentity = [BitConverter]::ToString($mallNacosIdentityBytes).Replace('-', '').ToLowerInvariant()
    $mallNacosNamespace = [guid]::NewGuid().ToString()
    $mallNacosContents = @(
        '# Generated local Nacos learning environment. Do not commit this file.'
        'NACOS_IMAGE=nacos/nacos-server:v3.0.3'
        ('NACOS_AUTH_TOKEN=' + $mallNacosToken)
        ('NACOS_AUTH_IDENTITY_KEY=mall_rebuild_' + $mallNacosIdentity.Substring(0, 16))
        ('NACOS_AUTH_IDENTITY_VALUE=' + $mallNacosIdentity)
        ''
        '# Create this namespace ID in the NEW console before starting the applications.'
        'NACOS_SERVER_ADDR=127.0.0.1:18848'
        ('NACOS_NAMESPACE=' + $mallNacosNamespace)
        'SERVICE_REGISTER_IP=127.0.0.1'
        'NACOS_USERNAME=nacos'
        '# Set locally after initializing the new console administrator password.'
        'NACOS_PASSWORD='
    ) -join "`n"

    $mallNacosStream = [System.IO.File]::Open(
        $mallNacosEnvPath, [System.IO.FileMode]::CreateNew,
        [System.IO.FileAccess]::Write, [System.IO.FileShare]::None)
    try {
        $mallNacosWriter = New-Object System.IO.StreamWriter($mallNacosStream, [System.Text.UTF8Encoding]::new($false))
        try {
            $mallNacosWriter.WriteLine($mallNacosContents)
        } finally {
            $mallNacosWriter.Dispose()
        }
    } finally {
        $mallNacosStream.Dispose()
    }
    Write-Output 'Created deploy/.env.nacos with fresh secrets; secret values are not printed.'
    Write-Output ('Namespace ID to create: ' + $mallNacosNamespace)
} finally {
    $mallNacosRng.Dispose()
}

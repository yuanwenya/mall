param(
    [ValidateSet('http://127.0.0.1:18002', 'http://127.0.0.1:18000/mall-auth')]
    [string]$BaseUrl = 'http://127.0.0.1:18002',
    [ValidateNotNullOrEmpty()]
    [string]$Username = 'learner',
    [switch]$ReadProduct,
    [ValidateRange(1, 9223372036854775807)]
    [long]$ProductId = 1,
    [ValidateRange(1, 50)]
    [int]$ProductReads = 1
)

$ErrorActionPreference = 'Stop'
if ($ReadProduct -and $BaseUrl -ne 'http://127.0.0.1:18000/mall-auth') {
    throw 'Use the gateway BaseUrl when requesting a product through the gateway.'
}
Write-Host ('Login destination: ' + $BaseUrl)
Write-Host 'Enter your mall business account password, NOT the Nacos console password.'
$mallCredential = Get-Credential -UserName $Username -Message 'Mall business account login'
if ($null -eq $mallCredential) {
    throw 'Login cancelled.'
}

try {
    $mallLoginJson = @{
        username = $mallCredential.UserName
        password = $mallCredential.GetNetworkCredential().Password
    } | ConvertTo-Json -Compress

    $mallLoginResult = Invoke-RestMethod -Method Post `
        -Uri ($BaseUrl + '/auth/admin/login') `
        -ContentType 'application/json; charset=utf-8' `
        -Body ([System.Text.Encoding]::UTF8.GetBytes($mallLoginJson)) `
        -TimeoutSec 15

    if ($mallLoginResult.code -ne 200 -or $null -eq $mallLoginResult.data `
            -or [string]::IsNullOrWhiteSpace($mallLoginResult.data.token) `
            -or $mallLoginResult.data.tokenName -ne 'Authorization') {
        throw 'Login did not return a successful response with the expected token.'
    }

    $mallHeaders = @{
        Authorization = [string]$mallLoginResult.data.tokenHead + [string]$mallLoginResult.data.token
    }
    $mallCurrentResult = Invoke-RestMethod -Method Get `
        -Uri ($BaseUrl + '/auth/admin/me') `
        -Headers $mallHeaders `
        -TimeoutSec 15

    if ($mallCurrentResult.code -ne 200 -or $null -eq $mallCurrentResult.data `
            -or [string]::IsNullOrWhiteSpace($mallCurrentResult.data.username)) {
        throw 'Current-account verification failed after login.'
    }

    $mallSummary = [ordered]@{
        LoginCode = $mallLoginResult.code
        CurrentCode = $mallCurrentResult.code
        Username = $mallCurrentResult.data.username
        TokenReturned = $true
    }

    if ($ReadProduct) {
        $mallInstanceSamples = @()
        for ($mallReadIndex = 1; $mallReadIndex -le $ProductReads; $mallReadIndex++) {
            $mallProductResponse = Invoke-WebRequest -UseBasicParsing -Method Get `
                -Uri ('http://127.0.0.1:18000/mall-admin/products/' + $ProductId) `
                -Headers $mallHeaders `
                -TimeoutSec 15
            $mallProductResult = $mallProductResponse.Content | ConvertFrom-Json

            if ($mallProductResult.code -ne 200 -or $null -eq $mallProductResult.data `
                    -or $null -eq $mallProductResult.data.product `
                    -or $mallProductResult.data.product.id -ne $ProductId `
                    -or $null -eq $mallProductResult.data.skuList `
                    -or $null -eq $mallProductResult.data.parameters) {
                throw 'Product read did not return the expected product detail.'
            }
            $mallInstance = [string]$mallProductResponse.Headers['X-Mall-Instance']
            if ([string]::IsNullOrWhiteSpace($mallInstance)) {
                $mallInstance = '(instance header disabled or absent)'
            }
            $mallInstanceSamples += $mallInstance
        }

        $mallSummary.ProductCode = $mallProductResult.code
        $mallSummary.ProductId = $mallProductResult.data.product.id
        $mallSummary.ProductName = $mallProductResult.data.product.name
        $mallSummary.SkuCount = @($mallProductResult.data.skuList).Count
        $mallSummary.ParameterCount = @($mallProductResult.data.parameters).Count
        $mallSummary.ProductReads = $ProductReads
        $mallSummary.InstanceSamples = $mallInstanceSamples -join ', '
    }

    [pscustomobject]$mallSummary
} finally {
    # Do not export credentials, login response or headers into the caller's session.
    Remove-Variable mallLoginJson, mallLoginResult, mallHeaders, mallCurrentResult, mallCredential, mallProductResult, mallSummary, mallProductResponse, mallInstanceSamples, mallInstance, mallReadIndex `
        -ErrorAction SilentlyContinue
}

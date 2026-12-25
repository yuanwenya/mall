<# Local/test sandbox only. Preparation is the default; -Send explicitly submits a sandbox callback.
   Reuse PaymentId/EventId and PaidAtUtc when replaying the same fact. Never put the secret in this file. #>
param(
    [Parameter(Mandatory=$true)][string]$OrderSn,
    [Parameter(Mandatory=$true)][decimal]$Amount,
    [string]$GatewayUrl='http://127.0.0.1:18000',
    [string]$PaymentId=('pay_'+[guid]::NewGuid().ToString('N')),
    [string]$EventId=('evt_'+[guid]::NewGuid().ToString('N')),
    [datetime]$PaidAtUtc=([datetime]::UtcNow),
    [switch]$Send
)
$ErrorActionPreference='Stop'
$mallPaymentSecret=$env:MALL_SANDBOX_PAYMENT_SECRET
if ([string]::IsNullOrEmpty($mallPaymentSecret) -or $mallPaymentSecret.Length -lt 32 -or $mallPaymentSecret.Length -gt 256) {
    throw 'Set MALL_SANDBOX_PAYMENT_SECRET in this PowerShell session to the same local sandbox secret used by IDEA (32-256 characters).'
}
if ($Amount -lt 0 -or [decimal]::Round($Amount,2) -ne $Amount) {throw 'Amount must be nonnegative with at most two decimal places.'}
$mallMerchant=$env:MALL_SANDBOX_MERCHANT
if ([string]::IsNullOrEmpty($mallMerchant)) {$mallMerchant='mall_learning'}
$mallInvariant=[System.Globalization.CultureInfo]::InvariantCulture
$mallPaidAt=$PaidAtUtc.ToUniversalTime().ToString("yyyy-MM-dd'T'HH:mm:ss.fff",$mallInvariant)
$mallAmount=$Amount.ToString('F2',$mallInvariant)
$mallCanonical=@($EventId,$PaymentId,$OrderSn,$mallMerchant,'CNY',$mallAmount,$mallPaidAt) -join "`n"
$mallHmac=New-Object System.Security.Cryptography.HMACSHA256
try {
    $mallHmac.Key=[System.Text.Encoding]::UTF8.GetBytes($mallPaymentSecret)
    $mallSignature=([System.BitConverter]::ToString($mallHmac.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($mallCanonical)))).Replace('-','').ToLowerInvariant()
} finally {$mallHmac.Dispose()}
$mallPayload=@{eventId=$EventId;paymentId=$PaymentId;orderSn=$OrderSn;merchant=$mallMerchant;currency='CNY';amount=$Amount;paidAtUtc=$mallPaidAt}|ConvertTo-Json -Compress
if ($Send) {
    Invoke-RestMethod -Method Post -Uri ($GatewayUrl.TrimEnd('/')+'/mall-portal/payment/notify') -ContentType 'application/json; charset=utf-8' -Headers @{'X-Payment-Signature'=$mallSignature} -Body ([System.Text.Encoding]::UTF8.GetBytes($mallPayload))
} else {
    Write-Output 'Prepared sandbox fact; no HTTP request was sent. Use -Send only after checking the order and amount.'
    Write-Output $mallPayload
}

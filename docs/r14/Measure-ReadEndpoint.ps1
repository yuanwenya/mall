param(
    [Parameter(Mandatory=$true)][string]$Token,
    [ValidateRange(5,200)][int]$Samples=30,
    [string]$Uri='http://127.0.0.1:18000/mall-admin/products?pageNum=1&pageSize=5'
)
$ErrorActionPreference='Stop'
$target=[Uri]$Uri
if ($target.Scheme -ne 'http' -or $target.Host -notin @('127.0.0.1','localhost') -or $target.Port -ne 18000 -or $target.AbsolutePath -ne '/mall-admin/products') {
    throw 'This learning sampler only permits the local GET product-list endpoint on port 18000'
}
$projectRoot=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$resultDir=Join-Path $projectRoot ('mall-admin/target/verification/r14-http/'+(Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $resultDir -Force | Out-Null
$bearer=if($Token.StartsWith('Bearer ')){$Token}else{'Bearer '+$Token}
$records=New-Object System.Collections.Generic.List[object]
$all=[System.Diagnostics.Stopwatch]::StartNew()
for($i=0;$i -lt $Samples;$i++) {
    $timer=[System.Diagnostics.Stopwatch]::StartNew()
    $status=0; $businessCode=$null; $success=$false
    try {
        $response=Invoke-WebRequest -UseBasicParsing -Method Get -Uri $Uri -Headers @{Authorization=$bearer} -TimeoutSec 10
        $status=[int]$response.StatusCode
        $body=$response.Content | ConvertFrom-Json
        $businessCode=$body.code
        $success=($status -eq 200 -and $businessCode -eq 200)
    } catch {
        if($_.Exception.Response){$status=[int]$_.Exception.Response.StatusCode}
        # Do not serialize exceptions, request headers, tokens or response bodies.
    } finally {$timer.Stop()}
    $records.Add([pscustomobject]@{index=$i+1;durationMs=[math]::Round($timer.Elapsed.TotalMilliseconds,3);httpStatus=$status;businessCode=$businessCode;success=$success})
}
$all.Stop()
$sorted=@($records.durationMs | Sort-Object)
$ok=@($records | Where-Object success).Count
$summary=[pscustomobject]@{
    scope='sequential local read sampler, not a concurrent capacity benchmark'
    samples=$Samples;successes=$ok;errors=$Samples-$ok
    businessErrorRate=($Samples-$ok)/$Samples
    meanMs=($sorted | Measure-Object -Average).Average
    p95Ms=$sorted[[math]::Ceiling($Samples*0.95)-1]
    p99Ms=$sorted[[math]::Ceiling($Samples*0.99)-1]
    successfulRequestsPerSecond=$ok/$all.Elapsed.TotalSeconds
}
$records | Export-Csv -LiteralPath (Join-Path $resultDir 'samples.csv') -NoTypeInformation -Encoding utf8
$summary | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $resultDir 'summary.json') -Encoding utf8
Write-Output $resultDir

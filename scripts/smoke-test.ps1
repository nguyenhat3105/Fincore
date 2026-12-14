param(
    [Parameter(Mandatory = $false)]
    [string]$BaseUrl = $env:FINCORE_BASE_URL
)

$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($BaseUrl)) {
    throw 'Provide -BaseUrl or FINCORE_BASE_URL.'
}
$BaseUrl = $BaseUrl.TrimEnd('/')
$suffix = "$(Get-Date -Format yyyyMMddHHmmss)-$(Get-Random -Maximum 9999)"
$email = "smoke+$suffix@fincore.invalid"
$password = "Smoke${suffix}Aa1"

function Invoke-FincoreRequest {
    param([string]$Method, [string]$Path, [object]$Body, [string]$Token)
    $headers = @{ 'X-Correlation-ID' = "smoke-$suffix" }
    if ($Token) { $headers.Authorization = "Bearer $Token" }
    $parameters = @{ Uri = "$BaseUrl$Path"; Method = $Method; Headers = $headers }
    if ($null -ne $Body) {
        $parameters.ContentType = 'application/json'
        $parameters.Body = $Body | ConvertTo-Json -Compress
    }
    $response = Invoke-WebRequest @parameters
    if (-not $response.Headers['X-Correlation-ID']) { throw "$Path omitted X-Correlation-ID" }
    $content = if ($response.Content -is [byte[]]) {
        [System.Text.Encoding]::UTF8.GetString($response.Content)
    } else {
        [string]$response.Content
    }
    return $content | ConvertFrom-Json
}

$health = Invoke-FincoreRequest GET '/actuator/health'
if ($health.status -ne 'UP') { throw 'Health endpoint is not UP.' }
Invoke-FincoreRequest GET '/actuator/info' | Out-Null
Invoke-FincoreRequest GET '/api/v1/system/info' | Out-Null
$credentials = @{ email = $email; password = $password }
Invoke-FincoreRequest POST '/api/v1/auth/register' $credentials | Out-Null
$login = Invoke-FincoreRequest POST '/api/v1/auth/login' $credentials
Invoke-FincoreRequest GET '/api/v1/users/me' $null $login.accessToken | Out-Null
Invoke-FincoreRequest POST '/api/v1/wallets' @{ currency = 'VND' } $login.accessToken | Out-Null
$wallets = @(Invoke-FincoreRequest GET '/api/v1/wallets' $null $login.accessToken)
if ($wallets.Count -ne 1 -or $wallets[0].currency -ne 'VND') { throw 'Wallet smoke assertion failed.' }

Write-Host "FINCORE staging smoke test passed for $BaseUrl"

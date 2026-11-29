# End-to-end smoke test through the API Gateway.
#   .\scripts\smoke-test.ps1                                  (local, http://localhost:8000)
#   .\scripts\smoke-test.ps1 -BaseUrl http://<elastic-ip>:8000 (AWS deployment)
param(
    [string]$BaseUrl = "http://localhost:8000",
    [int]$WaitSeconds = 240
)

$ErrorActionPreference = "Stop"
$results = New-Object System.Collections.Generic.List[object]

function Invoke-Api {
    param([string]$Method, [string]$Path, $Body = $null, [string]$Token = $null)
    $headers = @{}
    if ($Token) { $headers["Authorization"] = "Bearer $Token" }
    $params = @{ Method = $Method; Uri = "$BaseUrl$Path"; Headers = $headers; UseBasicParsing = $true }
    if ($null -ne $Body) { $params["Body"] = ($Body | ConvertTo-Json -Depth 5); $params["ContentType"] = "application/json" }
    try {
        $r = Invoke-WebRequest @params
        $json = $null
        if ($r.Content) { try { $json = $r.Content | ConvertFrom-Json } catch { $json = $r.Content } }
        return @{ Status = [int]$r.StatusCode; Body = $json }
    } catch [System.Net.WebException] {
        $resp = $_.Exception.Response
        if ($null -eq $resp) { return @{ Status = 0; Body = $_.Exception.Message } }
        return @{ Status = [int]$resp.StatusCode; Body = $null }
    }
}

function Test-Step {
    param([string]$Name, [bool]$Ok, [string]$Detail = "")
    $results.Add([pscustomobject]@{ Result = $(if ($Ok) { "PASS" } else { "FAIL" }); Step = $Name; Detail = $Detail })
}

# 0. Wait until the Gateway can reach User-Service through Eureka
Write-Host "Waiting for $BaseUrl ..." -NoNewline
$deadline = (Get-Date).AddSeconds($WaitSeconds)
do {
    $p = Invoke-Api GET "/user/port"
    if ($p.Status -eq 200) { break }
    Write-Host "." -NoNewline; Start-Sleep 5
} while ((Get-Date) -lt $deadline)
Write-Host ""
Test-Step "Gateway -> User-Service via Eureka" ($p.Status -eq 200) "$($p.Body)"

$run = Get-Random -Minimum 100000 -Maximum 999999
$adminEmail = "admin$run@demo.com"; $userEmail = "user$run@demo.com"

# 1. Register + login (JWT with role)
$r = Invoke-Api POST "/user/register" @{ name = "Demo Admin"; email = $adminEmail; password = "admin123"; contact = "9$run" + "001"; role = "ADMIN" }
Test-Step "Register ADMIN" ($r.Status -eq 201) "role=$($r.Body.role)"
$r = Invoke-Api POST "/user/register" @{ name = "Demo User"; email = $userEmail; password = "user1234"; contact = "8$run" + "002" }
Test-Step "Register USER (default role)" ($r.Status -eq 201 -and $r.Body.role -eq "USER") "id=$($r.Body.id)"
$userId = $r.Body.id

$r = Invoke-Api POST "/user/register" @{ name = "X"; email = "bad"; password = "1"; contact = "1" }
Test-Step "Invalid register -> 400" ($r.Status -eq 400)

$admin = (Invoke-Api POST "/user/login" @{ email = $adminEmail; password = "admin123" }).Body.token
$user = (Invoke-Api POST "/user/login" @{ email = $userEmail; password = "user1234" }).Body.token
Test-Step "Login returns JWTs" ([bool]$admin -and [bool]$user)
Test-Step "Wrong password -> 401" ((Invoke-Api POST "/user/login" @{ email = $userEmail; password = "wrong" }).Status -eq 401)

# 2. Security
Test-Step "No token -> 401" ((Invoke-Api GET "/user/all").Status -eq 401)
Test-Step "USER on /user/all -> 403" ((Invoke-Api GET "/user/all" -Token $user).Status -eq 403)
Test-Step "ADMIN on /user/all -> 200" ((Invoke-Api GET "/user/all" -Token $admin).Status -eq 200)

# 3. Subscription -> User + Payment (Feign), past end date so it is due for auto-renewal
$r = Invoke-Api POST "/subscription/add" @{ userId = $userId; planName = "PREMIUM"; currency = "INR"; amount = 499.00; startDate = "2026-09-01"; endDate = "2026-10-01" } -Token $user
Test-Step "Create subscription -> ACTIVE" ($r.Status -eq 201 -and $r.Body.status -eq "ACTIVE") "id=$($r.Body.subscriptionId) autoRenew=$($r.Body.autoRenew)"
$subId = $r.Body.subscriptionId

$r = Invoke-Api POST "/subscription/add" @{ userId = $userId; planName = "BASIC"; paymentMode = "FORCE_FAILURE" } -Token $user
Test-Step "FORCE_FAILURE -> PAYMENT_FAILED" ($r.Body.status -eq "PAYMENT_FAILED")

Test-Step "Validation on subscription -> 400" ((Invoke-Api POST "/subscription/add" @{ userId = -1; planName = "GOLD" } -Token $user).Status -eq 400)

# 4. NEW FEATURE: auto-renewal billing job (system JWT -> PaymentService)
$r = Invoke-Api POST "/subscription/billing/run" -Token $admin
Test-Step "Billing job (ADMIN)" ($r.Status -eq 200) "autoRenewed=$($r.Body.autoRenewed)"
$r = Invoke-Api GET "/subscription/get/$subId" -Token $user
Test-Step "Auto-renewed: ACTIVE, renewalCount 1" ($r.Body.status -eq "ACTIVE" -and $r.Body.renewalCount -ge 1) "endDate=$($r.Body.endDate)"

$r = Invoke-Api GET "/api/payments/subscription/$subId" -Token $user
Test-Step "PaymentService has first + renewal payment" (@($r.Body).Count -ge 2) "payments=$(@($r.Body).Count)"

$r = Invoke-Api GET "/subscription/history/$subId" -Token $user
$actions = (@($r.Body) | ForEach-Object { $_.action }) -join ","
Test-Step "History (OneToMany)" ($actions -match "AUTO_RENEWED") $actions

# 5. NEW FEATURE: revenue analytics (+ live collected revenue from PaymentService)
Test-Step "USER on analytics -> 403" ((Invoke-Api GET "/subscription/analytics" -Token $user).Status -eq 403)
$r = Invoke-Api GET "/subscription/analytics" -Token $admin
Test-Step "Analytics (ADMIN)" ($r.Status -eq 200 -and $r.Body.mrr -gt 0) "MRR=$($r.Body.mrr) ARR=$($r.Body.arr) churn=$($r.Body.churnRatePercent)% collected=$($r.Body.collectedRevenue.totalCollected)"

# 6. Life-cycle end
$r = Invoke-Api PUT "/subscription/auto-renew/${subId}?enabled=false" -Token $user
Test-Step "Turn auto-renew off" ($r.Body.autoRenew -eq $false)
Test-Step "Cancel" ((Invoke-Api PUT "/subscription/cancel/$subId" -Token $user).Status -eq 200)
Test-Step "Cancel again -> 409" ((Invoke-Api PUT "/subscription/cancel/$subId" -Token $user).Status -eq 409)

$results | Format-Table -AutoSize | Out-String -Width 200 | Write-Host
$failed = @($results | Where-Object Result -eq "FAIL").Count
Write-Host ("{0} passed, {1} failed" -f ($results.Count - $failed), $failed)
if ($failed -gt 0) { exit 1 }

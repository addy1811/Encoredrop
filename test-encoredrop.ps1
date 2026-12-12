# EncoreDrop backend verification test
# Usage:
#   powershell -ExecutionPolicy Bypass -File .\test-encoredrop.ps1
#
# Optional:
#   powershell -ExecutionPolicy Bypass -File .\test-encoredrop.ps1 -EventId "YOUR-EVENT-UUID"
#
# The script tests the real Gateway APIs exposed by the controllers:
#   POST /api/auth/register
#   POST /api/auth/login
#   GET  /api/auth/me
#   GET  /api/events/{eventId}/seats
#   POST /api/waiting-room/join
#   GET  /api/waiting-room/status
#   POST /api/seats/{seatId}/hold
#   POST /api/orders
#   GET  /api/orders/{orderId}


param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$EventId = "6d0a887a-dfa4-45c7-a0e2-aae1c1509aed",
    [int]$AdmissionTimeoutSeconds = 40,
    [int]$PaymentTimeoutSeconds = 30
)

$ErrorActionPreference = "Stop"
$script:Passed = 0
$script:Failed = 0
$script:Skipped = 0

function Pass([string]$message) {
    $script:Passed++
    Write-Host "PASS  $message" -ForegroundColor Green
}

function Fail([string]$message) {
    $script:Failed++
    Write-Host "FAIL  $message" -ForegroundColor Red
}

function Skip([string]$message) {
    $script:Skipped++
    Write-Host "SKIP  $message" -ForegroundColor Yellow
}

function Info([string]$message) {
    Write-Host "      $message" -ForegroundColor Gray
}

function Get-StatusCode($errorRecord) {
    try {
        if ($null -ne $errorRecord.Exception.Response) {
            return [int]$errorRecord.Exception.Response.StatusCode
        }
    } catch {}
    return 0
}

function Get-ErrorBody($errorRecord) {
    try {
        $response = $errorRecord.Exception.Response
        if ($null -ne $response) {
            $stream = $response.GetResponseStream()
            if ($null -ne $stream) {
                $reader = New-Object System.IO.StreamReader($stream)
                return $reader.ReadToEnd()
            }
        }
    } catch {}
    return ""
}

function Invoke-Json {
    param(
        [ValidateSet("GET","POST","PUT","DELETE","PATCH")]
        [string]$Method,
        [string]$Url,
        [object]$Body = $null,
        [hashtable]$Headers = @{},
        [int[]]$ExpectedStatus = @(200,201,202)
    )

    $params = @{
        Method = $Method
        Uri = $Url
        Headers = $Headers
        ErrorAction = "Stop"
    }

    if ($null -ne $Body) {
        $params.ContentType = "application/json"
        $params.Body = ($Body | ConvertTo-Json -Depth 10)
    }

    try {
        $response = Invoke-WebRequest @params
        $code = [int]$response.StatusCode

        if ($ExpectedStatus -notcontains $code) {
            throw "Expected HTTP $($ExpectedStatus -join ', '), got HTTP $code"
        }

        if ([string]::IsNullOrWhiteSpace($response.Content)) {
            return $null
        }

        return ($response.Content | ConvertFrom-Json)
    }
    catch {
        throw
    }
}

function Assert-HttpFailure {
    param(
        [string]$Name,
        [scriptblock]$Action,
        [int[]]$ExpectedStatus = @(400,401,403,404,409,422)
    )

    try {
        & $Action | Out-Null
        Fail "$Name - request unexpectedly succeeded"
        return $false
    }
    catch {
        $code = Get-StatusCode $_
        if ($ExpectedStatus -contains $code) {
            Pass "$Name - correctly rejected with HTTP $code"
            return $true
        }

        $body = Get-ErrorBody $_
        Fail "$Name - expected rejection $($ExpectedStatus -join ', '), got HTTP $code. $body"
        return $false
    }
}

function Test-Url {
    param([string]$Name, [string]$Url)

    try {
        $r = Invoke-WebRequest -Uri $Url -Method GET -TimeoutSec 8 -ErrorAction Stop
        Pass "$Name (HTTP $($r.StatusCode))"
        return $true
    }
    catch {
        Fail "$Name - $($_.Exception.Message)"
        return $false
    }
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host " EncoreDrop - Backend Verification Test" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "Gateway : $BaseUrl"
Write-Host "Event   : $EventId"
Write-Host ""

# ------------------------------------------------------------
# 0. Basic infrastructure / gateway checks
# ------------------------------------------------------------
Write-Host "[0] Infrastructure and service checks" -ForegroundColor Cyan

$healthOk = Test-Url "Gateway actuator health" "$BaseUrl/actuator/health"

if (-not $healthOk) {
    Write-Host ""
    Write-Host "Gateway is not reachable. Stop here: the API flow cannot be tested." -ForegroundColor Red
    Write-Host "Run: docker compose ps" -ForegroundColor Yellow
    exit 2
}

# These ports are explicitly exposed in docker-compose.yml.
Test-Url "Auth service health" "http://localhost:8081/actuator/health" | Out-Null
Test-Url "Inventory service health" "http://localhost:8082/actuator/health" | Out-Null
Test-Url "Waiting-room health" "http://localhost:8083/actuator/health" | Out-Null
Test-Url "Order service health" "http://localhost:8084/actuator/health" | Out-Null
Test-Url "Payment service health" "http://localhost:8085/actuator/health" | Out-Null

# ------------------------------------------------------------
# 1. Register
# ------------------------------------------------------------
Write-Host ""
Write-Host "[1] Authentication" -ForegroundColor Cyan

$unique = [guid]::NewGuid().ToString("N").Substring(0,12)
$email = "encoredrop-test-$unique@example.com"
$password = "Password123!"
$fullName = "EncoreDrop Automated Test"

$registerBody = @{
    email = $email
    password = $password
    fullName = $fullName
}

try {
    $user = Invoke-Json -Method POST -Url "$BaseUrl/api/auth/register" -Body $registerBody -ExpectedStatus @(201)
    if ($null -eq $user.id) {
        Fail "Registration succeeded but response has no user id"
        exit 1
    }
    $userId = $user.id
    Pass "Registration created user $userId"
    Info "Test email: $email"
}
catch {
    Fail "Registration failed: $($_.Exception.Message)"
    exit 1
}

# Duplicate registration must NOT create another account.
Assert-HttpFailure "Duplicate registration rejected" {
    Invoke-Json -Method POST -Url "$BaseUrl/api/auth/register" -Body $registerBody -ExpectedStatus @(201)
} @(400,409,422) | Out-Null

# Login verifies the account can actually be used.
$loginBody = @{
    email = $email
    password = $password
}

try {
    $login = Invoke-Json -Method POST -Url "$BaseUrl/api/auth/login" -Body $loginBody -ExpectedStatus @(200)

    if ([string]::IsNullOrWhiteSpace($login.accessToken)) {
        Fail "Login succeeded but accessToken is missing"
        exit 1
    }

    $accessToken = $login.accessToken
    Pass "Login returned an access token"
}
catch {
    Fail "Login failed: $($_.Exception.Message)"
    exit 1
}

# /me must accept the access token.
try {
    $me = Invoke-Json GET "$BaseUrl/api/auth/me" $null @{
        Authorization = "Bearer $accessToken"
    } @(200)

    if ("$($me.id)" -ne "$userId") {
        Fail "/api/auth/me returned a different user id"
    } else {
        Pass "/api/auth/me authenticated the registered user"
    }
}
catch {
    Fail "/api/auth/me failed: $($_.Exception.Message)"
}

# Invalid token should be rejected.
Assert-HttpFailure "Invalid access token rejected" {
    Invoke-Json GET "$BaseUrl/api/auth/me" $null @{
        Authorization = "Bearer definitely-invalid-token"
    } @(200)
} @(401,403) | Out-Null

# ------------------------------------------------------------
# 2. Event / seat inventory
# ------------------------------------------------------------
Write-Host ""
Write-Host "[2] Event and seat inventory" -ForegroundColor Cyan

try {
    $seats = Invoke-Json GET "$BaseUrl/api/events/$EventId/seats" $null @{} @(200)

    if ($null -eq $seats) {
        Fail "Seat endpoint returned no body"
        exit 1
    }

    $seatArray = @($seats)

    if ($seatArray.Count -eq 0) {
        Fail "Event exists but contains zero seats"
        exit 1
    }

    Pass "Event returned $($seatArray.Count) seat(s)"

    $availableSeats = @($seatArray | Where-Object { "$($_.status)" -eq "AVAILABLE" })

    if ($availableSeats.Count -eq 0) {
        Fail "Event has no AVAILABLE seats"
        Write-Host "Choose another event or reseed inventory." -ForegroundColor Yellow
        exit 1
    }

    $seat = $availableSeats[0]

    if ([string]::IsNullOrWhiteSpace("$($seat.id)")) {
        Fail "Available seat has no id"
        exit 1
    }

    Pass "Selected AVAILABLE seat $($seat.seatLabel) / $($seat.id)"
}
catch {
    Fail "Seat inventory endpoint failed: $($_.Exception.Message)"
    exit 1
}

# Invalid event should fail instead of returning a valid seat list.
$fakeEvent = [guid]::NewGuid().ToString()
Assert-HttpFailure "Unknown event rejected" {
    Invoke-Json GET "$BaseUrl/api/events/$fakeEvent/seats" $null @{} @(200)
} @(400,404) | Out-Null

# ------------------------------------------------------------
# 3. Waiting room
# ------------------------------------------------------------
Write-Host ""
Write-Host "[3] Waiting room" -ForegroundColor Cyan

try {
    $joinBody = @{
        eventId = $EventId
        userId = $userId
    }

    $join = Invoke-Json -Method POST -Url "$BaseUrl/api/waiting-room/join" -Body $joinBody -ExpectedStatus @(202)

    Pass "User successfully joined waiting room"
}
catch {
    Fail "Waiting-room join failed: $($_.Exception.Message)"
    exit 1
}

# Poll admission status.
$admission = $null
$pollCount = [Math]::Ceiling($AdmissionTimeoutSeconds / 2)

for ($i = 0; $i -lt $pollCount; $i++) {
    Start-Sleep -Seconds 2

    try {
        $admission = Invoke-Json GET "$BaseUrl/api/waiting-room/status?eventId=$EventId&userId=$userId" $null @{} @(200)
        if ($admission.admitted -eq $true) {
            break
        }
    }
    catch {
        Fail "Waiting-room status request failed: $($_.Exception.Message)"
        break
    }
}

if ($null -eq $admission -or $admission.admitted -ne $true) {
    Fail "User was not admitted within $AdmissionTimeoutSeconds seconds"
    exit 1
}

if ([string]::IsNullOrWhiteSpace("$($admission.admissionToken)")) {
    Fail "Waiting room says admitted but did not return admissionToken"
    exit 1
}

Pass "User admitted with an admission token"

# An unknown user should not magically become admitted.
$fakeUser = [guid]::NewGuid().ToString()
try {
    $fakeStatus = Invoke-Json GET "$BaseUrl/api/waiting-room/status?eventId=$EventId&userId=$fakeUser" $null @{} @(200)
    if ($fakeStatus.admitted -eq $true) {
        Fail "Unknown user was reported as admitted"
    } else {
        Pass "Unknown user is not admitted"
    }
}
catch {
    # Depending on implementation, unknown user may be rejected.
    $code = Get-StatusCode $_
    if ($code -in @(400,404)) {
        Pass "Unknown waiting-room user rejected with HTTP $code"
    } else {
        Fail "Unexpected response for unknown waiting-room user: HTTP $code"
    }
}

# ------------------------------------------------------------
# 4. Seat hold security
# ------------------------------------------------------------
Write-Host ""
Write-Host "[4] Seat holding" -ForegroundColor Cyan

# No token must never be accepted.
Assert-HttpFailure "Seat hold without admission token rejected" {
    Invoke-Json POST "$BaseUrl/api/seats/$($seat.id)/hold" $null @{} @(201)
} @(400,401,403,404) | Out-Null

# Wrong token must never be accepted.
Assert-HttpFailure "Seat hold with invalid admission token rejected" {
    Invoke-Json POST "$BaseUrl/api/seats/$($seat.id)/hold" $null @{
        "X-Admission-Token" = "not-a-real-admission-token"
    } @(201)
} @(400,401,403,404) | Out-Null

# Correct token should hold the seat.
try {
    $hold = Invoke-Json POST "$BaseUrl/api/seats/$($seat.id)/hold" $null @{
        "X-Admission-Token" = "$($admission.admissionToken)"
    } @(201)

    if ([string]::IsNullOrWhiteSpace("$($hold.holdId)")) {
        Fail "Seat hold succeeded but holdId is missing"
        exit 1
    }

    $holdId = $hold.holdId
    Pass "Seat held successfully. holdId=$holdId"
}
catch {
    Fail "Seat hold failed: $($_.Exception.Message)"
    exit 1
}

# Read seat map again. It should no longer be AVAILABLE.
try {
    $seatsAfterHold = Invoke-Json GET "$BaseUrl/api/events/$EventId/seats" $null @{} @(200)
    $seatAfterHold = @($seatsAfterHold | Where-Object { "$($_.id)" -eq "$($seat.id)" })[0]

    if ($null -eq $seatAfterHold) {
        Fail "Held seat disappeared from seat map"
    }
    elseif ("$($seatAfterHold.status)" -eq "AVAILABLE") {
        Fail "Seat hold returned success but seat is still AVAILABLE"
    }
    else {
        Pass "Seat state changed from AVAILABLE to $($seatAfterHold.status)"
    }
}
catch {
    Fail "Could not verify seat state after hold: $($_.Exception.Message)"
}

# Repeating the hold on the same seat should not create another valid hold.
Assert-HttpFailure "Already-held seat cannot be held again" {
    Invoke-Json POST "$BaseUrl/api/seats/$($seat.id)/hold" $null @{
        "X-Admission-Token" = "$($admission.admissionToken)"
    } @(201)
} @(400,409,422) | Out-Null

# ------------------------------------------------------------
# 5. Order creation
# ------------------------------------------------------------
Write-Host ""
Write-Host "[5] Order creation" -ForegroundColor Cyan

$idempotencyKey = [guid]::NewGuid().ToString()

$orderBody = @{
    idempotencyKey = $idempotencyKey
    userId = $userId
    eventId = $EventId
    seatId = $seat.id
    holdId = $holdId
    amountCents = 5000
}

try {
    $order = Invoke-Json -Method POST -Url "$BaseUrl/api/orders" -Body $orderBody -ExpectedStatus @(201)

    if ([string]::IsNullOrWhiteSpace("$($order.id)")) {
        Fail "Order creation succeeded but order id is missing"
        exit 1
    }

    $orderId = $order.id
    $initialStatus = "$($order.status)"
    Pass "Order created: $orderId (status=$initialStatus)"
}
catch {
    Fail "Order creation failed: $($_.Exception.Message)"
    exit 1
}

# Verify the order can be fetched independently.
try {
    $fetchedOrder = Invoke-Json GET "$BaseUrl/api/orders/$orderId" $null @{} @(200)

    if ("$($fetchedOrder.id)" -ne "$orderId") {
        Fail "GET order returned the wrong order id"
    } else {
        Pass "GET /api/orders/{orderId} returned the created order"
    }
}
catch {
    Fail "Could not retrieve created order: $($_.Exception.Message)"
}

# ------------------------------------------------------------
# 6. Idempotency
# ------------------------------------------------------------
Write-Host ""
Write-Host "[6] Order idempotency" -ForegroundColor Cyan

# Repeating the exact same order request with the same idempotency key
# should not create a second independent order.
try {
    $sameOrder = Invoke-Json -Method POST -Url "$BaseUrl/api/orders" -Body $orderBody -ExpectedStatus @(201,200,202)

    if ("$($sameOrder.id)" -eq "$orderId") {
        Pass "Repeated idempotent request returned the same order"
    }
    else {
        Fail "Repeated idempotent request returned a different order id: $($sameOrder.id)"
    }
}
catch {
    # Some implementations return 409 for an already-used idempotency key.
    $code = Get-StatusCode $_
    if ($code -eq 409) {
        Pass "Repeated idempotent request was rejected with HTTP 409"
    } else {
        Fail "Unexpected idempotency behavior: HTTP $code"
    }
}

# ------------------------------------------------------------
# 7. Payment / final state
# ------------------------------------------------------------
Write-Host ""
Write-Host "[7] Payment and final order state" -ForegroundColor Cyan

$finalOrder = $null
$paymentPolls = [Math]::Ceiling($PaymentTimeoutSeconds / 2)

for ($i = 0; $i -lt $paymentPolls; $i++) {
    Start-Sleep -Seconds 2

    try {
        $finalOrder = Invoke-Json GET "$BaseUrl/api/orders/$orderId" $null @{} @(200)

        $status = "$($finalOrder.status)"

        # We intentionally do not assume payment always succeeds.
        # A simulated payment service may produce either outcome.
        if ($status -in @("CONFIRMED","COMPENSATED")) {
            break
        }
    }
    catch {
        Fail "Could not poll order status: $($_.Exception.Message)"
        break
    }
}

if ($null -eq $finalOrder) {
    Fail "No final order response"
    exit 1
}

$finalStatus = "$($finalOrder.status)"
Info "Final order status: $finalStatus"

if ($finalStatus -in @("CONFIRMED","COMPENSATED")) {
    Pass "Order reached a terminal payment state: $finalStatus"
}
else {
    Fail "Order did not reach CONFIRMED or COMPENSATED within $PaymentTimeoutSeconds seconds"
}

# ------------------------------------------------------------
# 8. Seat/order consistency
# ------------------------------------------------------------
Write-Host ""
Write-Host "[8] Seat/order consistency" -ForegroundColor Cyan

Start-Sleep -Seconds 2

try {
    $finalSeats = Invoke-Json GET "$BaseUrl/api/events/$EventId/seats" $null @{} @(200)
    $finalSeat = @($finalSeats | Where-Object { "$($_.id)" -eq "$($seat.id)" })[0]

    if ($null -eq $finalSeat) {
        Fail "Purchased seat disappeared from inventory"
    }
    else {
        $seatStatus = "$($finalSeat.status)"
        Info "Final seat status: $seatStatus"

        if ($finalStatus -eq "CONFIRMED" -and $seatStatus -eq "SOLD") {
            Pass "CONFIRMED order is backed by a SOLD seat"
        }
        elseif ($finalStatus -eq "COMPENSATED" -and $seatStatus -eq "AVAILABLE") {
            Pass "COMPENSATED order released the seat back to AVAILABLE"
        }
        elseif ($finalStatus -eq "CONFIRMED" -and $seatStatus -ne "SOLD") {
            Fail "Order is CONFIRMED but seat is $seatStatus instead of SOLD"
        }
        elseif ($finalStatus -eq "COMPENSATED" -and $seatStatus -ne "AVAILABLE") {
            Fail "Order is COMPENSATED but seat is $seatStatus instead of AVAILABLE"
        }
        else {
            Fail "Order/seat reached an unexpected combination: order=$finalStatus, seat=$seatStatus"
        }
    }
}
catch {
    Fail "Could not verify final seat state: $($_.Exception.Message)"
}

# ------------------------------------------------------------
# 9. Docker/Kafka/notification evidence
# ------------------------------------------------------------
Write-Host ""
Write-Host "[9] Container status and notification evidence" -ForegroundColor Cyan

try {
    $composePs = docker compose ps --format json 2>&1
    if ($LASTEXITCODE -eq 0) {
        Pass "docker compose is responding"

        $bad = @()
        foreach ($line in @($composePs)) {
            if ([string]::IsNullOrWhiteSpace($line)) { continue }
            try {
                $container = $line | ConvertFrom-Json
                if ("$($container.State)" -notin @("running","Up")) {
                    $bad += "$($container.Name): $($container.State)"
                }
            } catch {}
        }

        if ($bad.Count -eq 0) {
            Pass "Compose reports running containers"
        } else {
            Fail "Some containers are not running: $($bad -join '; ')"
        }
    }
    else {
        Fail "docker compose ps failed"
    }
}
catch {
    Fail "Could not run docker compose ps: $($_.Exception.Message)"
}

try {
    $notificationLogs = docker compose logs --tail 30 notification-service 2>&1
    if ($LASTEXITCODE -eq 0) {
        if ("$notificationLogs" -match "ERROR|Exception|Failed") {
            Fail "Notification service logs contain ERROR/Exception/Failed"
            Write-Host "$notificationLogs" -ForegroundColor DarkYellow
        } else {
            Pass "No obvious ERROR/Exception/Failed text in notification-service logs"
        }
    } else {
        Skip "Could not read notification-service logs"
    }
}
catch {
    Skip "Could not read notification-service logs"
}

# ------------------------------------------------------------
# Summary
# ------------------------------------------------------------
Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host " Test Summary" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "Passed : $script:Passed" -ForegroundColor Green
Write-Host "Failed : $script:Failed" -ForegroundColor $(if ($script:Failed -gt 0) { "Red" } else { "Green" })
Write-Host "Skipped: $script:Skipped" -ForegroundColor Yellow
Write-Host ""

if ($script:Failed -eq 0) {
    Write-Host "OVERALL RESULT: PASS" -ForegroundColor Green
    Write-Host "The tested EncoreDrop flow is working according to the assertions in this script." -ForegroundColor Green
    exit 0
}
else {
    Write-Host "OVERALL RESULT: FAIL" -ForegroundColor Red
    Write-Host "One or more important checks failed. Review the FAIL lines above." -ForegroundColor Red
    exit 1
}

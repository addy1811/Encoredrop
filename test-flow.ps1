# EncoreDrop end-to-end test: register -> queue -> hold seat -> order -> payment
# Run from anywhere:  powershell -ExecutionPolicy Bypass -File .\test-flow.ps1

$b    = 'http://localhost:8080'
$eid  = '6d0a887a-dfa4-45c7-a0e2-aae1c1509aed'
$json = 'application/json'

try {
    # 1. Register a new user
    $email = "user$(Get-Random)@example.com"
    $body  = @{ email = $email; password = 'Password123'; fullName = 'Test User' } | ConvertTo-Json
    $u     = Invoke-RestMethod -Method Post "$b/api/auth/register" -ContentType $json -Body $body
    $uid   = $u.id
    Write-Host "1. Registered user $uid"

    # 2. Pick an available seat
    $available = Invoke-RestMethod "$b/api/events/$eid/seats" | Where-Object { $_.status -eq 'AVAILABLE' }
    if (-not $available) { throw 'No AVAILABLE seats left. Seed a new event.' }
    $seat = @($available)[0]
    Write-Host "2. Seat $($seat.seatLabel) ($($seat.id))"

    # 3. Join the waiting room and wait for admission (up to 30 s)
    $body = @{ eventId = $eid; userId = $uid } | ConvertTo-Json
    Invoke-RestMethod -Method Post "$b/api/waiting-room/join" -ContentType $json -Body $body | Out-Null
    $s = $null
    for ($i = 0; $i -lt 15; $i++) {
        Start-Sleep 2
        $s = Invoke-RestMethod "$b/api/waiting-room/status?eventId=$eid&userId=$uid"
        if ($s.admitted) { break }
    }
    if (-not $s.admitted) { throw 'Not admitted after 30 s (waiting-room fix not working?)' }
    Write-Host "3. Admitted. Token valid for $($s.tokenExpiresInSeconds) s (expect about 100-120)"

    # 4. Hold the seat
    $h = Invoke-RestMethod -Method Post "$b/api/seats/$($seat.id)/hold" -Headers @{ 'X-Admission-Token' = $s.admissionToken }
    Write-Host "4. Seat held. holdId $($h.holdId)"

    # 5. Create the order
    $body = @{
        idempotencyKey = [guid]::NewGuid().ToString()
        userId         = $uid
        eventId        = $eid
        seatId         = $seat.id
        holdId         = $h.holdId
        amountCents    = 5000
    } | ConvertTo-Json
    $o = Invoke-RestMethod -Method Post "$b/api/orders" -ContentType $json -Body $body
    $orderId = $o.id
    Write-Host "5. Order $orderId created (status $($o.status))"

    # 6. Wait for payment result (up to 20 s)
    for ($i = 0; $i -lt 10; $i++) {
        Start-Sleep 2
        $o = Invoke-RestMethod "$b/api/orders/$orderId"
        if ($o.status -in 'CONFIRMED', 'COMPENSATED') { break }
    }
    Write-Host "6. Final order status: $($o.status)"

    # 7. Check the seat
    Start-Sleep 2
    $seatNow = Invoke-RestMethod "$b/api/events/$eid/seats" | Where-Object { $_.id -eq $seat.id }
    Write-Host "7. Seat status: $($seatNow.status)"

    # Result
    if ($o.status -eq 'CONFIRMED' -and $seatNow.status -eq 'SOLD') {
        Write-Host "`nPASS: payment succeeded, seat is SOLD" -ForegroundColor Green
    } elseif ($o.status -eq 'COMPENSATED' -and $seatNow.status -eq 'AVAILABLE') {
        Write-Host "`nPASS: payment failed (simulated 10%), seat released" -ForegroundColor Yellow
    } else {
        Write-Host "`nFAIL: order=$($o.status), seat=$($seatNow.status)" -ForegroundColor Red
    }
    Write-Host "`nNotification log:"
    docker compose logs --tail 3 notification-service
}
catch {
    Write-Host "`nFAILED: $($_.Exception.Message)" -ForegroundColor Red
    if ($_.ErrorDetails) { Write-Host $_.ErrorDetails.Message }
}

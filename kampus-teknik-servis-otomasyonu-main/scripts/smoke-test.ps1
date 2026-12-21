param([int]$Port = 8080)
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$base = "http://127.0.0.1:$Port"
$ok = $true
function Check($name, $cond, $detail = "") {
    if ($cond) { Write-Host "[PASS] $name $detail" -ForegroundColor Green }
    else { Write-Host "[FAIL] $name $detail" -ForegroundColor Red; $script:ok = $false }
}
function PostJson($url, $obj, $method = "Post") {
    $json = if ($obj) { $obj | ConvertTo-Json -Compress } else { "{}" }
    Invoke-RestMethod -Uri $url -Method $method -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($json))
}

# Senaryo 1: GET uçları
$t = Invoke-RestMethod "$base/api/tickets"
$a = Invoke-RestMethod "$base/api/assets"
$p = Invoke-RestMethod "$base/api/parts"
Check "GET /api/tickets" ($t.tickets.Count -ge 2 -and $t.technicians.Count -eq 2) "tickets=$($t.tickets.Count) techs=$($t.technicians.Count)"
Check "GET /api/assets" ($a.assets.Count -eq 4) "assets=$($a.assets.Count)"
Check "GET /api/parts" ($p.parts.Count -eq 5) "parts=$($p.parts.Count)"
foreach ($u in "/", "/dashboard", "/device/PRJ-B204", "/js/mobile.js", "/js/dashboard.js", "/css/mobile.css", "/css/dashboard.css", "/api/qr", "/api/assets/PRJ-B204/qr") {
    $r = Invoke-WebRequest "$base$u" -UseBasicParsing
    Check "GET $u" ($r.StatusCode -eq 200)
}

# Senaryo 2: kronik cihaza arıza
$chronic = $a.assets | Where-Object { $_.chronicFaulty } | Select-Object -First 1
Check "Kronik cihaz var" ($null -ne $chronic) $chronic.assetCode
$n = PostJson "$base/api/tickets" @{ ticketType="SOFTWARE"; requesterName="Test Öğrenci"; locationOrDevice="Test Konum"; description="Test arıza"; difficultyLevel=3; assetCode=$chronic.assetCode; operatingSystem="Windows 11"; remoteAccessAllowed=$true }
Check "POST /api/tickets (kronik)" ($n.ticket.chronicAssetBonus -eq $true -and $n.ticket.priorityScore -eq 69 -and $n.ticket.assignedTechnicianId -gt 0) "code=$($n.ticket.ticketCode) prio=$($n.ticket.priorityScore) tech=$($n.ticket.assignedTechnicianName)"
$chk = Invoke-RestMethod "$base/api/tickets/$($n.ticket.ticketCode)"
Check "DB'den okunuyor" ($chk.ticket.id -eq $n.ticket.id -and $chk.logs.Count -ge 3) "logs=$($chk.logs.Count)"
$aAfter = (Invoke-RestMethod "$base/api/assets/$($chronic.assetCode)").asset
Check "Cihaz arıza sayısı arttı" ($aAfter.faultCount -eq $chronic.faultCount + 1) "$($chronic.faultCount) -> $($aAfter.faultCount)"

# Senaryo 3: parça / stok / onay (Junior'a atanmış talep: yazılım zorluk 3)
$id = $n.ticket.id
$cheap = $p.parts | Where-Object { $_.unitPrice -lt 1000 } | Select-Object -First 1
$exp = $p.parts | Where-Object { $_.unitPrice -ge 1000 } | Select-Object -First 1
$r1 = PostJson "$base/api/tickets/$id/part" @{ partId = $cheap.id }
$p1 = (Invoke-RestMethod "$base/api/parts").parts | Where-Object { $_.id -eq $cheap.id }
Check "Ucuz parça: otomatik onay + stok düştü" ($r1.ticket.approvalStatus -eq "APPROVED" -and $p1.stockQuantity -eq $cheap.stockQuantity - 1) "stok $($cheap.stockQuantity)->$($p1.stockQuantity)"
$r2 = PostJson "$base/api/tickets/$id/part" @{ partId = $exp.id }
$p2 = (Invoke-RestMethod "$base/api/parts").parts | Where-Object { $_.id -eq $exp.id }
Check "Pahalı parça: PENDING_APPROVAL, stok sabit" ($r2.ticket.approvalStatus -eq "PENDING_APPROVAL" -and $p2.stockQuantity -eq $exp.stockQuantity) "stok $($p2.stockQuantity)"
$r3 = PostJson "$base/api/tickets/$id/approve" $null
$p3 = (Invoke-RestMethod "$base/api/parts").parts | Where-Object { $_.id -eq $exp.id }
Check "Senior onayı: APPROVED + stok düştü" ($r3.ticket.approvalStatus -eq "APPROVED" -and $p3.stockQuantity -eq $exp.stockQuantity - 1) "stok $($exp.stockQuantity)->$($p3.stockQuantity)"

# Senaryo 4: SLA, RESOLVED, puanlama
$s = PostJson "$base/api/tickets/$id/expire-sla" $null
Check "SLA test butonu" ($s.ticket.slaBreached -eq $true)
$null = PostJson "$base/api/tickets/$id/status" @{ status="IN_PROGRESS" } "Patch"
$res = PostJson "$base/api/tickets/$id/status" @{ status="RESOLVED" } "Patch"
Check "PATCH status RESOLVED" ($res.ticket.status -eq "RESOLVED")
$rate = PostJson "$base/api/tickets/$id/rate" @{ rating=4; comment="İyi iş" }
$techs = (Invoke-RestMethod "$base/api/tickets").technicians
$tech = $techs | Where-Object { $_.id -eq $n.ticket.assignedTechnicianId }
Check "POST rate + teknisyen ortalaması" ($rate.ticket.rating -eq 4 -and $tech.ratingCount -ge 1 -and $tech.averageRating -gt 0) "avg=$($tech.averageRating) n=$($tech.ratingCount)"
try { PostJson "$base/api/tickets/$id/rate" @{ rating=9 } | Out-Null; Check "Geçersiz puan reddedilir" $false } catch { Check "Geçersiz puan reddedilir (400)" ($_.Exception.Response.StatusCode.value__ -eq 400) }

# SSE
$req = [Net.HttpWebRequest]::Create("$base/api/stream"); $req.Timeout = 4000
$resp = $req.GetResponse(); $rd = New-Object IO.StreamReader($resp.GetResponseStream())
$l = $rd.ReadLine(); $resp.Close()
Check "GET /api/stream SSE" ($l -eq "event: connected") $l

$logs = (Invoke-RestMethod "$base/api/logs").logs
Check "ticket_logs SQL" ($logs.Count -ge 10) "logs=$($logs.Count)"
if ($ok) { Write-Host "`nTUM TESTLER BASARILI" -ForegroundColor Green; exit 0 } else { Write-Host "`nBAZI TESTLER BASARISIZ" -ForegroundColor Red; exit 1 }

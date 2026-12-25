$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$proj = Split-Path -Parent $MyInvocation.MyCommand.Path

if (Test-Path "$proj\keystore.properties") {
    Write-Host "Đã có khóa phát hành (keystore.properties). Không tạo lại để tránh ghi đè khóa cũ." -ForegroundColor Yellow
    exit 0
}
$keytool = $null
if (Test-Path "C:\hachihi-build\jdk\bin\keytool.exe") { $keytool = "C:\hachihi-build\jdk\bin\keytool.exe" }
elseif ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\keytool.exe")) { $keytool = "$env:JAVA_HOME\bin\keytool.exe" }
else { $c = Get-Command keytool -ErrorAction SilentlyContinue; if ($c) { $keytool = $c.Source } }
if (-not $keytool) { throw "Không tìm thấy keytool. Hãy chạy build.bat một lần để tự tải JDK." }

Write-Host "=== TẠO KHÓA KÝ PHÁT HÀNH (chỉ làm 1 lần) ===" -ForegroundColor Cyan
$name = (Read-Host "Tên bạn hoặc công ty (dùng trong chứng chỉ)") -replace '[,=\\"]', ''
if ([string]::IsNullOrWhiteSpace($name)) { $name = "Developer" }

function Read-Plain($prompt) {
    $s = Read-Host $prompt -AsSecureString
    $b = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($s)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringAuto($b) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($b) }
}
while ($true) {
    $pw = Read-Plain "Đặt mật khẩu khóa (>= 8 ký tự, chỉ chữ, số và _ - . @)"
    if ($pw -notmatch '^[A-Za-z0-9_@.\-]{8,}$') { Write-Host "Mật khẩu chưa hợp lệ, thử lại." -ForegroundColor Yellow; continue }
    $pw2 = Read-Plain "Nhập lại mật khẩu"
    if ($pw -ne $pw2) { Write-Host "Hai lần nhập không khớp, thử lại." -ForegroundColor Yellow; continue }
    break
}
& $keytool -genkeypair -keystore "$proj\release.jks" -alias upload -keyalg RSA -keysize 2048 -validity 10000 -storepass $pw -keypass $pw -dname "CN=$name"
if ($LASTEXITCODE -ne 0 -or -not (Test-Path "$proj\release.jks")) { throw "Tạo khóa thất bại." }

$props = "storeFile=release.jks`r`nstorePassword=$pw`r`nkeyAlias=upload`r`nkeyPassword=$pw`r`n"
[IO.File]::WriteAllText("$proj\keystore.properties", $props, (New-Object System.Text.UTF8Encoding($false)))

Write-Host "`nĐã tạo: release.jks và keystore.properties" -ForegroundColor Green
Write-Host "QUAN TRỌNG: sao lưu 2 file này ra nơi an toàn (USB, ổ đám mây riêng tư) và ghi nhớ mật khẩu." -ForegroundColor Yellow
Write-Host "Mất khóa = không cập nhật được app cũ (trừ khi bật Play App Signing trên Google Play). Không gửi 2 file này cho ai, không đưa lên GitHub."

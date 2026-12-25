param(
    [string]$AppName, [string]$Brand, [string]$Domain, [string]$ApplicationId,
    [string]$Email, [string]$UpdateUrl, [string]$PrivacyUrl, [string]$Logo
)
$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$proj = Split-Path -Parent $MyInvocation.MyCommand.Path
Write-Host "=== ĐỔI THƯƠNG HIỆU & CẤU HÌNH PHÁT HÀNH ===" -ForegroundColor Cyan
Write-Host "Nhấn Enter để giữ giá trị trong [ ]. Có thể chạy lại nhiều lần.`n"

function Ask($label, $current, $value) {
    if ($value) { return $value }
    $v = Read-Host "$label [$current]"
    if ([string]::IsNullOrWhiteSpace($v)) { return $current }
    return $v.Trim()
}
$AppName       = Ask "Tên ứng dụng hiển thị (vd: Smart Remote Pro)" "HACHIHI Remote" $AppName
$Brand         = Ask "Tên thương hiệu ngắn (hiện trên thanh tiêu đề)" "HACHIHI" $Brand
$Domain        = Ask "Tên miền / website hiện trên remote" "hachihi.vn" $Domain
$ApplicationId = Ask "Mã ứng dụng (applicationId, chữ thường, vd: com.congty.smartremote)" "com.aistudio.smartremote.hchvnm" $ApplicationId
$Email         = Ask "Email hỗ trợ khách hàng" "support@example.com" $Email
$UpdateUrl     = Ask "Link https tới update.json (để trống nếu chưa có)" "" $UpdateUrl
$PrivacyUrl    = Ask "Link https trang Chính sách quyền riêng tư (để trống nếu chưa có)" "" $PrivacyUrl

if ($AppName -match '[\$"\\]' -or $Brand -match '[\$"\\]' -or $Domain -match '[\$"\\]') { throw 'Tên không được chứa các ký tự $ " \' }
if ($ApplicationId -notmatch '^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$') { throw "applicationId không hợp lệ. Ví dụ đúng: com.congty.smartremote" }
if ($Email -notmatch '^[^@\s"\\\$]+@[^@\s"\\\$]+\.[^@\s"\\\$]+$') { throw "Email không hợp lệ." }
foreach ($u in @($UpdateUrl, $PrivacyUrl)) { if ($u -and ($u -notmatch '^https://[^\s"\\\$]+$')) { throw "Link phải bắt đầu bằng https:// : $u" } }

$utf8 = New-Object System.Text.UTF8Encoding($false)
$script:changed = 0
function Rewrite($path, [scriptblock]$transform) {
    $t = [IO.File]::ReadAllText($path, [Text.Encoding]::UTF8)
    $n = & $transform $t
    if ($n -ne $t) { [IO.File]::WriteAllText($path, $n, $utf8); $script:changed++ }
}
$fileName = $AppName -replace '\s+', '-'

# 1) Chuỗi thương hiệu trong code và tài nguyên
$files = @(Get-ChildItem "$proj/app/src" -Recurse -Include *.kt, *.xml | ForEach-Object { $_.FullName })
foreach ($f in $files) {
    Rewrite $f {
        param($t)
        $t.Replace("HACHIHI-Remote", $fileName).Replace("HACHIHI Remote", $AppName).Replace("HACHIHI", $Brand).Replace("hachihi.vn", $Domain)
    }
}

# 2) Hằng số cấu hình trong Strings.kt
$strings = "$proj/app/src/main/java/com/hachihi/remote/data/Strings.kt"
Rewrite $strings {
    param($t)
    $t = $t -replace '(const val SUPPORT_EMAIL = ")[^"]*(")', ('${1}' + $Email + '${2}')
    $t = $t -replace '(const val UPDATE_JSON_URL = ")[^"]*(")', ('${1}' + $UpdateUrl + '${2}')
    $t = $t -replace '(const val PRIVACY_URL = ")[^"]*(")', ('${1}' + $PrivacyUrl + '${2}')
    $t
}

# 3) applicationId
Rewrite "$proj/app/build.gradle.kts" {
    param($t)
    $t -replace 'applicationId = "[^"]*"', ('applicationId = "' + $ApplicationId + '"')
}

# 4) Điền thông tin vào tài liệu đăng cửa hàng
$today = (Get-Date).ToString("dd/MM/yyyy")
foreach ($d in @(Get-ChildItem "$proj/publish" -Filter *.md -ErrorAction SilentlyContinue)) {
    Rewrite $d.FullName {
        param($t)
        $t.Replace("{{APP_NAME}}", $AppName).Replace("{{EMAIL}}", $Email).Replace("{{DATE}}", $today).Replace("{{APPLICATION_ID}}", $ApplicationId)
    }
}

# 5) Logo và icon (tùy chọn): -Logo C:\duong\dan\logo.png (vuông, tối thiểu 512x512)
if ($Logo) {
    try {
        Add-Type -AssemblyName System.Drawing
        $img = [System.Drawing.Image]::FromFile((Resolve-Path $Logo).Path)
        if ($img.Width -lt 512 -or $img.Height -lt 512) { Write-Host "Cảnh báo: logo nên từ 512x512 trở lên." -ForegroundColor Yellow }
        function New-Icon($image, [int]$size, [string]$path, [double]$scale, [bool]$circle) {
            $bmp = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
            $g = [System.Drawing.Graphics]::FromImage($bmp)
            $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
            $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
            $g.Clear([System.Drawing.Color]::Transparent)
            if ($circle) {
                $gp = New-Object System.Drawing.Drawing2D.GraphicsPath
                $gp.AddEllipse(0, 0, $size, $size)
                $g.SetClip($gp)
            }
            $d = [int]($size * $scale); $o = [int](($size - $d) / 2)
            $g.DrawImage($image, $o, $o, $d, $d)
            $g.Dispose()
            $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
            $bmp.Dispose()
        }
        $res = "$proj/app/src/main/res"
        $dens = @{ "mdpi" = 48; "hdpi" = 72; "xhdpi" = 96; "xxhdpi" = 144; "xxxhdpi" = 192 }
        foreach ($k in $dens.Keys) {
            New-Icon $img $dens[$k] "$res/mipmap-$k/ic_launcher.png" 1.0 $false
            New-Icon $img $dens[$k] "$res/mipmap-$k/ic_launcher_round.png" 1.0 $true
        }
        New-Icon $img 192 "$res/drawable/hachihi_logo.png" 1.0 $false
        Remove-Item "$res/drawable/ic_launcher_foreground.xml" -ErrorAction SilentlyContinue
        New-Icon $img 432 "$res/drawable/ic_launcher_foreground.png" 0.6 $false
        New-Item -ItemType Directory -Force "$proj/publish" | Out-Null
        New-Icon $img 512 "$proj/publish/play-icon-512.png" 1.0 $false
        $img.Dispose()
        Write-Host "Đã tạo icon launcher, logo trong app và publish\play-icon-512.png" -ForegroundColor Green
    } catch {
        Write-Host "Không tạo được icon tự động: $($_.Exception.Message). Dùng Android Studio: chuột phải res > New > Image Asset." -ForegroundColor Yellow
    }
}

Write-Host "`nXONG: đã cập nhật $($script:changed) file." -ForegroundColor Green
Write-Host "Bước tiếp theo: make-keystore.bat (tạo khóa ký, chỉ làm 1 lần) rồi build-release.bat"

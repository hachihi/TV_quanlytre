param([switch]$Release)
$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$proj  = Split-Path -Parent $MyInvocation.MyCommand.Path
$tools = "C:\hachihi-build"
$jdkDir = "$tools\jdk"
$sdkDir = "$tools\android-sdk"
New-Item -ItemType Directory -Force $tools | Out-Null

# 1) JDK 21 (chỉ tải lần đầu)
if (-not (Test-Path "$jdkDir\bin\java.exe")) {
    Write-Host ">> Tải JDK 21..."
    Invoke-WebRequest "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse" -OutFile "$tools\jdk.zip"
    Expand-Archive "$tools\jdk.zip" "$tools\jdk_tmp" -Force
    Move-Item (Get-ChildItem "$tools\jdk_tmp" | Select-Object -First 1).FullName $jdkDir -Force
    Remove-Item "$tools\jdk_tmp","$tools\jdk.zip" -Recurse -Force
}
$env:JAVA_HOME = $jdkDir
$env:Path = "$jdkDir\bin;$env:Path"

# 2) Android SDK command-line tools (chỉ tải lần đầu)
$sdkmgr = "$sdkDir\cmdline-tools\latest\bin\sdkmanager.bat"
if (-not (Test-Path $sdkmgr)) {
    Write-Host ">> Tải Android SDK tools..."
    Invoke-WebRequest "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip" -OutFile "$tools\cmd.zip"
    Expand-Archive "$tools\cmd.zip" "$tools\cmd_tmp" -Force
    New-Item -ItemType Directory -Force "$sdkDir\cmdline-tools" | Out-Null
    Move-Item "$tools\cmd_tmp\cmdline-tools" "$sdkDir\cmdline-tools\latest" -Force
    Remove-Item "$tools\cmd_tmp","$tools\cmd.zip" -Recurse -Force
}
$env:ANDROID_HOME = $sdkDir
if (-not (Test-Path "$sdkDir\platforms\android-36")) {
    Write-Host ">> Cài Android platform 36 (vài phút)..."
    "y`ny`ny`ny`ny`ny`ny`ny`n" | & $sdkmgr --licenses | Out-Null
    & $sdkmgr "platforms;android-36" "platform-tools"
}
"sdk.dir=$($sdkDir -replace '\\','/')" | Set-Content "$proj\local.properties" -Encoding ASCII

# 3a) Bản phát hành (-Release): kiểm tra rồi tạo AAB + APK đã ký
if ($Release) {
    if (-not (Test-Path "$proj\keystore.properties")) { throw "Chưa có khóa phát hành. Hãy chạy make-keystore.bat trước." }
    $warn = @()
    if ((Get-Content "$proj\app\build.gradle.kts" -Raw) -match 'com\.aistudio\.smartremote\.hchvnm') { $warn += "Chưa đổi applicationId (chạy rebrand.bat). Đã dùng mã mặc định của bản mẫu, không đăng được lên Google Play." }
    $stringsKt = Get-Content "$proj\app\src\main\java\com\hachihi\remote\data\Strings.kt" -Raw
    if ($stringsKt -match 'support@example\.com') { $warn += "Chưa đổi email hỗ trợ (chạy rebrand.bat)." }
    if ($stringsKt -notmatch 'PRIVACY_URL = "https://') { $warn += "Chưa có link Chính sách quyền riêng tư (Google Play bắt buộc)." }
    if ($warn.Count -gt 0) {
        Write-Host "`nCẢNH BÁO TRƯỚC KHI PHÁT HÀNH:" -ForegroundColor Yellow
        $warn | ForEach-Object { Write-Host " - $_" -ForegroundColor Yellow }
        $go = Read-Host "Vẫn build bản phát hành? (y/n)"
        if ($go -ne "y") { Write-Host "Đã dừng. Hãy xử lý các cảnh báo rồi chạy lại."; return }
    }
    Write-Host ">> Build bản phát hành (AAB + APK đã ký)..."
    Set-Location $proj
    & "$proj\gradlew.bat" bundleRelease assembleRelease --stacktrace
    if ($LASTEXITCODE -ne 0) { throw "Build lỗi, xem thông báo đỏ phía trên." }
    $out = "$proj\release"
    New-Item -ItemType Directory -Force $out | Out-Null
    $aab = Get-ChildItem "$proj\app\build\outputs\bundle\release\*.aab" | Select-Object -First 1
    $apkR = Get-ChildItem "$proj\app\build\outputs\apk\release\*.apk" | Select-Object -First 1
    Copy-Item $aab.FullName "$out\app-release.aab" -Force
    Copy-Item $apkR.FullName "$out\app-release.apk" -Force
    Write-Host "`nXONG:" -ForegroundColor Green
    Write-Host " - Đăng Google Play (dùng file này): $out\app-release.aab"
    Write-Host " - Cài thử / phát trực tiếp:         $out\app-release.apk"
    Start-Process explorer.exe $out
    return
}

# 3) Build
Write-Host ">> Build APK..."
Set-Location $proj
& "$proj\gradlew.bat" assembleDebug --stacktrace
if ($LASTEXITCODE -ne 0) { throw "Build lỗi, xem thông báo đỏ phía trên." }

# 4) Lấy APK
$apk = Get-ChildItem "$proj\app\build\outputs\apk\debug\*.apk" | Select-Object -First 1
Copy-Item $apk.FullName "$proj\HachihiRemote.apk" -Force
Write-Host "`nXONG: $proj\HachihiRemote.apk"
# 5) Cài thẳng lên điện thoại nếu đang cắm USB (bật Gỡ lỗi USB) và báo nguyên nhân nếu thất bại
$adb = "$sdkDir\platform-tools\adb.exe"
$pkg = "com.aistudio.smartremote.hchvnm"
$reasons = @{
    "INSTALL_FAILED_UPDATE_INCOMPATIBLE"   = "Máy đang cài bản app ký bằng khóa khác. Cần gỡ app cũ rồi cài lại (mất thiết bị đã lưu)."
    "INSTALL_FAILED_VERSION_DOWNGRADE"     = "Máy đang có bản mới hơn. Hãy gỡ bản đó trước."
    "INSTALL_FAILED_OLDER_SDK"             = "Android của máy quá cũ. App cần Android 8.0 trở lên."
    "INSTALL_FAILED_INSUFFICIENT_STORAGE"  = "Máy hết dung lượng. Hãy giải phóng khoảng 100 MB."
    "INSTALL_FAILED_USER_RESTRICTED"       = "Máy chặn cài qua USB. Vào Tùy chọn nhà phát triển, bật 'Cài đặt qua USB' (Xiaomi/Oppo/Vivo) rồi bấm Cho phép trên máy."
    "INSTALL_FAILED_ABORTED"               = "Bạn hoặc máy đã hủy lúc cài. Thử lại và bấm Cho phép trên điện thoại."
    "INSTALL_FAILED_VERIFICATION_FAILURE"  = "Play Protect chặn. Chọn 'Vẫn cài đặt' hoặc tắt quét tạm thời."
    "INSTALL_FAILED_NO_MATCHING_ABIS"      = "Máy không hỗ trợ kiểu chip của bản này."
    "INSTALL_PARSE_FAILED_NOT_APK"         = "File APK hỏng hoặc không đúng. Hãy build lại."
    "INSTALL_PARSE_FAILED_NO_CERTIFICATES" = "APK chưa được ký. Hãy kiểm tra file debug.keystore."
}
function Get-InstallReason($text) {
    $code = [regex]::Match($text, "INSTALL_[A-Z_]+").Value
    if (-not $code) { return @("", "Không rõ nguyên nhân. Nội dung: $text") }
    if ($reasons.ContainsKey($code)) { return @($code, $reasons[$code]) }
    return @($code, "Lỗi cài đặt: $code")
}
if (Test-Path $adb) {
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $devices = @(& $adb devices 2>&1 | Where-Object { $_ -match "\sdevice$" })
    if ($devices.Count -gt 0) {
        Write-Host "`n>> Phát hiện điện thoại, đang cài..."
        $out = (& $adb install -r "$proj\HachihiRemote.apk" 2>&1 | Out-String)
        if ($out -match "Success") {
            Write-Host "CÀI THÀNH CÔNG." -ForegroundColor Green
        } else {
            $info = Get-InstallReason $out
            Write-Host "KHÔNG CÀI ĐƯỢC: $($info[1])" -ForegroundColor Red
            if ($info[0] -eq "INSTALL_FAILED_UPDATE_INCOMPATIBLE" -or $info[0] -eq "INSTALL_FAILED_VERSION_DOWNGRADE") {
                $ans = Read-Host "Gỡ app cũ rồi cài lại? Dữ liệu đã lưu trong app sẽ mất (y/n)"
                if ($ans -eq "y") {
                    & $adb uninstall $pkg 2>&1 | Out-Null
                    $out2 = (& $adb install "$proj\HachihiRemote.apk" 2>&1 | Out-String)
                    if ($out2 -match "Success") { Write-Host "CÀI THÀNH CÔNG." -ForegroundColor Green }
                    else { Write-Host "Vẫn lỗi: $((Get-InstallReason $out2)[1])" -ForegroundColor Red }
                }
            }
        }
    } else {
        Write-Host "`n(Không thấy điện thoại qua USB. Chép HachihiRemote.apk sang máy để cài thủ công.)"
    }
    $ErrorActionPreference = $prev
}

Start-Process explorer.exe $proj

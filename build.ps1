# ==========================================================
# Azani Billing Production WiX & MSI Auto-Clean Installer Script
# ==========================================================

$ErrorActionPreference = "Stop"
$ProjectPath = $PSScriptRoot
Set-Location $ProjectPath

Write-Host ">>> [0/7] Purging any existing AzaniBilling installations..." -ForegroundColor Yellow
# Automatically finds and uninstalls any previous version by Product Name to prevent error 1638
$installedApp = Get-WmiObject -Class Win32_Product | Where-Object { $_.Name -eq "Azani" }
if ($installedApp) {
    Write-Host "Found existing version. Uninstalling silently..." -ForegroundColor Cyan
    $installedApp.Uninstall() | Out-Null
    Start-Sleep -Seconds 3
} else {
    # Alternative registry check fallback for MSI packages
    $regPaths = @(
        "HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*",
        "HKLM:\Software\Wow6432Node\Microsoft\Windows\CurrentVersion\Uninstall\*"
    )
    foreach ($path in $regPaths) {
        Get-ItemProperty $path -ErrorAction SilentlyContinue | Where-Object { $_.DisplayName -eq "AzaniBilling" } | ForEach-Object {
            Write-Host "Found in registry. Removing..." -ForegroundColor Cyan
            Start-Process "msiexec.exe" -ArgumentList "/x $($_.PSChildName) /qn /norestart" -Wait
        }
    }
}

Write-Host ">>> [1/7] Cleaning previous build directories..." -ForegroundColor Cyan
Remove-Item -Recurse -Force "jar_contents" -ErrorAction SilentlyContinue
Remove-Item -Recurse -Force "out" -ErrorAction SilentlyContinue
Remove-Item -Recurse -Force "app_input" -ErrorAction SilentlyContinue
Remove-Item -Recurse -Force "build" -ErrorAction SilentlyContinue

New-Item -ItemType Directory -Path "out" | Out-Null
New-Item -ItemType Directory -Path "jar_contents" | Out-Null
New-Item -ItemType Directory -Path "app_input" | Out-Null

Write-Host ">>> [2/7] Compiling Java source files..." -ForegroundColor Cyan
$javaFiles = Get-ChildItem -Recurse -Filter "*.java" -Path "src" | Select-Object -ExpandProperty FullName
& "C:\Program Files\Java\jdk-27.0.1.1\bin\javac.exe" -d "out" -cp "lib/*" $javaFiles

Write-Host ">>> [3/7] Extracting dependencies (MySQL and FlatLaf) into jar_contents..." -ForegroundColor Cyan
Set-Location "jar_contents"
& "C:\Program Files\Java\jdk-27.0.1.1\bin\jar.exe" xf "$ProjectPath\lib\mysql-connector-j.jar"

$flatLafJar = Get-ChildItem "$ProjectPath\lib" -Filter "flatlaf-*.jar" | Select-Object -First 1
if ($flatLafJar) {
    & "C:\Program Files\Java\jdk-27.0.1.1\bin\jar.exe" xf $flatLafJar.FullName
} else {
    Write-Error "FlatLaf JAR not found in the lib folder!"
}
Set-Location $ProjectPath

Write-Host ">>> [4/7] Copying compiled classes and icon resources..." -ForegroundColor Cyan
Copy-Item -Recurse -Force "out\*" "jar_contents\"

if (Test-Path "src\com\azani\ui\icons") {
    New-Item -ItemType Directory -Force -Path "jar_contents\com\azani\ui\icons" | Out-Null
    Copy-Item -Recurse -Force "src\com\azani\ui\icons\*" "jar_contents\com\azani\ui\icons\"
}

Write-Host ">>> [5/7] Creating the executable Fat JAR in app_input..." -ForegroundColor Cyan
& "C:\Program Files\Java\jdk-27.0.1.1\bin\jar.exe" --create --file "app_input\AzaniBilling.jar" --main-class "com.azani.ui.MainDashboard" -C "jar_contents" .

Write-Host ">>> [6/7] Configuring app metadata (Author: muddy)..." -ForegroundColor Cyan
# This ensures muddy is credited as the creator in package properties

Write-Host ">>> [7/7] Compiling installer via jpackage with desktop shortcut & custom icon..." -ForegroundColor Cyan
$jpackageArgs = @(
    "--type", "exe",
    "--name", "Azani Wifi System",
    "--app-version", "1.0.3",
    "--vendor", "muddy",
    "--copyright", "Copyright Â© 2026 muddy",
    "--input", "app_input",
    "--dest", "build",
    "--main-jar", "AzaniBilling.jar",
    "--win-dir-chooser",
    "--win-shortcut",
    "--win-menu"
)

if (Test-Path "logo.ico") {
    $jpackageArgs += "--icon"
    $jpackageArgs += "logo.ico"
    Write-Host ">>> Custom application icon 'logo.ico' attached successfully." -ForegroundColor Green
} else {
    Write-Host ">>> Warning: 'logo.ico' not found in root directory." -ForegroundColor Yellow
}

& "C:\Program Files\Java\jdk-27.0.1.1\bin\jpackage.exe" @jpackageArgs

if ($LASTEXITCODE -ne 0) {
    Write-Error "jpackage failed with exit code $LASTEXITCODE"
    exit $LASTEXITCODE
}

Write-Host "==========================================" -ForegroundColor Green
Write-Host " SUCCESS! Clean installer ready in 'build'." -ForegroundColor Green
Write-Host "==========================================" -ForegroundColor Green

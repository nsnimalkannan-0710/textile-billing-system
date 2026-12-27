@echo off
setlocal
cd /d "%~dp0"

set "APP_DIR=%~dp0"
set "APP_DIR=%APP_DIR:~0,-1%"
set "TARGET_BAT=%APP_DIR%\Start Textile Billing.bat"
set "ICON_FILE=%APP_DIR%\src\main\resources\icons\app-icon.ico"

if not exist "%ICON_FILE%" set "ICON_FILE=%APP_DIR%\app-icon.ico"

powershell -NoProfile -ExecutionPolicy Bypass -Command "$ws = New-Object -ComObject WScript.Shell; $sc = $ws.CreateShortcut([Environment]::GetFolderPath('Desktop') + '\Textile Billing.lnk'); $sc.TargetPath = '%TARGET_BAT%'; $sc.WorkingDirectory = '%APP_DIR%'; $sc.WindowStyle = 7; $sc.Description = 'Textile Shop Billing System'; if (Test-Path '%ICON_FILE%') { $sc.IconLocation = '%ICON_FILE%,0' }; $sc.Save()"

echo.
echo Desktop shortcut "Textile Billing" created with the custom Textile Shop icon!
pause

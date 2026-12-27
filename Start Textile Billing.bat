@echo off
setlocal
cd /d "%~dp0"

if exist "target\TextileBilling.jar" (
    start "" javaw -jar "target\TextileBilling.jar"
) else if exist "TextileBilling.jar" (
    start "" javaw -jar "TextileBilling.jar"
) else (
    echo TextileBilling.jar not found. Build it first with: mvn clean package
    pause
)

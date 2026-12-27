@echo off
setlocal
if exist "target\TextileBilling.jar" (
    java -jar "target\TextileBilling.jar"
) else if exist "TextileBilling.jar" (
    java -jar "TextileBilling.jar"
) else (
    echo TextileBilling.jar not found. Build it first with: mvn clean package
    pause
)

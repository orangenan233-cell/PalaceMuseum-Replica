@echo off
rem Double-click on Windows: starts the site and opens it in the browser.
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  echo Java was not found. Install JDK 17 or newer: https://adoptium.net/temurin/releases/
  start "" "https://adoptium.net/temurin/releases/"
  pause
  exit /b 1
)
if not exist dpm-replica.jar (
  echo dpm-replica.jar not found; building it from source...
  call build.bat || exit /b 1
)
java -jar dpm-replica.jar --open
pause

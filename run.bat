
@echo off
title SmartBank - Online Banking
cd /d "%~dp0"

if not exist bin mkdir bin

echo Compiling SmartBank...

powershell -NoProfile -Command "javac --add-modules jdk.httpserver -cp 'lib/*' -d bin (Get-ChildItem -Path src -Recurse -Filter *.java | ForEach-Object { $_.FullName })"

if errorlevel 1 (
    echo Compilation failed!
    pause
    exit /b 1
)

echo Starting SmartBank...
start "" http://localhost:8083
java --add-modules jdk.httpserver -cp "bin;lib/*" com.smartbank.web.WebServer

pause

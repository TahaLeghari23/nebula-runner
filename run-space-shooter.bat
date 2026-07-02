@echo off
cd /d "%~dp0"
javac SpaceShooter.java
if errorlevel 1 (
  pause
  exit /b 1
)
java SpaceShooter

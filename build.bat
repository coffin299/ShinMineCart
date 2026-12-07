@echo off
setlocal
echo Building ShinMineCart...
call "%~dp0gradlew.bat" build
if errorlevel 1 (
  echo Build failed.
  exit /b 1
)
echo Build succeeded. JARs are in build\libs\
endlocal

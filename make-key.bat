@echo off
rem Makes a Mido Pro licence key and copies it to the clipboard.
rem Double-click this file (it lives in the Mido project folder, next to the tools folder).
setlocal
cd /d "%~dp0"

set "JAVA=java"
where java >nul 2>nul
if not errorlevel 1 goto havejava
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA=%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe"
:havejava

if not exist "mido-private.key" (
  echo No mido-private.key found in this folder.
  echo Run this once first:  java tools\KeyTool.java init
  echo.
  pause
  exit /b 1
)

echo.
set /p NAME=Customer name: 
if "%NAME%"=="" (
  echo No name entered.
  pause
  exit /b 1
)

"%JAVA%" tools\KeyTool.java make "%NAME%" > "%TEMP%\mido-key.txt" 2>&1
set /p KEY=<"%TEMP%\mido-key.txt"

if not "%KEY:~0,6%"=="MIDO1." (
  echo.
  echo Something went wrong:
  type "%TEMP%\mido-key.txt"
  del "%TEMP%\mido-key.txt" >nul 2>nul
  echo.
  pause
  exit /b 1
)

clip < "%TEMP%\mido-key.txt"
del "%TEMP%\mido-key.txt" >nul 2>nul

echo.
echo Key for %NAME%:
echo.
echo %KEY%
echo.
echo (Copied to the clipboard. Paste it into your message to them.)
echo.
pause

@echo off
setlocal EnableExtensions DisableDelayedExpansion
cd /d "%~dp0" || exit /b 1
if not "%~2"=="" goto usage
if /i "%~1"=="setup" goto setup
if /i "%~1"=="check" goto check
if /i "%~1"=="run" goto run
if not "%~1"=="" goto usage

echo.
echo   Library Management System   /   Local Oracle XE
echo.
echo   1   Open the application
echo   2   Install on a new PC and open the application
echo   3   Check an existing installation
echo   4   Exit
echo.
choice /c 1234 /n /m "Choose [1-4]: "
if errorlevel 5 exit /b 1
if errorlevel 4 exit /b 0
if errorlevel 3 goto check
if errorlevel 2 goto setup
if errorlevel 1 goto run
exit /b 1

:setup
echo This creates a new library on this PC only. For an existing library use check.
echo Keep Oracle passwords local. For matching demo logins use the same three
echo demo passwords, agreed privately, on both PCs.
call sql\xe.cmd fresh
if errorlevel 1 goto failed
echo Local setup complete. Use the LIBRARY_APP password on the first screen.
goto run

:check
call sql\xe.cmd check
if errorlevel 1 goto failed
if "%~1"=="" pause
exit /b 0

:run
call mvnw.cmd javafx:run
if errorlevel 1 goto failed
exit /b 0

:failed
echo The last step failed. See the first error and sql\README.md before retrying.
if "%~1"=="" pause
exit /b 1

:usage
echo Usage: Library.cmd [run ^| setup ^| check]
exit /b 2

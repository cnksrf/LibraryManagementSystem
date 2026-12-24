@echo off
setlocal EnableExtensions DisableDelayedExpansion
cd /d "%~dp0.." || exit /b 1
if not "%~2"=="" goto usage
if /I "%~1"=="check" goto check
if /I "%~1"=="fresh" goto fresh
if /I "%~1"=="demo" goto demo
:usage
echo Usage: sql\xe.cmd check ^| fresh ^| demo
echo   check   Read existing XE schema and demo role reports.
echo   fresh   Install on a new local XE and create demo accounts.
echo   demo    Create missing demo accounts on a verified installation.
exit /b 2

:check
set "MODE=check"
set "ENTRY=check.sql"
goto prepare
:fresh
set "MODE=fresh"
set "ENTRY=fresh.sql"
echo New library only. Oracle DDL commits automatically.
echo If this database already contains the library, use check.
goto prepare
:demo
set "MODE=demo"
set "ENTRY=check.sql"

:prepare
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
for %%F in (mvnw.cmd pom.xml sql\check.sql sql\fresh.sql sql\install.sql sql\installed.sql sql\connect_xe.sql sql\stop_xe.sql sql\verify.sql sql\catalog_read.sql sql\login_access.sql sql\operator_access.sql sql\desk.sql sql\desk_package.sql src\test\java\com\library\database\OracleRoleCheck.java src\test\java\com\library\database\SetupDemoAccounts.java) do (
    if not exist "%%F" (
        echo Missing %%F
        exit /b 1
    )
)
where java.exe >nul 2>nul || (echo JDK 25 is required on PATH. & exit /b 1)
where sqlplus.exe >nul 2>nul || (echo SQL*Plus is required on PATH. & exit /b 1)
echo Running Java tests before opening Oracle...
call mvnw.cmd clean test org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies "-DincludeScope=runtime" "-DincludeArtifactIds=ojdbc11,log4j-api,log4j-core" "-DoutputDirectory=target/xe-libs"
if errorlevel 1 exit /b 1
if not exist "target\xe-libs\ojdbc11-*.jar" exit /b 1
set "LIB_CP=target\test-classes;target\classes;target\xe-libs\*"
echo Oracle XE - %MODE%
sqlplus.exe /nolog @sql/%ENTRY%
if errorlevel 1 goto failed
if "%MODE%"=="check" goto roles
if "%MODE%"=="fresh" goto seed

java -cp "%LIB_CP%" com.library.database.SetupDemoAccounts
if errorlevel 1 goto failed
:roles
java -cp "%LIB_CP%" com.library.database.OracleRoleCheck
if errorlevel 1 goto failed
exit /b 0

:seed
echo Creating three local demo accounts. The new reader starts subscribed.
java -cp "%LIB_CP%" com.library.database.SetupDemoAccounts --fresh
if errorlevel 1 goto failed
exit /b 0

:failed
echo Stopped. Check the first error above. Keep passwords private.
exit /b 1

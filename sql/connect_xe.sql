-- Interactive SQL*Plus. No password is passed through cmd.exe.
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET ECHO OFF
SET VERIFY OFF
PROMPT Enter the existing SYSTEM password for the local XE database.
CONNECT SYSTEM@"localhost:1521/XE"
SET ECHO OFF
SET VERIFY OFF
SET DEFINE ON
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
-- If SQL*Plus is disconnected, the SELECT cannot enable installation.
DEFINE entry_script = stop_xe.sql
COLUMN installer NEW_VALUE entry_script NOPRINT
SELECT CASE WHEN USER='SYSTEM' AND UPPER(SYS_CONTEXT('USERENV','DB_NAME'))='XE'
                 AND SYS_CONTEXT('USERENV','CURRENT_SCHEMA')='SYSTEM'
       THEN 'install.sql' ELSE 'stop_xe.sql' END installer FROM dual;
@@&entry_script
EXIT FAILURE ROLLBACK

-- Start in a fresh SQL*Plus session as SYSTEM. Skip already installed modules.
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET ECHO OFF
SET VERIFY OFF
SET DEFINE ON
SET SQLBLANKLINES ON
BEGIN
    IF USER<>'SYSTEM' OR UPPER(SYS_CONTEXT('USERENV','DB_NAME'))<>'XE' THEN
        RAISE_APPLICATION_ERROR(-20580,'Use SYSTEM on XE.');
    END IF;
END;
/
COLUMN op_script NEW_VALUE op_file NOPRINT
SELECT CASE WHEN COUNT(*)=0 THEN 'operator_access.sql' ELSE 'installed.sql' END op_script
   FROM dba_objects WHERE owner='LIBRARY_OWNER' AND object_name='REGISTER_OPERATOR';
@@&op_file
SET DEFINE ON
COLUMN desk_script NEW_VALUE desk_file NOPRINT
SELECT CASE WHEN COUNT(*)=0 THEN 'desk.sql' ELSE 'installed.sql' END desk_script
   FROM dba_objects WHERE owner='LIBRARY_OWNER' AND object_name='LIB_DESK_V1';
@@&desk_file
@@verify.sql
EXIT SUCCESS ROLLBACK

-- SQL*Plus, SYSTEM on XE. Existing business rows and credentials are left intact.
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET SQLBLANKLINES ON
SET VERIFY OFF
SET ECHO OFF
SET DEFINE OFF
SET SERVEROUTPUT ON
DECLARE
    n NUMBER;
BEGIN
    IF USER <> 'SYSTEM' OR UPPER(SYS_CONTEXT('USERENV','DB_NAME')) <> 'XE' THEN
        RAISE_APPLICATION_ERROR(-20580,'Use SYSTEM on XE.');
    END IF;
    SELECT COUNT(*) INTO n FROM dba_objects WHERE owner='LIBRARY_OWNER' AND status='VALID'
    AND ((object_type='TABLE' AND object_name IN ('BOOKS','AUTHORS','CATEGORIES','BOOK_COPIES',
       'BOOK_AUTHORS','BOOK_CATEGORIES','USERS','LOANS','NOTIFICATIONS'))
      OR (object_type='SEQUENCE' AND object_name IN ('SEQ_USERS','SEQ_BOOKS','SEQ_AUTHORS',
       'SEQ_CATEGORIES','SEQ_BOOK_COPIES','SEQ_LOANS'))
      OR (object_type='PROCEDURE' AND object_name='FIND_LOGIN_USER'));
    IF n<>16 THEN RAISE_APPLICATION_ERROR(-20581,'Existing library schema required.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_objects
      WHERE owner='LIBRARY_OWNER' AND object_name IN ('LIB_MEMBERS','LIB_ARCHIVE','LIB_DESK_V1','LIB_INVENTORY_UQ','LIB_ROOM_COPIES');
    IF n>0 THEN RAISE_APPLICATION_ERROR(-20582,'Desk objects already exist. Check sql/verify.sql.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_users WHERE username='LIBRARY_STAFF';
    IF n>0 THEN RAISE_APPLICATION_ERROR(-20583,'Existing LIBRARY_STAFF. No account changed.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_roles WHERE role='LIBRARY_STAFF';
    IF n>0 THEN RAISE_APPLICATION_ERROR(-20584,'Role name in use.'); END IF;
    SELECT COUNT(*) INTO n FROM (SELECT UPPER(TRIM(inventory_number)) FROM library_owner.book_copies
        GROUP BY UPPER(TRIM(inventory_number)) HAVING COUNT(*)>1);
    IF n>0 THEN RAISE_APPLICATION_ERROR(-20585,'Check duplicate inventory numbers.'); END IF;
END;
/
CREATE TABLE library_owner.lib_members (
    reader_id NUMBER PRIMARY KEY REFERENCES library_owner.users(user_id),
    submitted_at TIMESTAMP,
    approved_at TIMESTAMP,
    changed_by NUMBER REFERENCES library_owner.users(user_id),
    subscribed NUMBER(1) DEFAULT 0 NOT NULL CHECK (subscribed IN (0,1))
) TABLESPACE USERS;
CREATE TABLE library_owner.lib_archive (
    copy_id NUMBER PRIMARY KEY REFERENCES library_owner.book_copies(copy_id),
    archived_at TIMESTAMP NOT NULL,
    operator_id NUMBER NOT NULL REFERENCES library_owner.users(user_id)
) TABLESPACE USERS;
CREATE UNIQUE INDEX library_owner.lib_inventory_uq
 ON library_owner.book_copies(UPPER(TRIM(inventory_number))) TABLESPACE USERS;
CREATE VIEW library_owner.lib_room_copies AS SELECT copy_id FROM library_owner.lib_archive;
GRANT SELECT ON library_owner.lib_room_copies TO library_app;
@@desk_package.sql
DECLARE
    n NUMBER;
BEGIN
    SELECT COUNT(*) INTO n FROM dba_objects WHERE owner='LIBRARY_OWNER'
        AND object_name='LIB_DESK_V1' AND object_type IN ('PACKAGE','PACKAGE BODY') AND status='VALID';
    IF n<>2 THEN RAISE_APPLICATION_ERROR(-20586,'Fix package errors before granting access.'); END IF;
    EXECUTE IMMEDIATE 'CREATE USER LIBRARY_STAFF IDENTIFIED BY "S9f_'
        || SUBSTR(RAWTOHEX(SYS_GUID()),1,24) || '" PASSWORD EXPIRE ACCOUNT LOCK';
END;
/
GRANT CREATE SESSION TO LIBRARY_STAFF;
GRANT EXECUTE ON LIBRARY_OWNER.LIB_DESK_V1 TO LIBRARY_STAFF;
GRANT EXECUTE ON LIBRARY_OWNER.LIB_DESK_V1 TO LIBRARY_APP;
PROMPT Choose a separate LIBRARY_STAFF password for the staff desk. Enter it twice.
PASSWORD LIBRARY_STAFF
DECLARE
    s VARCHAR2(32);
BEGIN
    SELECT account_status INTO s FROM dba_users WHERE username='LIBRARY_STAFF';
    IF s='LOCKED' THEN
        EXECUTE IMMEDIATE 'ALTER USER LIBRARY_STAFF ACCOUNT UNLOCK';
    ELSIF s<>'OPEN' THEN
        RAISE_APPLICATION_ERROR(-20587,'Check LIBRARY_STAFF password and status.');
    END IF;
END;
/
PROMPT DESK ACCESS READY

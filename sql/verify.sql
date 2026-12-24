-- Read-only. Run from a dedicated SQL*Plus session on the local XE instance.
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET SQLBLANKLINES ON
SET LINESIZE 160
SET PAGESIZE 100
COLUMN username FORMAT A20
COLUMN name FORMAT A23
COLUMN text FORMAT A90
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET SERVEROUTPUT ON
SELECT username, account_status FROM dba_users
 WHERE username IN ('LIBRARY_APP','LIBRARY_OWNER','LIBRARY_OP_MGR','LIBRARY_STAFF');
SELECT name,line,position,text FROM dba_errors
 WHERE owner='LIBRARY_OWNER' AND name IN ('LIB_DESK_V1','FIND_LOGIN_USER','REGISTER_OPERATOR')
 ORDER BY name,sequence;
DECLARE
    n NUMBER;
BEGIN
    IF USER<>'SYSTEM' OR SYS_CONTEXT('USERENV','CURRENT_SCHEMA')<>'SYSTEM'
       OR UPPER(SYS_CONTEXT('USERENV','DB_NAME'))<>'XE' THEN
        RAISE_APPLICATION_ERROR(-20580,'Use SYSTEM on XE.');
    END IF;
    SELECT COUNT(*) INTO n FROM dba_users
      WHERE username IN ('LIBRARY_OWNER','LIBRARY_APP','LIBRARY_OP_MGR','LIBRARY_STAFF')
        AND account_status='OPEN';
    IF n<>4 THEN RAISE_APPLICATION_ERROR(-20610,'Check the four Oracle account states.'); END IF;
    SELECT COUNT(DISTINCT grantee) INTO n FROM dba_sys_privs WHERE privilege='CREATE SESSION'
      AND grantee IN ('LIBRARY_OWNER','LIBRARY_APP','LIBRARY_OP_MGR','LIBRARY_STAFF');
    IF n<>4 THEN RAISE_APPLICATION_ERROR(-20611,'Check CREATE SESSION grants.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_objects WHERE owner='LIBRARY_OWNER' AND status='VALID'
      AND object_type='TABLE' AND object_name IN ('BOOKS','AUTHORS','CATEGORIES','BOOK_COPIES',
       'BOOK_AUTHORS','BOOK_CATEGORIES','USERS','LOANS','NOTIFICATIONS','LIB_MEMBERS','LIB_ARCHIVE');
    IF n<>11 THEN RAISE_APPLICATION_ERROR(-20612,'Check the eleven library tables.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_sequences WHERE sequence_owner='LIBRARY_OWNER'
      AND sequence_name IN ('SEQ_USERS','SEQ_BOOKS','SEQ_AUTHORS','SEQ_CATEGORIES','SEQ_BOOK_COPIES',
                            'SEQ_LOANS','SEQ_NOTIFICATIONS') AND increment_by=1 AND cycle_flag='N';
    IF n<>7 THEN RAISE_APPLICATION_ERROR(-20613,'Check the seven sequences.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_synonyms WHERE owner='LIBRARY_APP'
      AND table_owner='LIBRARY_OWNER' AND synonym_name=table_name
      AND synonym_name IN ('BOOKS','BOOK_COPIES') AND db_link IS NULL;
    IF n<>2 THEN RAISE_APPLICATION_ERROR(-20614,'Check both LIBRARY_APP synonyms.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_objects WHERE owner='LIBRARY_OWNER' AND status='VALID'
      AND object_type='VIEW' AND object_name='LIB_ROOM_COPIES';
    IF n<>1 THEN RAISE_APPLICATION_ERROR(-20615,'Check the room-only copy view.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_indexes WHERE owner='LIBRARY_OWNER'
      AND table_owner='LIBRARY_OWNER' AND table_name='BOOK_COPIES' AND index_name='LIB_INVENTORY_UQ'
      AND uniqueness='UNIQUE' AND status='VALID';
    IF n<>1 THEN RAISE_APPLICATION_ERROR(-20616,'Check the inventory number index.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_objects WHERE owner='LIBRARY_OWNER' AND status='VALID'
        AND ((object_name IN ('FIND_LOGIN_USER','REGISTER_OPERATOR') AND object_type='PROCEDURE') OR
        (object_name='LIB_DESK_V1' AND object_type IN ('PACKAGE','PACKAGE BODY')));
    IF n<>4 THEN RAISE_APPLICATION_ERROR(-20588,'Check library package and procedures.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_tab_privs p JOIN dba_users u ON u.username=p.grantee
       WHERE p.owner='LIBRARY_OWNER' AND p.privilege='EXECUTE' AND u.account_status='OPEN'
       AND ((p.table_name='LIB_DESK_V1' AND p.grantee IN ('LIBRARY_STAFF','LIBRARY_APP'))
         OR (p.table_name='FIND_LOGIN_USER' AND p.grantee='LIBRARY_APP')
         OR (p.table_name='REGISTER_OPERATOR' AND p.grantee='LIBRARY_OP_MGR'));
    IF n<>4 THEN RAISE_APPLICATION_ERROR(-20589,'Check database logins and EXECUTE grants.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_tab_privs WHERE grantee='LIBRARY_APP' AND owner='LIBRARY_OWNER'
       AND privilege='SELECT' AND table_name IN ('BOOKS','BOOK_COPIES','AUTHORS','CATEGORIES','BOOK_AUTHORS',
       'BOOK_CATEGORIES','LIB_ROOM_COPIES');
    IF n<>7 THEN RAISE_APPLICATION_ERROR(-20590,'Check catalog read access.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_tab_privs WHERE owner='LIBRARY_OWNER'
      AND table_name='USERS' AND grantee IN ('LIBRARY_APP','LIBRARY_STAFF','LIBRARY_OP_MGR','PUBLIC')
      AND privilege IN ('SELECT','UPDATE','INSERT','DELETE');
    IF n>0 THEN RAISE_APPLICATION_ERROR(-20617,'Check unexpected direct USERS grants.'); END IF;
    DBMS_OUTPUT.PUT_LINE('LIBRARY SETUP OK');
END;
/

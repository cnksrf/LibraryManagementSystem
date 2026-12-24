-- Oracle XE 11g. Run once in a new SQL*Plus session as SYSTEM.
-- DDL commits implicitly. Existing application accounts are never replaced.
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
SET ECHO OFF
SET VERIFY OFF
SET SQLBLANKLINES ON
PROMPT [1/3] Checking library objects on XE
DECLARE
    n NUMBER;
BEGIN
    IF USER <> 'SYSTEM' OR UPPER(SYS_CONTEXT('USERENV','DB_NAME')) <> 'XE' THEN
        RAISE_APPLICATION_ERROR(-20410, 'Use SYSTEM on XE.');
    END IF;
    SELECT COUNT(*) INTO n FROM dba_objects
      WHERE owner = 'LIBRARY_OWNER' AND status = 'VALID' AND (
        (object_type = 'TABLE' AND object_name = 'USERS') OR
        (object_type = 'SEQUENCE' AND object_name = 'SEQ_USERS') OR
        (object_type = 'PROCEDURE' AND object_name = 'FIND_LOGIN_USER'));
    IF n <> 3 THEN
        RAISE_APPLICATION_ERROR(-20411, 'Finish the existing library setup first.');
    END IF;
    SELECT COUNT(*) INTO n FROM dba_users WHERE username = 'LIBRARY_OP_MGR';
    IF n <> 0 THEN
        RAISE_APPLICATION_ERROR(-20412, 'LIBRARY_OP_MGR already exists. Nothing changed.');
    END IF;
    SELECT COUNT(*) INTO n FROM dba_roles WHERE role = 'LIBRARY_OP_MGR';
    IF n <> 0 THEN
        RAISE_APPLICATION_ERROR(-20413, 'Role name in use. Nothing changed.');
    END IF;
    SELECT COUNT(*) INTO n FROM dba_objects
      WHERE owner = 'LIBRARY_OWNER' AND object_name = 'REGISTER_OPERATOR';
    IF n <> 0 THEN
        RAISE_APPLICATION_ERROR(-20414, 'REGISTER_OPERATOR already exists. Nothing changed.');
    END IF;
    SELECT COUNT(*) INTO n FROM dba_constraints c
      WHERE c.owner = 'LIBRARY_OWNER' AND c.table_name = 'USERS'
        AND c.constraint_type = 'U' AND c.status = 'ENABLED'
        AND (SELECT COUNT(*) FROM dba_cons_columns k
             WHERE k.owner = c.owner AND k.constraint_name = c.constraint_name) = 1
        AND EXISTS (SELECT 1 FROM dba_cons_columns k WHERE k.owner = c.owner
                    AND k.constraint_name = c.constraint_name AND k.column_name = 'EMAIL');
    IF n = 0 THEN
        RAISE_APPLICATION_ERROR(-20415, 'USERS needs a unique EMAIL constraint.');
    END IF;
END;
/
PROMPT [2/3] Creating the operator registration procedure
CREATE PROCEDURE LIBRARY_OWNER.REGISTER_OPERATOR (
    p_admin_id IN NUMBER,
    p_admin_email IN VARCHAR2,
    p_first IN VARCHAR2,
    p_last IN VARCHAR2,
    p_email IN VARCHAR2,
    p_hash IN VARCHAR2,
    p_user_id OUT NUMBER
) AUTHID DEFINER
IS
    v_admin NUMBER;
    v_email VARCHAR2(32767) := LOWER(TRIM(p_email));
    v_exists NUMBER;
BEGIN
    IF SYS_CONTEXT('USERENV','SESSION_USER') <> 'LIBRARY_OP_MGR' THEN
        RAISE_APPLICATION_ERROR(-20401, 'Operator management access required.');
    END IF;
    BEGIN
        SELECT u.user_id INTO v_admin FROM LIBRARY_OWNER.USERS u
        WHERE u.user_id = p_admin_id AND LOWER(TRIM(u.email)) = LOWER(TRIM(p_admin_email))
          AND UPPER(TRIM(u.role)) = 'ADMINISTRATOR' AND u.account_status = 'ACTIVE'
        FOR UPDATE WAIT 3;
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            RAISE_APPLICATION_ERROR(-20401, 'Active administrator required.');
    END;
    IF TRIM(p_first) IS NULL OR TRIM(p_last) IS NULL
       OR LENGTHB(TRIM(p_first)) > 100 OR LENGTHB(TRIM(p_last)) > 100
       OR REGEXP_LIKE(p_first || p_last, '[[:cntrl:]]')
       OR v_email IS NULL OR LENGTHB(v_email) > 150
       OR NOT REGEXP_LIKE(v_email, '^[a-z0-9._%+-]+@[a-z0-9.-]+[.][a-z]{2,}$', 'c') THEN
        RAISE_APPLICATION_ERROR(-20402, 'Invalid operator name or email.');
    END IF;
    IF p_hash IS NULL OR LENGTHB(p_hash) <> 76 OR
       NOT REGEXP_LIKE(p_hash, '^600000:[A-Za-z0-9+/]{22}==:[A-Za-z0-9+/]{43}=$', 'c') THEN
        RAISE_APPLICATION_ERROR(-20403, 'Invalid password format.');
    END IF;
    SELECT COUNT(*) INTO v_exists FROM LIBRARY_OWNER.USERS
     WHERE LOWER(TRIM(email)) = v_email;
    IF v_exists <> 0 THEN
        RAISE_APPLICATION_ERROR(-20404, 'Email already in use.');
    END IF;
    -- The unique email constraint also handles concurrent registrations.
    INSERT INTO LIBRARY_OWNER.USERS
        (user_id, first_name, last_name, email, password_hash, role, account_status)
    VALUES
        (LIBRARY_OWNER.SEQ_USERS.NEXTVAL, TRIM(p_first), TRIM(p_last), v_email,
         p_hash, 'Operator', 'ACTIVE')
    RETURNING user_id INTO p_user_id;
    -- The caller controls commit and rollback.
EXCEPTION
    WHEN DUP_VAL_ON_INDEX THEN
        SELECT COUNT(*) INTO v_exists FROM LIBRARY_OWNER.USERS
         WHERE LOWER(TRIM(email)) = v_email;
        IF v_exists > 0 THEN
            RAISE_APPLICATION_ERROR(-20404, 'Email already in use.');
        END IF;
        RAISE;
END;
/
SHOW ERRORS PROCEDURE LIBRARY_OWNER.REGISTER_OPERATOR
DECLARE
    n NUMBER;
BEGIN
    SELECT COUNT(*) INTO n FROM dba_objects WHERE owner = 'LIBRARY_OWNER'
        AND object_name = 'REGISTER_OPERATOR' AND object_type = 'PROCEDURE' AND status = 'VALID';
    IF n <> 1 THEN
        RAISE_APPLICATION_ERROR(-20416, 'Check the compilation errors before continuing.');
    END IF;
    -- The initial account is locked and expired. The password below replaces
    -- the unused placeholder before this account is allowed to connect.
    EXECUTE IMMEDIATE 'CREATE USER LIBRARY_OP_MGR IDENTIFIED BY "Z9x_'
        || SUBSTR(RAWTOHEX(SYS_GUID()),1,24) || '" PASSWORD EXPIRE ACCOUNT LOCK';
END;
/
GRANT CREATE SESSION TO LIBRARY_OP_MGR;
GRANT EXECUTE ON LIBRARY_OWNER.REGISTER_OPERATOR TO LIBRARY_OP_MGR;
PROMPT [3/3] Choose a NEW Oracle password for LIBRARY_OP_MGR. Enter it twice.
PROMPT Use this password only for the manager field on the Add Operator form.
PASSWORD LIBRARY_OP_MGR
DECLARE
    v_status VARCHAR2(32);
BEGIN
    SELECT account_status INTO v_status FROM dba_users WHERE username = 'LIBRARY_OP_MGR';
    IF v_status = 'LOCKED' THEN
        EXECUTE IMMEDIATE 'ALTER USER LIBRARY_OP_MGR ACCOUNT UNLOCK';
    ELSIF v_status <> 'OPEN' THEN
        RAISE_APPLICATION_ERROR(-20417, 'Password not set. Do not rerun setup. Check LIBRARY_OP_MGR.');
    END IF;
END;
/
DECLARE
    n NUMBER;
BEGIN
    SELECT COUNT(*) INTO n FROM dba_users u JOIN dba_tab_privs p ON p.grantee = u.username
     WHERE u.username = 'LIBRARY_OP_MGR' AND u.account_status = 'OPEN'
       AND p.owner = 'LIBRARY_OWNER' AND p.table_name = 'REGISTER_OPERATOR'
       AND p.privilege = 'EXECUTE';
    IF n <> 1 THEN
        RAISE_APPLICATION_ERROR(-20418, 'Check the operator manager grant.');
    END IF;
END;
/
PROMPT OPERATOR ACCESS READY

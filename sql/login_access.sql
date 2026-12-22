-- Run once as SYSTEM on the project's XE database with no pending work.
-- Do not replace an existing program or grant direct access to USERS.
DECLARE
    n NUMBER;
BEGIN
    IF USER <> 'SYSTEM' OR UPPER(SYS_CONTEXT('USERENV','DB_NAME')) <> 'XE' THEN
        RAISE_APPLICATION_ERROR(-20201, 'Use SYSTEM on XE.');
    END IF;
    SELECT COUNT(*) INTO n FROM dba_objects
    WHERE owner = 'LIBRARY_OWNER' AND object_name = 'FIND_LOGIN_USER';
    IF n <> 0 THEN
        RAISE_APPLICATION_ERROR(-20202, 'FIND_LOGIN_USER already exists. No changes made.');
    END IF;
    EXECUTE IMMEDIATE q'~
CREATE PROCEDURE LIBRARY_OWNER.FIND_LOGIN_USER (
    p_email IN VARCHAR2,
    p_id OUT NUMBER,
    p_first OUT VARCHAR2,
    p_last OUT VARCHAR2,
    p_address OUT VARCHAR2,
    p_role OUT VARCHAR2,
    p_hash OUT VARCHAR2
) AUTHID DEFINER
IS
    v_status VARCHAR2(20);
    PROCEDURE clear_result IS
    BEGIN
        p_id := NULL;
        p_first := NULL;
        p_last := NULL;
        p_address := NULL;
        p_role := NULL;
        p_hash := NULL;
    END;
BEGIN
    SELECT u.user_id, u.first_name, u.last_name, u.email, u.role,
           u.password_hash, u.account_status
    INTO p_id, p_first, p_last, p_address, p_role, p_hash, v_status
    FROM LIBRARY_OWNER.USERS u
    WHERE LOWER(TRIM(u.email)) = LOWER(TRIM(p_email));
    IF v_status IS NULL OR v_status <> 'ACTIVE' THEN
        clear_result;
    END IF;
EXCEPTION
    WHEN NO_DATA_FOUND OR TOO_MANY_ROWS THEN
        clear_result;
END;~';
    SELECT COUNT(*) INTO n FROM dba_objects
    WHERE owner = 'LIBRARY_OWNER' AND object_name = 'FIND_LOGIN_USER'
      AND object_type = 'PROCEDURE' AND status = 'VALID';
    IF n <> 1 THEN
        RAISE_APPLICATION_ERROR(-20203, 'Procedure invalid. Check the compiler errors below.');
    END IF;
    EXECUTE IMMEDIATE 'GRANT EXECUTE ON LIBRARY_OWNER.FIND_LOGIN_USER TO LIBRARY_APP';
END;
/
SELECT line, position, text FROM dba_errors
WHERE owner = 'LIBRARY_OWNER' AND name = 'FIND_LOGIN_USER'
ORDER BY sequence;

SELECT COUNT(*) AS login_access_ok
FROM dba_objects o
WHERE o.owner = 'LIBRARY_OWNER' AND o.object_name = 'FIND_LOGIN_USER'
  AND o.object_type = 'PROCEDURE' AND o.status = 'VALID'
  AND EXISTS (
      SELECT 1 FROM dba_tab_privs p
      WHERE p.owner = o.owner AND p.table_name = o.object_name
        AND p.grantee = 'LIBRARY_APP' AND p.privilege = 'EXECUTE'
  );

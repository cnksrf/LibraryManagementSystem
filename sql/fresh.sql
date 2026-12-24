-- SQL*Plus entry point for a new local Oracle 11g XE project only.
-- Existing library accounts, roles or the old SYSTEM schema stop the script before any DDL.
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET VERIFY OFF
SET ECHO OFF
PROMPT Enter the existing SYSTEM password for the local XE database.
CONNECT SYSTEM@"localhost:1521/XE"
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
SET VERIFY OFF
SET ECHO OFF
SET AUTOCOMMIT OFF
SET SQLBLANKLINES ON
SET SERVEROUTPUT ON

DECLARE
    n NUMBER;
BEGIN
    IF USER <> 'SYSTEM' OR SYS_CONTEXT('USERENV','CURRENT_SCHEMA') <> 'SYSTEM'
       OR UPPER(SYS_CONTEXT('USERENV','DB_NAME')) <> 'XE' THEN
        RAISE_APPLICATION_ERROR(-20601, 'Use SYSTEM on XE.');
    END IF;
    SELECT COUNT(*) INTO n FROM dba_users
      WHERE username IN ('LIBRARY_OWNER','LIBRARY_APP','LIBRARY_OP_MGR','LIBRARY_STAFF');
    IF n > 0 THEN RAISE_APPLICATION_ERROR(-20602, 'Existing library accounts. Use check. No changes made.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_roles
      WHERE role IN ('LIBRARY_OWNER','LIBRARY_APP','LIBRARY_OP_MGR','LIBRARY_STAFF');
    IF n > 0 THEN RAISE_APPLICATION_ERROR(-20603, 'A library role name is in use. No changes made.'); END IF;
    SELECT COUNT(*) INTO n FROM user_tables
      WHERE table_name IN ('BOOKS','BOOK_COPIES','BOOK_AUTHORS','BOOK_CATEGORIES','AUTHORS',
                           'CATEGORIES','USERS','LOANS','NOTIFICATIONS');
    IF n > 0 THEN RAISE_APPLICATION_ERROR(-20604, 'Possible legacy library in SYSTEM. No changes made.'); END IF;
    SELECT COUNT(*) INTO n FROM dba_tablespaces
      WHERE status='ONLINE' AND ((tablespace_name='USERS' AND contents='PERMANENT')
                             OR (tablespace_name='TEMP' AND contents='TEMPORARY'));
    IF n <> 2 THEN RAISE_APPLICATION_ERROR(-20605, 'Check USERS and TEMP tablespaces.'); END IF;
END;
/

PROMPT Creating local project accounts. Choose different passwords for each account.
DECLARE
    PROCEDURE create_locked(p_name VARCHAR2) IS
    BEGIN
        EXECUTE IMMEDIATE 'CREATE USER ' || p_name || ' IDENTIFIED BY "L8x_'
           || SUBSTR(RAWTOHEX(SYS_GUID()),1,24)
           || '" DEFAULT TABLESPACE USERS TEMPORARY TABLESPACE TEMP PASSWORD EXPIRE ACCOUNT LOCK';
    END;
BEGIN
    create_locked('LIBRARY_OWNER');
    create_locked('LIBRARY_APP');
END;
/
PROMPT Choose the LIBRARY_OWNER password, then repeat it.
PASSWORD LIBRARY_OWNER
PROMPT Choose the LIBRARY_APP password, then repeat it.
PASSWORD LIBRARY_APP
DECLARE
    n NUMBER;
BEGIN
    SELECT COUNT(*) INTO n FROM dba_users
      WHERE username IN ('LIBRARY_OWNER','LIBRARY_APP') AND account_status IN ('LOCKED','OPEN');
    IF n <> 2 THEN RAISE_APPLICATION_ERROR(-20606, 'Check the two new account passwords and statuses.'); END IF;
END;
/
ALTER USER LIBRARY_OWNER QUOTA 20M ON USERS;
ALTER USER LIBRARY_OWNER ACCOUNT UNLOCK;
ALTER USER LIBRARY_APP ACCOUNT UNLOCK;
GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE TO LIBRARY_OWNER;
GRANT CREATE SESSION TO LIBRARY_APP;

PROMPT Creating the nine base tables and seven sequences in LIBRARY_OWNER.
CREATE TABLE library_owner.authors (
    author_id INTEGER PRIMARY KEY,
    first_name VARCHAR2(100 BYTE) NOT NULL,
    last_name VARCHAR2(100 BYTE) NOT NULL
) TABLESPACE USERS;
CREATE TABLE library_owner.categories (
    category_id INTEGER PRIMARY KEY,
    category_name VARCHAR2(100 BYTE) NOT NULL,
    description VARCHAR2(500 BYTE)
) TABLESPACE USERS;
CREATE TABLE library_owner.books (
    book_id INTEGER PRIMARY KEY,
    title VARCHAR2(200 BYTE) NOT NULL,
    isbn VARCHAR2(20 BYTE) UNIQUE,
    publisher VARCHAR2(150 BYTE),
    publication_year INTEGER,
    description VARCHAR2(1000 BYTE)
) TABLESPACE USERS;
CREATE TABLE library_owner.users (
    user_id INTEGER PRIMARY KEY,
    first_name VARCHAR2(100 BYTE) NOT NULL,
    last_name VARCHAR2(100 BYTE) NOT NULL,
    email VARCHAR2(150 BYTE) NOT NULL UNIQUE,
    password_hash VARCHAR2(255 BYTE) NOT NULL,
    role VARCHAR2(20 BYTE) NOT NULL,
    account_status VARCHAR2(20 BYTE) NOT NULL
) TABLESPACE USERS;
CREATE TABLE library_owner.book_copies (
    copy_id INTEGER PRIMARY KEY,
    inventory_number VARCHAR2(50 BYTE) NOT NULL UNIQUE,
    status VARCHAR2(20 BYTE) NOT NULL,
    book_id INTEGER NOT NULL REFERENCES library_owner.books(book_id)
) TABLESPACE USERS;
CREATE TABLE library_owner.book_authors (
    book_id INTEGER NOT NULL REFERENCES library_owner.books(book_id),
    author_id INTEGER NOT NULL REFERENCES library_owner.authors(author_id),
    PRIMARY KEY (book_id, author_id)
) TABLESPACE USERS;
CREATE TABLE library_owner.book_categories (
    book_id INTEGER NOT NULL REFERENCES library_owner.books(book_id),
    category_id INTEGER NOT NULL REFERENCES library_owner.categories(category_id),
    PRIMARY KEY (book_id, category_id)
) TABLESPACE USERS;
CREATE TABLE library_owner.loans (
    loan_id INTEGER PRIMARY KEY,
    usage_type VARCHAR2(20 BYTE) NOT NULL,
    request_date TIMESTAMP NOT NULL,
    approval_date TIMESTAMP,
    due_date TIMESTAMP,
    return_date TIMESTAMP,
    status VARCHAR2(20 BYTE) NOT NULL,
    reader_id INTEGER NOT NULL REFERENCES library_owner.users(user_id),
    operator_id INTEGER REFERENCES library_owner.users(user_id),
    copy_id INTEGER NOT NULL REFERENCES library_owner.book_copies(copy_id)
) TABLESPACE USERS;
CREATE TABLE library_owner.notifications (
    notification_id INTEGER PRIMARY KEY,
    title VARCHAR2(150 BYTE) NOT NULL,
    message VARCHAR2(1000 BYTE) NOT NULL,
    notification_type VARCHAR2(30 BYTE) NOT NULL,
    is_read INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL,
    user_id INTEGER NOT NULL REFERENCES library_owner.users(user_id)
) TABLESPACE USERS;

CREATE SEQUENCE library_owner.seq_authors START WITH 4 NOCACHE NOCYCLE;
CREATE SEQUENCE library_owner.seq_categories START WITH 6 NOCACHE NOCYCLE;
CREATE SEQUENCE library_owner.seq_books START WITH 6 NOCACHE NOCYCLE;
CREATE SEQUENCE library_owner.seq_book_copies START WITH 11 NOCACHE NOCYCLE;
CREATE SEQUENCE library_owner.seq_users START WITH 1 NOCACHE NOCYCLE;
CREATE SEQUENCE library_owner.seq_loans START WITH 1 NOCACHE NOCYCLE;
CREATE SEQUENCE library_owner.seq_notifications START WITH 1 NOCACHE NOCYCLE;

PROMPT Loading five titles, ten copies, authors and categories.
INSERT INTO library_owner.authors VALUES (1,'George','Orwell');
INSERT INTO library_owner.authors VALUES (2,'J.K.','Rowling');
INSERT INTO library_owner.authors VALUES (3,'Franz','Kafka');
INSERT INTO library_owner.categories (category_id,category_name) VALUES (1,'Fiction');
INSERT INTO library_owner.categories (category_id,category_name) VALUES (2,'Science Fiction');
INSERT INTO library_owner.categories (category_id,category_name) VALUES (3,'Fantasy');
INSERT INTO library_owner.categories (category_id,category_name) VALUES (4,'Classic Literature');
INSERT INTO library_owner.categories (category_id,category_name) VALUES (5,'Mystery');
INSERT INTO library_owner.books (book_id,title,publication_year) VALUES (1,'1984',1949);
INSERT INTO library_owner.books (book_id,title,publication_year) VALUES (2,'Animal Farm',1945);
INSERT INTO library_owner.books (book_id,title,publication_year) VALUES (3,'Harry Potter and the Philosopher''s Stone',1997);
INSERT INTO library_owner.books (book_id,title,publication_year) VALUES (4,'The Trial',1925);
INSERT INTO library_owner.books (book_id,title,publication_year) VALUES (5,'Harry Potter and the Chamber of Secrets',1998);
INSERT INTO library_owner.book_authors VALUES (1,1);
INSERT INTO library_owner.book_authors VALUES (2,1);
INSERT INTO library_owner.book_authors VALUES (3,2);
INSERT INTO library_owner.book_authors VALUES (4,3);
INSERT INTO library_owner.book_authors VALUES (5,2);
INSERT INTO library_owner.book_categories VALUES (1,2);
INSERT INTO library_owner.book_categories VALUES (2,1);
INSERT INTO library_owner.book_categories VALUES (3,3);
INSERT INTO library_owner.book_categories VALUES (4,4);
INSERT INTO library_owner.book_categories VALUES (5,3);
INSERT INTO library_owner.book_copies (copy_id,inventory_number,status,book_id)
    SELECT LEVEL, 'INV-' || TO_CHAR(LEVEL,'FM0000'), 'AVAILABLE', CEIL(LEVEL / 2)
    FROM dual CONNECT BY LEVEL <= 10;

DECLARE
    n NUMBER;
BEGIN
    SELECT COUNT(*) INTO n FROM (
        SELECT b.book_id FROM library_owner.books b
        JOIN library_owner.book_copies c ON c.book_id=b.book_id
        JOIN library_owner.book_authors a ON a.book_id=b.book_id
        JOIN library_owner.book_categories g ON g.book_id=b.book_id
        WHERE c.status='AVAILABLE'
        GROUP BY b.book_id HAVING COUNT(*)=2 AND COUNT(DISTINCT c.copy_id)=2
    );
    IF n <> 5 THEN RAISE_APPLICATION_ERROR(-20607, 'Catalog seed incomplete.'); END IF;
    COMMIT;
END;
/

GRANT SELECT ON library_owner.books TO library_app;
GRANT SELECT ON library_owner.book_copies TO library_app;
CREATE SYNONYM library_app.books FOR library_owner.books;
CREATE SYNONYM library_app.book_copies FOR library_owner.book_copies;
@@catalog_read.sql
@@login_access.sql
-- The shared installer creates the operator and staff accounts, verifies and exits.
@@install.sql
EXIT FAILURE ROLLBACK

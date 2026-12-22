-- Run once on XE as SYSTEM, in a separate worksheet with no pending edits.
-- Adds catalog read access only. No project data or passwords are changed.
GRANT SELECT ON LIBRARY_OWNER.AUTHORS TO LIBRARY_APP;
GRANT SELECT ON LIBRARY_OWNER.BOOK_AUTHORS TO LIBRARY_APP;
GRANT SELECT ON LIBRARY_OWNER.CATEGORIES TO LIBRARY_APP;
GRANT SELECT ON LIBRARY_OWNER.BOOK_CATEGORIES TO LIBRARY_APP;

-- Six includes BOOKS and BOOK_COPIES from the previous step.
SELECT COUNT(DISTINCT table_name) AS catalog_selects
FROM dba_tab_privs
WHERE owner = 'LIBRARY_OWNER'
  AND grantee = 'LIBRARY_APP'
  AND privilege = 'SELECT'
  AND table_name IN ('BOOKS', 'BOOK_COPIES', 'AUTHORS', 'BOOK_AUTHORS',
                     'CATEGORIES', 'BOOK_CATEGORIES');

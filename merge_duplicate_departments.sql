BEGIN;
-- Run as one transaction. The mapping preserves project and employee IDs.
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '30s';
LOCK TABLE department_mst, employee_master, project_mst IN SHARE ROW EXCLUSIVE MODE;
CREATE TEMP TABLE dept_merge ON COMMIT DROP AS
WITH requested(duplicate_id, master_id) AS (
    VALUES (43,4), (49,48), (56,11), (58,37), (59,90), (60,40),
           (63,41), (64,30), (69,40), (91,39), (93,39), (100,39),
           (104,95), (105,18), (106,11), (107,52), (113,67), (114,52)
)
SELECT * FROM requested;
DO $merge$
BEGIN
    IF (SELECT count(*) FROM dept_merge m JOIN department_mst d ON d.department_id=m.duplicate_id
        JOIN department_mst t ON t.department_id=m.master_id) <> 18 THEN
        RAISE EXCEPTION 'Source or target department missing';
    END IF;
    IF EXISTS (
        SELECT 1 FROM department_project_application JOIN dept_merge ON department_id=duplicate_id
        UNION ALL
        SELECT 1 FROM department_registration_master JOIN dept_merge ON department_id=duplicate_id
        UNION ALL
        SELECT 1 FROM employee_additional_charge JOIN dept_merge ON department_id=duplicate_id
        UNION ALL
        SELECT 1 FROM employee_proforma_invoice JOIN dept_merge ON department_id=duplicate_id
        UNION ALL
        SELECT 1 FROM employee_tax_invoice JOIN dept_merge ON department_id=duplicate_id
        UNION ALL
        SELECT 1 FROM employee_type_conversion_audit JOIN dept_merge ON department_id=duplicate_id
        UNION ALL
        SELECT 1 FROM invoice_department_billing_history JOIN dept_merge ON department_id=duplicate_id
        UNION ALL
        SELECT 1 FROM invoice_department_billing_master JOIN dept_merge ON department_id=duplicate_id
        UNION ALL
        SELECT 1 FROM m_location_master JOIN dept_merge ON department_id=duplicate_id
        UNION ALL
        SELECT 1 FROM org_position JOIN dept_merge ON department_id=duplicate_id
        UNION ALL
        SELECT 1 FROM sub_department JOIN dept_merge ON department_id=duplicate_id
    ) THEN
        RAISE EXCEPTION 'Additional department references found. Review before merging';
    END IF;
END $merge$;
CREATE TEMP TABLE project_moves ON COMMIT DROP AS
SELECT project_id, duplicate_id, master_id FROM project_mst JOIN dept_merge ON department_id=duplicate_id;
CREATE TEMP TABLE employee_moves ON COMMIT DROP AS
SELECT employee_id, duplicate_id, master_id FROM employee_master JOIN dept_merge ON department_id=duplicate_id;
UPDATE project_mst p SET department_id=m.master_id FROM project_moves m WHERE p.project_id=m.project_id;
UPDATE employee_master e SET department_id=m.master_id FROM employee_moves m WHERE e.employee_id=m.employee_id;
DELETE FROM department_mst d USING dept_merge m WHERE d.department_id=m.duplicate_id;
DO $verify$
BEGIN
    IF (SELECT count(*) FROM project_moves m JOIN project_mst p ON p.project_id=m.project_id AND p.department_id=m.master_id) <> 21
       OR (SELECT count(*) FROM employee_moves m JOIN employee_master e ON e.employee_id=m.employee_id AND e.department_id=m.master_id) <> 55
       OR (SELECT count(*) FROM project_moves) <> 21 OR (SELECT count(*) FROM employee_moves) <> 55
       OR EXISTS (SELECT 1 FROM department_mst JOIN dept_merge ON department_id=duplicate_id)
    THEN RAISE EXCEPTION 'Merge verification failed'; END IF;
END $verify$;
COMMIT;

-- PostgreSQL. Run the whole file in one session. Preview by default.
-- Set apply_changes to TRUE only on the intended database after reviewing the counts.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '60s';
SET LOCAL search_path = pg_temp, public;
CREATE TEMP TABLE merge_settings ON COMMIT DROP AS SELECT FALSE AS apply_changes;
CREATE TEMP TABLE aliases (
    old_id bigint PRIMARY KEY, keep_id bigint NOT NULL,
    old_name text NOT NULL, keep_name text NOT NULL, CHECK (old_id <> keep_id)
) ON COMMIT DROP;
INSERT INTO aliases VALUES
    (43, 4, 'Food, Civil Supplies and Consumer Protection Department', 'Food Civil Supply and Consumer Protection Department'),
    (49, 48, 'MIDC', 'Maharashtra Industrial Development Corporation'),
    (56, 11, 'RDD - Rural Development Department', 'Rural Development Department'),
    (59, 90, 'MMRDA', 'Mumbai Metropolitan Region Development Authority'),
    (104, 95, 'PMRDA', 'Pune Metropolitan Region Development Authority'),
    (105, 18, 'GAD', 'General Administration Department'),
    (114, 52, 'School Education & Sports Department (NIC)', 'School Education and Sports Department (NIC)');

DO $validate$
BEGIN
    IF (SELECT apply_changes FROM merge_settings) THEN
        LOCK TABLE public.department_mst, public.employee_master, public.project_mst IN SHARE ROW EXCLUSIVE MODE;
    END IF;
    IF EXISTS (
        SELECT FROM aliases a
        LEFT JOIN public.department_mst d ON d.department_id=a.old_id
        LEFT JOIN public.department_mst k ON k.department_id=a.keep_id
        WHERE trim(k.department_name) IS DISTINCT FROM a.keep_name
           OR (d.department_id IS NOT NULL AND trim(d.department_name) IS DISTINCT FROM a.old_name)
           OR EXISTS (SELECT FROM public.department_mst x
                      WHERE trim(x.department_name)=a.old_name AND x.department_id<>a.old_id)
    ) THEN
        RAISE EXCEPTION 'Department IDs or names differ from the approved mapping';
    END IF;
END $validate$;

-- Refuse to cascade into billing, registrations, history or other dependent tables.
CREATE TEMP TABLE blockers (reference_column text, old_id bigint, affected bigint) ON COMMIT DROP;
DO $refs$
DECLARE r record;
BEGIN
    FOR r IN
        SELECT DISTINCT c.oid::regclass AS rel, att.attname AS col
        FROM pg_class c
        JOIN pg_attribute att ON att.attrelid=c.oid AND NOT att.attisdropped AND att.attnum>0
        LEFT JOIN pg_constraint fk ON fk.conrelid=c.oid AND fk.contype='f'
            AND fk.confrelid='public.department_mst'::regclass AND att.attnum=ANY(fk.conkey)
        WHERE c.relkind IN ('r','p') AND NOT c.relispartition
          AND ((c.relnamespace='public'::regnamespace AND att.attname='department_id') OR fk.oid IS NOT NULL)
          AND NOT (c.oid IN ('public.department_mst'::regclass,'public.employee_master'::regclass,
                             'public.project_mst'::regclass) AND att.attname='department_id')
        ORDER BY 1,2
    LOOP
        IF (SELECT apply_changes FROM merge_settings) THEN
            EXECUTE format('LOCK TABLE %s IN SHARE ROW EXCLUSIVE MODE',r.rel);
        END IF;
        EXECUTE format('INSERT INTO blockers SELECT %L, a.old_id, count(*) FROM %s t
                        JOIN aliases a ON t.%I::text=a.old_id::text GROUP BY a.old_id',
                       r.rel::text||'.'||r.col, r.rel,r.col);
    END LOOP;
END $refs$;

CREATE TEMP TABLE moves ON COMMIT DROP AS
SELECT 'employee' AS kind, e.employee_id AS record_id, a.old_id, a.keep_id
FROM public.employee_master e JOIN aliases a ON e.department_id=a.old_id
UNION ALL
SELECT 'project', p.project_id, a.old_id, a.keep_id
FROM public.project_mst p JOIN aliases a ON p.department_id=a.old_id;

SELECT current_database(), apply_changes FROM merge_settings;
SELECT a.old_id, a.old_name, a.keep_id, a.keep_name,
       CASE WHEN d.department_id IS NULL THEN 'already absent' ELSE 'present' END AS source_status,
       count(*) FILTER (WHERE m.kind='employee') AS employees,
       count(*) FILTER (WHERE m.kind='project') AS projects
FROM aliases a LEFT JOIN public.department_mst d ON d.department_id=a.old_id
LEFT JOIN moves m ON m.old_id=a.old_id
GROUP BY a.old_id,d.department_id ORDER BY a.old_id;
TABLE blockers;
SELECT * FROM moves ORDER BY kind, record_id;

DO $apply$
BEGIN
    IF NOT (SELECT apply_changes FROM merge_settings) THEN
        RAISE NOTICE 'Preview only. No department data changed.';
        RETURN;
    END IF;
    IF EXISTS (SELECT FROM blockers) THEN
        RAISE EXCEPTION 'Additional references found. Review the blockers before merging.';
    END IF;
    UPDATE public.employee_master e SET department_id=m.keep_id
    FROM moves m WHERE m.kind='employee' AND e.employee_id=m.record_id AND e.department_id=m.old_id;
    UPDATE public.project_mst p SET department_id=m.keep_id
    FROM moves m WHERE m.kind='project' AND p.project_id=m.record_id AND p.department_id=m.old_id;
    DELETE FROM public.department_mst d USING aliases a WHERE d.department_id=a.old_id;
    IF EXISTS (SELECT FROM moves m LEFT JOIN public.employee_master e ON e.employee_id=m.record_id
               WHERE m.kind='employee' AND e.department_id IS DISTINCT FROM m.keep_id)
       OR EXISTS (SELECT FROM moves m LEFT JOIN public.project_mst p ON p.project_id=m.record_id
                  WHERE m.kind='project' AND p.department_id IS DISTINCT FROM m.keep_id)
       OR EXISTS (SELECT FROM public.department_mst d JOIN aliases a ON d.department_id=a.old_id)
    THEN RAISE EXCEPTION 'Department merge verification failed'; END IF;
END $apply$;
COMMIT;

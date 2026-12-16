WITH requested(duplicate_id, master_id) AS (
    VALUES (43,4), (49,48), (56,11), (58,37), (59,90), (60,40),
           (63,41), (64,30), (69,40), (91,39), (93,39), (100,39),
           (104,95), (105,18), (106,11), (107,52), (113,67), (114,52)
)
SELECT r.duplicate_id, d.department_name, r.master_id,
       p.project_id, p.project_name
FROM requested r
LEFT JOIN department_mst d ON d.department_id = r.duplicate_id
LEFT JOIN project_mst p ON p.department_id = r.duplicate_id
                       AND p.active_flag = 'Y'
ORDER BY r.duplicate_id, p.project_name, p.project_id;

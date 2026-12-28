-- Sidebar entries of Form 16 (Part A and Part B) for MAHAIT payroll (PostgreSQL).
-- NOT run automatically: review it, then run it once on each environment. Safe to run again.
--
--   Parent menu (existing)             Sub menu added             URL                         Roles
--   Payroll Reports (94)               Form 16 (Part A and B)     /payroll/form16             ROLE_PAYROLL, ROLE_MAHAIT_ADMIN, ROLE_ADMIN
--   Payroll Transactions (93)          TDS Challans and Receipts  /payroll/form16/challans    ROLE_PAYROLL, ROLE_MAHAIT_ADMIN, ROLE_ADMIN
--   Payroll & Benefits (126)           My Form 16                 /payroll/my-form16          ROLE_EMPLOYEE
--
-- Check the parent ids on your environment first:
--   select menu_id, menu_name_english from mst_menu where menu_name_english like 'Payroll%';
--
-- Permissions needed besides the menu (Payroll > Roles and permissions):
--   ROLE_PAYROLL:  FORM16_MANAGE            (ROLE_ADMIN and ROLE_MAHAIT_ADMIN hold all)
--   ROLE_EMPLOYEE: FORM16_VIEW_SELF

-- 1. the sub menus
insert into sub_menu_mst (sub_menu_id, controller_name, icon, is_active, sub_menu_name_english, sub_menu_name_marathi, url, menu_id)
select (select coalesce(max(sub_menu_id), 0) from sub_menu_mst) + row_number() over (order by v.url),
       v.name, v.icon, 'Y', v.name, v.name, v.url, v.menu_id
from (values
        ('Form 16 (Part A and B)',      'fa-solid fa-file-invoice',      '/payroll/form16',          94),
        ('TDS Challans and Receipts',   'fa-solid fa-building-columns',  '/payroll/form16/challans', 93),
        ('My Form 16',                  'fa-solid fa-file-pdf',          '/payroll/my-form16',      126)
     ) as v(name, icon, url, menu_id)
where not exists (select 1 from sub_menu_mst s where s.url = v.url);

-- 2. the parent menus must show for the same roles (fills any gap only)
insert into menu_role (menu_id, id)
select m.menu_id, r.id
from mst_menu m
         cross join roles r
where ((m.menu_id in (93, 94) and r.name in ('ROLE_PAYROLL', 'ROLE_MAHAIT_ADMIN', 'ROLE_ADMIN'))
    or (m.menu_id = 126 and r.name = 'ROLE_EMPLOYEE'))
  and not exists (select 1 from menu_role x where x.menu_id = m.menu_id and x.id = r.id);

-- 3. the sub menus for their roles
insert into sub_menu_role (sub_menu_id, id)
select s.sub_menu_id, r.id
from sub_menu_mst s
         cross join roles r
where ((s.url in ('/payroll/form16', '/payroll/form16/challans') and r.name in ('ROLE_PAYROLL', 'ROLE_MAHAIT_ADMIN', 'ROLE_ADMIN'))
    or (s.url = '/payroll/my-form16' and r.name = 'ROLE_EMPLOYEE'))
  and not exists (select 1 from sub_menu_role x where x.sub_menu_id = s.sub_menu_id and x.id = r.id);

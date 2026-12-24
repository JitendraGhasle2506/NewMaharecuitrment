-- Sidebar entries of the Income Tax module for MAHAIT payroll users (PostgreSQL).
-- NOT run automatically: review it, then run it once on each environment (UAT, then production). Safe to run again.
--
-- Who sees the menus: ROLE_PAYROLL (the MAHAIT payroll employee) and the two administrators ROLE_MAHAIT_ADMIN and
-- ROLE_ADMIN. ROLE_HR and every other role get nothing.
--
--   Parent menu (existing)             Sub menu added                  URL
--   Payroll Masters (91)               Income Tax Configuration       /payroll/income-tax/config
--   Payroll Employee Setup (135)       Employee Tax Declaration       /payroll/income-tax/declarations
--   Payroll Transactions (93)          Employee Tax Calculation       /payroll/income-tax/calculation
--   Payroll Reports (94)               Income Tax Dashboard           /payroll/income-tax/dashboard
--
-- The parent menu ids are those of production; on another environment check them first with:
--   select menu_id, menu_name_english from mst_menu where menu_name_english like 'Payroll%';
--
-- A role also needs the payroll permissions (Payroll > Roles and permissions) to open the pages:
--   ROLE_PAYROLL: TAX_CONFIG_MANAGE, TAX_DECLARATION_MANAGE, TAX_VIEW
-- ROLE_ADMIN and ROLE_MAHAIT_ADMIN hold every payroll permission already.

-- 1. the sub menus
insert into sub_menu_mst (sub_menu_id, controller_name, icon, is_active, sub_menu_name_english, sub_menu_name_marathi, url, menu_id)
select (select coalesce(max(sub_menu_id), 0) from sub_menu_mst) + row_number() over (order by v.url),
       v.name, v.icon, 'Y', v.name, v.name, v.url, v.menu_id
from (values
        ('Income Tax Configuration', 'fa-solid fa-sliders',        '/payroll/income-tax/config',       91),
        ('Employee Tax Declaration', 'fa-solid fa-file-signature', '/payroll/income-tax/declarations', 135),
        ('Employee Tax Calculation', 'fa-solid fa-calculator',     '/payroll/income-tax/calculation',  93),
        ('Income Tax Dashboard',     'fa-solid fa-chart-pie',      '/payroll/income-tax/dashboard',    94)
     ) as v(name, icon, url, menu_id)
where not exists (select 1 from sub_menu_mst s where s.url = v.url);

-- 2. the parent menus must show for the same roles (they already do in production; this only fills any gap)
insert into menu_role (menu_id, id)
select m.menu_id, r.id
from mst_menu m
         cross join roles r
where m.menu_id in (91, 93, 94, 135)
  and r.name in ('ROLE_PAYROLL', 'ROLE_MAHAIT_ADMIN', 'ROLE_ADMIN')
  and not exists (select 1 from menu_role x where x.menu_id = m.menu_id and x.id = r.id);

-- 3. the sub menus for those roles only
insert into sub_menu_role (sub_menu_id, id)
select s.sub_menu_id, r.id
from sub_menu_mst s
         cross join roles r
where s.url like '/payroll/income-tax/%'
  and r.name in ('ROLE_PAYROLL', 'ROLE_MAHAIT_ADMIN', 'ROLE_ADMIN')
  and not exists (select 1 from sub_menu_role x where x.sub_menu_id = s.sub_menu_id and x.id = r.id);

-- 4. if an earlier version of this script was already run, take the sub menus away from any other role (for example HR)
delete from sub_menu_role
where sub_menu_id in (select sub_menu_id from sub_menu_mst where url like '/payroll/income-tax/%')
  and id not in (select id from roles where name in ('ROLE_PAYROLL', 'ROLE_MAHAIT_ADMIN', 'ROLE_ADMIN'));

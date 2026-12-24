-- Income tax rules for FY 2026-27, new regime. Loaded once by IncomeTaxSeedRunner when the year is not yet set up;
-- after that the rules are maintained on the Income Tax Configuration screen and this file is not read again.
insert into payroll_it_year (financial_year, regime, standard_deduction, rebate_limit, max_rebate, cess_percent,
    deductions_allowed, rounding_unit, effective_date, is_active, created_by, created_date, updated_by, updated_date)
values ('2026-27', 'NEW', 75000, 1200000, 60000, 4, false, 10, date '2026-04-01', true, 'SYSTEM', current_timestamp,
    'SYSTEM', current_timestamp);

insert into payroll_it_slab (financial_year_id, min_income, max_income, tax_percent, effective_date, is_active,
    created_by, created_date, updated_by, updated_date)
select y.id, v.min_income, v.max_income, v.pct, date '2026-04-01', true, 'SYSTEM', current_timestamp, 'SYSTEM',
    current_timestamp
from payroll_it_year y,
    (values (0, 400000, 0), (400000, 800000, 5), (800000, 1200000, 10), (1200000, 1600000, 15),
            (1600000, 2000000, 20), (2000000, 2400000, 25), (2400000, cast(null as numeric), 30))
        as v(min_income, max_income, pct)
where y.financial_year = '2026-27' and y.regime = 'NEW';

insert into payroll_it_surcharge (financial_year_id, threshold_income, surcharge_percent, is_active, created_by,
    created_date, updated_by, updated_date)
select y.id, v.threshold, v.pct, true, 'SYSTEM', current_timestamp, 'SYSTEM', current_timestamp
from payroll_it_year y,
    (values (5000000, 10), (10000000, 15), (20000000, 25)) as v(threshold, pct)
where y.financial_year = '2026-27' and y.regime = 'NEW';

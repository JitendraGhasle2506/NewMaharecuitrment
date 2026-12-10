package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Keep the one-to-one conversion link, including when the tax invoice is soft-deleted. */
public class V178__preserve_proforma_tax_invoice_link extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    with prior_conversions as (
                        select distinct on (p.id) p.id as proforma_id, t.id as tax_id
                        from employee_tax_invoice t
                        join employee_proforma_invoice p
                          on cast(p.id as text) = split_part(t.generation_token, '-', 2)
                        where p.tax_invoice_id is null
                          and t.generation_token in ('PI-' || p.id, 'PI-' || p.id || '-deleted-' || t.id)
                        order by p.id, t.deleted_on nulls first, t.id desc
                    )
                    update employee_proforma_invoice p
                    set tax_invoice_id = c.tax_id
                    from prior_conversions c
                    where p.id = c.proforma_id
                    """);
            statement.execute("""
                    do $migration$
                    begin
                        if not exists (
                            select 1
                            from pg_catalog.pg_constraint
                            where conrelid = 'employee_proforma_invoice'::regclass
                              and conname = 'fk_proforma_converted_tax_invoice'
                        ) then
                            alter table employee_proforma_invoice
                                add constraint fk_proforma_converted_tax_invoice
                                foreign key (tax_invoice_id) references employee_tax_invoice (id);
                        end if;
                    end;
                    $migration$
                    """);
            statement.execute("""
                    create unique index if not exists uk_proforma_converted_tax_invoice
                    on employee_proforma_invoice (tax_invoice_id) where tax_invoice_id is not null
                    """);
        }
    }
}

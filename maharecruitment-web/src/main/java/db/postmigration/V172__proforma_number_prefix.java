package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Proforma invoice numbers now start with PI- instead of P-. */
public class V172__proforma_number_prefix extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("update employee_proforma_invoice set pi_number = 'PI-' || substr(pi_number, 3) "
                    + "where pi_number like 'P-%'");
        }
    }
}

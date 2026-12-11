package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * PF employer is 12% of BASIC + DA with no 3000 cap in the rule. The "PF min 3000" tick on the component screens
 * sets 3000 for an employee when wanted. Only rules still holding the old capped formula are changed.
 */
public class V182__pf_employer_formula_twelve_percent extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("update payroll_structure_rule set formula = '0.12 * (BASIC + DA)' "
                    + "where calc_method = 'FORMULA' "
                    + "and replace(upper(formula), ' ', '') = 'MIN(0.12*(BASIC+DA),3000)' "
                    + "and component_id in (select id from payroll_component where upper(code) = 'PF_ER')");
        }
    }
}

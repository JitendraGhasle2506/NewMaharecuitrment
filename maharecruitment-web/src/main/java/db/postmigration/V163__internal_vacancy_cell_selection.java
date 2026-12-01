package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V163__internal_vacancy_cell_selection extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("alter table internal_vacancy_opening add column if not exists cell_id bigint references m_cell_master(cell_id)");
            statement.execute("alter table internal_vacancy_opening alter column project_id drop not null");
            statement.execute("""
                    alter table internal_vacancy_opening
                        add constraint ck_internal_vacancy_target
                            check ((project_id is null) <> (cell_id is null))
                    """);
            statement.execute("alter table recruitment_notification add column if not exists cell_id bigint references m_cell_master(cell_id)");
            statement.execute("alter table recruitment_notification alter column project_id drop not null");
            statement.execute("""
                    alter table recruitment_notification
                        add constraint ck_recruitment_notification_target
                            check ((project_id is not null and cell_id is null)
                                or (project_id is null and cell_id is not null
                                    and internal_vacancy_opening_id is not null))
                    """);
        }
    }
}

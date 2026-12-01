package db.postmigration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.DriverManager;
import java.sql.SQLException;

import org.flywaydb.core.api.migration.Context;
import org.junit.jupiter.api.Test;

class V163InternalVacancyCellSelectionTest {

    @Test
    void preservesProjectRowsAndAllowsCellOnlyInternalVacancies() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:vacancy_cell_selection;MODE=PostgreSQL");
                var statement = connection.createStatement()) {
            statement.execute("create table m_cell_master (cell_id bigint primary key)");
            statement.execute("create table internal_vacancy_opening (project_id bigint not null)");
            statement.execute("""
                    create table recruitment_notification (
                        internal_vacancy_opening_id bigint, project_id bigint not null)
                    """);
            statement.execute("insert into m_cell_master values (10)");
            statement.execute("insert into internal_vacancy_opening values (10)");
            statement.execute("insert into recruitment_notification values (null, 10)");

            Context context = mock(Context.class);
            when(context.getConnection()).thenReturn(connection);
            new V163__internal_vacancy_cell_selection().migrate(context);

            statement.execute("insert into internal_vacancy_opening (cell_id) values (10)");
            statement.execute("insert into recruitment_notification (internal_vacancy_opening_id, cell_id) values (1, 10)");
            assertThatThrownBy(() -> statement.execute(
                    "insert into internal_vacancy_opening (project_id, cell_id) values (10, 10)"))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.execute(
                    "insert into recruitment_notification (cell_id) values (10)"))
                    .isInstanceOf(SQLException.class);
        }
    }
}

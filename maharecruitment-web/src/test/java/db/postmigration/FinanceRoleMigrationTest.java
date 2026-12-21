package db.postmigration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.DriverManager;
import java.sql.SQLException;

import org.flywaydb.core.api.migration.Context;
import org.junit.jupiter.api.Test;

class FinanceRoleMigrationTest {
    @Test
    void renamesInPlaceAndAcceptsAlreadyMigratedDatabases() throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:");
                var statement = connection.createStatement()) {
            var context = mock(Context.class);
            when(context.getConnection()).thenReturn(connection);
            var migration = new V192__rename_auditor_role_to_finance();
            statement.execute("create table roles (id bigint primary key, name varchar(64))");
            statement.execute("insert into roles values (14, 'ROLE_AUDITOR'), (15, 'ROLE_HR')");
            migration.migrate(context);
            migration.migrate(context);
            try (var rows = statement.executeQuery("select name from roles order by id")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("ROLE_FINANCE");
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("ROLE_HR");
                assertThat(rows.next()).isFalse();
            }
            statement.execute("insert into roles values (16, 'ROLE_AUDITOR')");
            assertThatThrownBy(() -> migration.migrate(context))
                    .isInstanceOf(SQLException.class).hasMessageContaining("Conflicting");
        }
    }
}

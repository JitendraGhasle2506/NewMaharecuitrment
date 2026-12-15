package db.postmigration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.DriverManager;
import java.util.List;
import org.flywaydb.core.api.migration.Context;
import org.junit.jupiter.api.Test;

class V189InternalInterviewRatingsTest {
    @Test
    void addsRatingsToBothTablesWithoutChangingExistingScores() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:ratings;MODE=PostgreSQL");
             var statement = connection.createStatement()) {
            var tables = List.of("internal_vacancy_panel_assessment", "recruitment_assessment_feedback");
            for (String table : tables) {
                statement.execute("create table " + table + " (legacy_score integer)");
                statement.execute("insert into " + table + " values (15)");
            }
            var context = mock(Context.class);
            when(context.getConnection()).thenReturn(connection);
            var migration = new V189__internal_interview_ratings();
            migration.migrate(context);
            migration.migrate(context);
            for (String table : tables) {
                try (var result = statement.executeQuery("select * from " + table)) {
                    assertThat(result.next()).isTrue();
                    assertThat(result.getInt("legacy_score")).isEqualTo(15);
                    assertThat(result.getMetaData().getColumnCount()).isEqualTo(8);
                    assertThat(result.getObject("rating_education")).isNull();
                }
            }
        }
    }
}

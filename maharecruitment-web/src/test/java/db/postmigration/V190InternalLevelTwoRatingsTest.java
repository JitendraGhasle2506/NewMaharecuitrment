package db.postmigration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.DriverManager;
import org.flywaydb.core.api.migration.Context;
import org.junit.jupiter.api.Test;

class V190InternalLevelTwoRatingsTest {
    @Test
    void preservesOldFeedbackAndAllowsSevenRatingInserts() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:l2ratings;MODE=PostgreSQL");
             var statement = connection.createStatement()) {
            statement.execute("""
                    create table recruitment_internal_level_two_feedback (
                        communication_skill_marks integer not null, technical_skill_marks integer not null,
                        leadership_quality_marks integer not null, relevant_experience_marks integer not null,
                        interviewer_grade varchar not null, recommendation_status varchar not null)
                    """);
            statement.execute("insert into recruitment_internal_level_two_feedback values (3,4,4,5,'A','RECOMMENDED')");
            var context = mock(Context.class);
            when(context.getConnection()).thenReturn(connection);
            var migration = new V190__internal_level_two_ratings();
            migration.migrate(context);
            migration.migrate(context);
            statement.execute("""
                    insert into recruitment_internal_level_two_feedback
                        (rating_education, rating_communication_skills, rating_learning_ability,
                         rating_functional_ability, rating_domain_knowledge, rating_team_work,
                         rating_leadership_qualities) values (0,4,3,4,3,4,3)
                    """);
            try (var rows = statement.executeQuery("select * from recruitment_internal_level_two_feedback order by technical_skill_marks nulls last")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt("technical_skill_marks")).isEqualTo(4);
                assertThat(rows.getObject("rating_education")).isNull();
                assertThat(rows.next()).isTrue();
                assertThat(rows.getObject("rating_education")).isEqualTo(0);
            }
        }
    }
}

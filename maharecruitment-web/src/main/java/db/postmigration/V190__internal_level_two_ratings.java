package db.postmigration;

import java.util.List;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V190__internal_level_two_ratings extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        String table = "recruitment_internal_level_two_feedback";
        try (var statement = context.getConnection().createStatement()) {
            for (String column : List.of("rating_education", "rating_communication_skills",
                    "rating_learning_ability", "rating_functional_ability", "rating_domain_knowledge",
                    "rating_team_work", "rating_leadership_qualities")) {
                statement.execute("alter table " + table + " add column if not exists " + column + " integer");
            }
            // V31 required every legacy mark, grade and recommendation on insert.
            for (String column : List.of("communication_skill_marks", "technical_skill_marks",
                    "leadership_quality_marks", "relevant_experience_marks", "interviewer_grade", "recommendation_status")) {
                statement.execute("alter table " + table + " alter column " + column + " drop not null");
            }
        }
    }
}

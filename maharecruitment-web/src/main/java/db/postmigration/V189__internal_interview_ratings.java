package db.postmigration;

import java.util.List;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V189__internal_interview_ratings extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        try (var statement = context.getConnection().createStatement()) {
            for (String table : List.of("recruitment_assessment_feedback", "internal_vacancy_panel_assessment")) {
                for (String column : List.of("rating_education", "rating_communication_skills",
                        "rating_learning_ability", "rating_functional_ability", "rating_domain_knowledge",
                        "rating_team_work", "rating_leadership_qualities")) {
                    statement.execute("alter table " + table + " add column if not exists " + column + " integer");
                }
            }
        }
    }
}

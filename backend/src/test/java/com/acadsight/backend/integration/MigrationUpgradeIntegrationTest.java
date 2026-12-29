package com.acadsight.backend.integration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Upgrades a V1 schema holding data to the latest version, in a throw-away schema of the test database. */
@SpringBootTest
class MigrationUpgradeIntegrationTest {

    private static final String SCHEMA = "upgrade_test";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void dropSchema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    @Test
    void existingDataSurvivesAndIsBackFilled() {
        flyway("1").migrate();

        jdbc.execute("""
                INSERT INTO upgrade_test.schools (created_at, address, name) VALUES (now(), 'Madurai', 'Old School');
                INSERT INTO upgrade_test.academic_years (school_id, start_year, end_year, start_date, end_date, created_at)
                    VALUES (1, 2026, 2027, '2026-06-01', '2027-04-30', now());
                INSERT INTO upgrade_test.school_classes (school_id, name) VALUES (1, 'Class 5');
                INSERT INTO upgrade_test.class_sections (school_class_id, academic_year_id, name) VALUES (1, 1, 'A');
                INSERT INTO upgrade_test.subjects (school_id, name) VALUES (1, 'Maths');
                INSERT INTO upgrade_test.users (school_id, full_name, email, password_hash, active, created_at, updated_at)
                    VALUES (1, 'T', ' Mixed@Example.com ', 'h', true, now(), now());
                INSERT INTO upgrade_test.teacher_profiles (user_id, employee_number) VALUES (1, '  ');
                INSERT INTO upgrade_test.teacher_assignments (teacher_profile_id, subject_id, class_section_id)
                    VALUES (1, 1, 1);
                INSERT INTO upgrade_test.class_teacher_assignments (teacher_profile_id, class_section_id)
                    VALUES (1, 1);
                """);

        flyway("latest").migrate();

        assertThat(jdbc.queryForObject("select email from upgrade_test.users", String.class))
                .isEqualTo("mixed@example.com");
        assertThat(jdbc.queryForObject("select school_id from upgrade_test.teacher_profiles", Long.class))
                .isEqualTo(1L);
        assertThat(jdbc.queryForObject("select employee_number from upgrade_test.teacher_profiles", String.class))
                .isNull();
        for (String table : new String[] {"teacher_assignments", "class_teacher_assignments"}) {
            assertThat(jdbc.queryForObject("select start_date from upgrade_test." + table, LocalDate.class))
                    .isEqualTo(LocalDate.of(2026, 6, 1));
        }
    }

    private Flyway flyway(String target) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .schemas(SCHEMA)
                .defaultSchema(SCHEMA)
                .target(target)
                .load();
    }
}

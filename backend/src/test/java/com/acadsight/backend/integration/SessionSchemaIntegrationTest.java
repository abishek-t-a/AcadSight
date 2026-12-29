package com.acadsight.backend.integration;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.Statement;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The Flyway copy of the session tables must match the schema shipped with the resolved library. */
class SessionSchemaIntegrationTest extends IntegrationTestBase {

    @Test
    void migrationMatchesTheLibrarySchema() {
        jdbc.execute("DROP SCHEMA IF EXISTS session_ref CASCADE");
        jdbc.execute("CREATE SCHEMA session_ref");
        try {
            jdbc.execute((ConnectionCallback<Void>) connection -> {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("SET search_path TO session_ref");
                    try {
                        ScriptUtils.executeSqlScript(connection,
                                new ClassPathResource("org/springframework/session/jdbc/schema-postgresql.sql"));
                    } finally {
                        statement.execute("RESET search_path");
                    }
                }
                return null;
            });
            assertThat(columns("public")).isEqualTo(columns("session_ref"));
            assertThat(indexes("public")).isEqualTo(indexes("session_ref"));
        } finally {
            jdbc.execute("DROP SCHEMA session_ref CASCADE");
        }
    }

    private List<String> columns(String schema) {
        return jdbc.queryForList("select concat_ws('|', table_name, column_name, data_type, "
                + "character_maximum_length, is_nullable) from information_schema.columns "
                + "where table_schema = ? and table_name like 'spring_session%' order by 1", String.class, schema);
    }

    private List<String> indexes(String schema) {
        return jdbc.queryForList("select tablename || ' ' || case when indexdef like '%UNIQUE%' then 'unique ' "
                + "else '' end || substring(indexdef from '\\(.*\\)') from pg_indexes "
                + "where schemaname = ? and tablename like 'spring_session%' order by 1", String.class, schema);
    }
}

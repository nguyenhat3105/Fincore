package com.nguyencongnhat.fincore.migration;

import java.util.Map;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;

/** Minimal one-shot entry point used by the ECS migration task before a service rollout. */
public final class DatabaseMigrationApplication {
    private DatabaseMigrationApplication() {}

    public static void main(String[] args) {
        MigrateResult result = migrate(System.getenv());
        System.out.printf(
                "Database migration completed: schema=%s, migrations=%d%n",
                result.schemaName, result.migrationsExecuted);
    }

    static MigrateResult migrate(Map<String, String> environment) {
        String url = required(environment, "FINCORE_DB_URL");
        String username = required(environment, "FINCORE_DB_USERNAME");
        String password = required(environment, "FINCORE_DB_PASSWORD");

        return Flyway.configure()
                .dataSource(url, username, password)
                .createSchemas(true)
                .defaultSchema("fincore")
                .schemas("fincore")
                .cleanDisabled(true)
                .validateMigrationNaming(true)
                .load()
                .migrate();
    }

    static String required(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required");
        }
        return value;
    }
}

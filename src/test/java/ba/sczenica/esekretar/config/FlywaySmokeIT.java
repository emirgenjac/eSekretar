package ba.sczenica.esekretar.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

/**
 * Smoke: Flyway V1/V2 i view na MySQL 8.
 * CI postavlja DB_URL i tada je pad obavezan. Lokalno, bez baze, test se preskace.
 */
class FlywaySmokeIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    @Test
    void migracijeSeedIView() throws Exception {
        String url = env("DB_URL", DEFAULT_URL);
        String user = env("DB_USER", "esekretar");
        String password = env("DB_PASSWORD", "esekretar");
        boolean required = System.getenv("DB_URL") != null;

        if (!canConnect(url, user, password)) {
            if (required) {
                fail("MySQL nije dostupan: " + url);
            }
            abort("MySQL nije dostupan, IT preskocen: " + url);
        }

        Flyway.configure()
                .dataSource(url, user, password)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load()
                .migrate();

        try (Connection connection = DriverManager.getConnection(url, user, password);
             Statement statement = connection.createStatement()) {
            try (ResultSet users = statement.executeQuery("SELECT COUNT(*) FROM korisnik")) {
                assertTrue(users.next());
                assertTrue(users.getInt(1) >= 1, "seed korisnik");
            }
            try (ResultSet view = statement.executeQuery("SELECT COUNT(*) FROM v_student_pregled")) {
                assertTrue(view.next());
            }
        }
    }

    private static boolean canConnect(String url, String user, String password) {
        try (Connection connection = DriverManager.getConnection(url, user, password)) {
            return connection.isValid(3);
        } catch (SQLException ex) {
            return false;
        }
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value;
    }
}

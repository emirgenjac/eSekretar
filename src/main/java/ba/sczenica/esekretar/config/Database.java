package ba.sczenica.esekretar.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

/**
 * HikariCP pool + Flyway migracije. Transakcije: {@link #inTransaction(SqlWork)}.
 */
public final class Database implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(Database.class);

    @FunctionalInterface
    public interface SqlWork<T> {
        T execute(Connection connection) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlRunnable {
        void run(Connection connection) throws SQLException;
    }

    private final HikariDataSource dataSource;
    private final AppConfig config;

    public Database(AppConfig config) {
        this.config = Objects.requireNonNull(config, "config");
        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl(config.dbUrl());
        hikari.setUsername(config.dbUser());
        hikari.setPassword(config.dbPassword());
        hikari.setMaximumPoolSize(config.poolSize());
        hikari.setPoolName("eSekretarPool");
        hikari.setAutoCommit(true);
        this.dataSource = new HikariDataSource(hikari);
    }

    public DataSource dataSource() {
        return dataSource;
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public void migrate() {
        if (!config.flywayEnabled()) {
            log.warn("Flyway je isključen (flyway.enabled=false)");
            return;
        }
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load()
                .migrate();
        log.info("Flyway migracije završene");
    }

    public <T> T inTransaction(SqlWork<T> work) throws SQLException {
        Connection connection = dataSource.getConnection();
        boolean previousAutoCommit = connection.getAutoCommit();
        try {
            connection.setAutoCommit(false);
            T result = work.execute(connection);
            connection.commit();
            return result;
        } catch (Exception ex) {
            connection.rollback();
            if (ex instanceof SQLException sqlEx) {
                throw sqlEx;
            }
            throw new SQLException("Transakcija nije uspjela", ex);
        } finally {
            connection.setAutoCommit(previousAutoCommit);
            connection.close();
        }
    }

    public void inTransaction(SqlRunnable work) throws SQLException {
        inTransaction(connection -> {
            work.run(connection);
            return null;
        });
    }

    @Override
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            log.info("HikariCP pool zatvoren");
        }
    }
}

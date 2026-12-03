package ba.sczenica.esekretar.util;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;
import javax.sql.DataSource;

/**
 * Transakcije po UML-u D-03 (NFR-05): unutar {@link #inTransaction} svi DAO-i dijele istu
 * konekciju (ThreadLocal), pa je commit ili rollback zajednički. Van transakcije DAO uzima
 * i vraća svoju konekciju iz HikariCP poola ({@code Database.dataSource()}).
 */
public class TransactionManager {
    private final DataSource dataSource;
    private final ThreadLocal<Connection> trenutna = new ThreadLocal<>();

    public TransactionManager(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public <R> R inTransaction(Supplier<R> posao) {
        if (trenutna.get() != null) {
            return posao.get();
        }
        try (Connection c = dataSource.getConnection()) {
            c.setAutoCommit(false);
            trenutna.set(c);
            try {
                R r = posao.get();
                c.commit();
                return r;
            } catch (RuntimeException | Error e) {
                // I Error mora na rollback: setAutoCommit(true) u finally bi inače potvrdio pola posla.
                c.rollback();
                throw e;
            } finally {
                trenutna.remove();
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void inTransaction(Runnable posao) {
        inTransaction(() -> {
            posao.run();
            return null;
        });
    }

    public Connection getConnection() throws SQLException {
        Connection c = trenutna.get();
        return c != null ? c : dataSource.getConnection();
    }

    public void release(Connection c) throws SQLException {
        if (c != trenutna.get()) {
            c.close();
        }
    }
}

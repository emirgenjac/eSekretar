package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Osnova JDBC DAO-a po UML-u D-03. Konekciju uzima preko {@link TransactionManager}-a,
 * pa DAO pozivi unutar servisne transakcije idu kroz istu konekciju. Samo PreparedStatement.
 */
public abstract class JdbcBaseDao<T> {
    protected final TransactionManager tx;

    protected JdbcBaseDao(TransactionManager tx) {
        this.tx = tx;
    }

    protected abstract T mapRow(ResultSet rs) throws SQLException;

    /** Mapira redove ResultSet-a u bilo koji tip (npr. pregledi iz JOIN upita). */
    @FunctionalInterface
    protected interface RowMapper<R> {
        R map(ResultSet rs) throws SQLException;
    }

    protected List<T> query(String sql, Object... params) {
        return queryMap(sql, this::mapRow, params);
    }

    /** Kao query, ali s posebnim mapperom; za upite koji ne vraćaju entitet T. */
    protected <R> List<R> queryMap(String sql, RowMapper<R> mapper, Object... params) {
        Connection c = null;
        try {
            c = tx.getConnection();
            try (PreparedStatement ps = prepare(c, sql, false, params); ResultSet rs = ps.executeQuery()) {
                List<R> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapper.map(rs));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        } finally {
            release(c);
        }
    }

    protected Optional<T> queryOne(String sql, Object... params) {
        List<T> lista = query(sql, params);
        return lista.isEmpty() ? Optional.empty() : Optional.of(lista.getFirst());
    }

    protected int update(String sql, Object... params) {
        Connection c = null;
        try {
            c = tx.getConnection();
            try (PreparedStatement ps = prepare(c, sql, false, params)) {
                return ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        } finally {
            release(c);
        }
    }

    protected Long insertAndGetId(String sql, Object... params) {
        Connection c = null;
        try {
            c = tx.getConnection();
            try (PreparedStatement ps = prepare(c, sql, true, params)) {
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    return rs.getLong(1);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        } finally {
            release(c);
        }
    }

    private PreparedStatement prepare(Connection c, String sql, boolean kljucevi, Object... params) throws SQLException {
        PreparedStatement ps = kljucevi
                ? c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)
                : c.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
        return ps;
    }

    private void release(Connection c) {
        if (c != null) {
            try {
                tx.release(c);
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}

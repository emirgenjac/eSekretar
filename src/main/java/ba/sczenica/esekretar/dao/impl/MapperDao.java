package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * JdbcBaseDao za pomoćne upite koji ne vraćaju glavni entitet DAO-a (broj, tekst, drugi model).
 * Metode query/update/insertAndGetId su protected, pa ih zovu DAO-i iz ovog paketa.
 */
final class MapperDao<T> extends JdbcBaseDao<T> {

    @FunctionalInterface
    interface Mapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private final Mapper<T> mapper;

    MapperDao(TransactionManager tx, Mapper<T> mapper) {
        super(tx);
        this.mapper = mapper;
    }

    @Override
    protected T mapRow(ResultSet rs) throws SQLException {
        return mapper.map(rs);
    }
}

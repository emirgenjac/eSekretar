package ba.sczenica.esekretar.util;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/** NFR-05: posao koji pukne ne smije ostaviti pola upisa. */
class TransactionManagerTest {

    @Test
    void errorRadiRollbackPrijeVracanjaAutocommita() throws SQLException {
        DataSource ds = mock(DataSource.class);
        Connection c = mock(Connection.class);
        when(ds.getConnection()).thenReturn(c);
        TransactionManager tx = new TransactionManager(ds);

        assertThrows(AssertionError.class, () -> tx.inTransaction(() -> {
            throw new AssertionError("pad usred posla");
        }));

        InOrder redoslijed = inOrder(c);
        redoslijed.verify(c).rollback();
        redoslijed.verify(c).setAutoCommit(true);
        verify(c, never()).commit();
    }

    @Test
    void runtimeExceptionRadiRollback() throws SQLException {
        DataSource ds = mock(DataSource.class);
        Connection c = mock(Connection.class);
        when(ds.getConnection()).thenReturn(c);

        assertThrows(IllegalStateException.class, () -> new TransactionManager(ds).inTransaction(() -> {
            throw new IllegalStateException("x");
        }));

        verify(c).rollback();
        verify(c, never()).commit();
    }
}

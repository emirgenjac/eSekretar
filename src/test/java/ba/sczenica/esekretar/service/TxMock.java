package ba.sczenica.esekretar.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;

import ba.sczenica.esekretar.util.TransactionManager;
import java.util.function.Supplier;

/** Mock TransactionManager koji samo izvrši posao (bez baze). */
final class TxMock {

    private TxMock() {
    }

    @SuppressWarnings("unchecked")
    static void izvrsava(TransactionManager tx) {
        lenient().when(tx.inTransaction(any(Supplier.class)))
                .thenAnswer(i -> ((Supplier<Object>) i.getArgument(0)).get());
        lenient().doAnswer(i -> {
            ((Runnable) i.getArgument(0)).run();
            return null;
        }).when(tx).inTransaction(any(Runnable.class));
    }
}

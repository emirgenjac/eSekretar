package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.NotifikacijaDao;
import ba.sczenica.esekretar.model.Notifikacija;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotifikacijaServiceTest {

    @Mock
    private NotifikacijaDao notifikacijaDao;

    private NotifikacijaService servis;

    @BeforeEach
    void setUp() {
        servis = new NotifikacijaService(notifikacijaDao);
    }

    @Test
    void istiTipSeNeDupliraDokJeNeprocitan() {
        when(notifikacijaDao.aktivnaPoTipu("BACKUP_ZASTARIO")).thenReturn(Optional.empty());
        AtomicReference<Notifikacija> toast = new AtomicReference<>();
        servis.dodajSlusaca(toast::set);

        servis.objavi("BACKUP_ZASTARIO", "Backup", "Nema backupa.");

        ArgumentCaptor<Notifikacija> nova = ArgumentCaptor.forClass(Notifikacija.class);
        verify(notifikacijaDao).insert(nova.capture());
        assertEquals("BACKUP_ZASTARIO", nova.getValue().getTip());
        assertSame(nova.getValue(), toast.get());

        Notifikacija postojeca = nova.getValue();
        postojeca.setId(8L);
        when(notifikacijaDao.aktivnaPoTipu("BACKUP_ZASTARIO")).thenReturn(Optional.of(postojeca));
        servis.objavi("BACKUP_ZASTARIO", "Backup", "Star 9 dana.");

        verify(notifikacijaDao).izmijeniTekst(8L, "Backup", "Star 9 dana.");
        assertEquals("Star 9 dana.", toast.get().getPoruka());
    }

    @Test
    void uklanjanjeOznacavaProcitanoINeSaljeToast() {
        AtomicReference<Notifikacija> toast = new AtomicReference<>(new Notifikacija());
        servis.dodajSlusaca(toast::set);

        servis.ukloni("BACKUP_ZASTARIO");

        verify(notifikacijaDao).oznaciProcitanePoTipu("BACKUP_ZASTARIO");
        assertNull(toast.get());
    }

    @Test
    void brisanjeUklanjaObavijestINeSaljeToast() {
        AtomicReference<Notifikacija> toast = new AtomicReference<>(new Notifikacija());
        servis.dodajSlusaca(toast::set);

        servis.obrisi(4L);

        verify(notifikacijaDao).obrisi(4L);
        assertNull(toast.get());
    }
}

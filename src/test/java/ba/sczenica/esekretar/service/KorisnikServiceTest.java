package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.KorisnikDao;
import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.util.PasswordUtil;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KorisnikServiceTest {

    @Mock
    private KorisnikDao korisnikDao;
    @Mock
    private PasswordUtil lozinke;

    private Session session;
    private KorisnikService servis;
    private Korisnik admin;

    @BeforeEach
    void setUp() {
        session = new Session();
        servis = new KorisnikService(korisnikDao, lozinke, session);
        admin = nalog(1L, "admin@sczenica.ba", true);
    }

    @Test
    void noviNalogDobijaHashITraziPromjenuLozinke() {
        when(korisnikDao.findByEmail("sekretarica@sczenica.ba")).thenReturn(Optional.empty());
        when(lozinke.hash("lozinka1")).thenReturn("HASH");

        servis.sacuvaj(null, " sekretarica@sczenica.ba ", " Tehnička sekretarica ", "lozinka1", "lozinka1", true);

        ArgumentCaptor<Korisnik> c = ArgumentCaptor.forClass(Korisnik.class);
        verify(korisnikDao).insert(c.capture());
        assertEquals("sekretarica@sczenica.ba", c.getValue().getEmail());
        assertEquals("Tehnička sekretarica", c.getValue().getPrikaznoIme());
        assertEquals("HASH", c.getValue().getLozinkaHash());
        assertTrue(c.getValue().isAktivan());
        assertTrue(c.getValue().isMoraPromijenitiLozinku());
    }

    @Test
    void zauzetEmailIKratkaLozinkaSeOdbijaju() {
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(admin));

        assertThrows(PoslovnoPraviloException.class,
                () -> servis.sacuvaj(null, "admin@sczenica.ba", "Drugi", "lozinka1", "lozinka1", true));
        assertThrows(ValidacijaException.class,
                () -> servis.sacuvaj(null, "novi@sczenica.ba", "Novi", "kratka", "kratka", true));
        verify(korisnikDao, never()).insert(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void izmjenaBezLozinkeCuvaHash() {
        when(korisnikDao.findById(1L)).thenReturn(Optional.of(admin));
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(admin));

        servis.sacuvaj(1L, "admin@sczenica.ba", "Administrator", "", "", true);

        assertEquals("HASH", admin.getLozinkaHash());
        assertFalse(admin.isMoraPromijenitiLozinku());
        verify(lozinke, never()).hash(org.mockito.ArgumentMatchers.any());
        verify(korisnikDao).updateNalog(admin);
    }

    @Test
    void resetLozinkeSkidaBlokaduITraziPromjenu() {
        admin.setNeuspjesnePrijave(4);
        admin.setMoraPromijenitiLozinku(false);
        when(korisnikDao.findById(1L)).thenReturn(Optional.of(admin));
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(admin));
        when(lozinke.provjeri("nova-lozinka", "HASH")).thenReturn(false);
        when(lozinke.hash("nova-lozinka")).thenReturn("NOVI");

        servis.sacuvaj(1L, "admin@sczenica.ba", "Administrator", "nova-lozinka", "nova-lozinka", true);

        assertEquals("NOVI", admin.getLozinkaHash());
        assertTrue(admin.isMoraPromijenitiLozinku());
        assertEquals(0, admin.getNeuspjesnePrijave());
    }

    @Test
    void posljednjiAktivniIVlastitiNalogSeNeGase() {
        when(korisnikDao.findById(1L)).thenReturn(Optional.of(admin));
        when(korisnikDao.findAll()).thenReturn(List.of(admin));
        session.otvori(admin, null);

        assertEquals("Ne možeš deaktivirati nalog kojim si prijavljen.",
                assertThrows(PoslovnoPraviloException.class,
                        () -> servis.sacuvaj(1L, "admin@sczenica.ba", "Administrator", "", "", false)).getMessage());

        session.zatvori();
        assertEquals("Mora ostati bar jedan aktivan nalog.",
                assertThrows(PoslovnoPraviloException.class,
                        () -> servis.sacuvaj(1L, "admin@sczenica.ba", "Administrator", "", "", false)).getMessage());
        verify(korisnikDao, never()).updateNalog(admin);
    }

    /** BUGOVI.md 24: provjera ostalih aktivnih naloga ide tek poslije zaključavanja svih naloga. */
    @Test
    void deaktivacijaPrvoZakljucaNalogePaProvjerava() {
        Korisnik drugi = nalog(2L, "sekretarica@sczenica.ba", true);
        when(korisnikDao.findById(2L)).thenReturn(Optional.of(drugi));
        when(korisnikDao.findAll()).thenReturn(List.of(admin, drugi));
        when(korisnikDao.findByEmail("sekretarica@sczenica.ba")).thenReturn(Optional.of(drugi));

        servis.sacuvaj(2L, "sekretarica@sczenica.ba", "Sekretarica", "", "", false);

        InOrder redoslijed = inOrder(korisnikDao);
        redoslijed.verify(korisnikDao).zakljucajSve();
        redoslijed.verify(korisnikDao).findAll();
        redoslijed.verify(korisnikDao).updateNalog(drugi);
        assertFalse(drugi.isAktivan());
    }

    @Test
    void vlastitaLozinkaBezSesijeTraziTrenutnu() {
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(admin));
        when(lozinke.provjeri("admin", "HASH")).thenReturn(true);
        when(lozinke.provjeri("nova-lozinka", "HASH")).thenReturn(false);
        when(lozinke.hash("nova-lozinka")).thenReturn("NOVI");

        servis.promijeniVlastituLozinku("admin@sczenica.ba", "admin", "nova-lozinka", "nova-lozinka");

        assertEquals("NOVI", admin.getLozinkaHash());
        assertFalse(admin.isMoraPromijenitiLozinku());
        verify(korisnikDao).updateNalog(admin);
    }

    @Test
    void pogresnaTrenutnaLozinkaImaIstuPorukuKaoNepoznatEmail() {
        when(korisnikDao.findByEmail("nema@sczenica.ba")).thenReturn(Optional.empty());
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(admin));
        when(lozinke.provjeri("nova-lozinka", "HASH")).thenReturn(false);
        when(lozinke.provjeri("pogresno", "HASH")).thenReturn(false);

        String nepoznat = assertThrows(PoslovnoPraviloException.class,
                () -> servis.promijeniVlastituLozinku("nema@sczenica.ba", "x", "nova-lozinka", "nova-lozinka"))
                .getMessage();
        String pogresna = assertThrows(PoslovnoPraviloException.class,
                () -> servis.promijeniVlastituLozinku("admin@sczenica.ba", "pogresno", "nova-lozinka", "nova-lozinka"))
                .getMessage();

        assertEquals("Pogrešan e-mail ili trenutna lozinka.", nepoznat);
        assertEquals(nepoznat, pogresna);
        verify(korisnikDao, never()).updateNalog(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void prijavljeniMijenjaSvojNalogISesijaDobijaNoviHash() {
        Korisnik uSesiji = nalog(1L, "admin@sczenica.ba", true);
        session.otvori(uSesiji, null);
        when(korisnikDao.findById(1L)).thenReturn(Optional.of(admin));
        when(lozinke.provjeri("admin", "HASH")).thenReturn(true);
        when(lozinke.provjeri("nova-lozinka", "HASH")).thenReturn(false);
        when(lozinke.hash("nova-lozinka")).thenReturn("NOVI");

        servis.promijeniVlastituLozinku("neko-drugi@sczenica.ba", "admin", "nova-lozinka", "nova-lozinka");

        assertEquals("NOVI", uSesiji.getLozinkaHash());
        assertFalse(uSesiji.isMoraPromijenitiLozinku());
        verify(korisnikDao, never()).findByEmail("neko-drugi@sczenica.ba");
    }

    private static Korisnik nalog(Long id, String email, boolean aktivan) {
        Korisnik k = new Korisnik();
        k.setId(id);
        k.setEmail(email);
        k.setPrikaznoIme("Administrator");
        k.setLozinkaHash("HASH");
        k.setAktivan(aktivan);
        return k;
    }
}

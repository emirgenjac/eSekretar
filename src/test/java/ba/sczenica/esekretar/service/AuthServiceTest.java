package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.KorisnikDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.util.PasswordUtil;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final LocalDateTime SAD = LocalDateTime.of(2026, 12, 3, 17, 0);
    private static final Clock CLOCK = Clock.fixed(
            SAD.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());

    @Mock
    private KorisnikDao korisnikDao;
    @Mock
    private AkademskaGodinaDao godinaDao;
    @Mock
    private PasswordUtil lozinke;

    private Session session;
    private AuthService servis;
    private Korisnik korisnik;

    @BeforeEach
    void setUp() {
        session = new Session();
        servis = new AuthService(korisnikDao, godinaDao, lozinke, session, CLOCK);
        korisnik = new Korisnik();
        korisnik.setId(1L);
        korisnik.setEmail("admin@sczenica.ba");
        korisnik.setPrikaznoIme("Administrator");
        korisnik.setLozinkaHash("HASH");
        korisnik.setAktivan(true);
    }

    @Test
    void prijavaOtvaraSesijuIResetujeBrojac() {
        korisnik.setNeuspjesnePrijave(2);
        AkademskaGodina godina = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));
        godina.setId(4L);
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(korisnik));
        when(lozinke.provjeri("tajna", "HASH")).thenReturn(true);
        when(godinaDao.findAktivna()).thenReturn(Optional.of(godina));

        Korisnik prijavljen = servis.prijavi("  admin@sczenica.ba  ", "tajna");

        assertEquals(korisnik, prijavljen);
        assertTrue(session.otvorena());
        assertEquals(1L, session.korisnikId());
        assertEquals(godina, session.aktivnaGodina().orElseThrow());
        assertEquals(0, korisnik.getNeuspjesnePrijave());
        assertNull(korisnik.getZakljucanDo());
        assertEquals(SAD, korisnik.getPosljednjaPrijava());
        verify(korisnikDao).updatePrijava(korisnik);
    }

    @Test
    void pogresanEmailILozinkaImajuIstuPoruku() {
        when(korisnikDao.findByEmail("nema@sczenica.ba")).thenReturn(Optional.empty());
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(korisnik));

        String nepoznat = assertThrows(PoslovnoPraviloException.class,
                () -> servis.prijavi("nema@sczenica.ba", "x")).getMessage();
        String pogresna = assertThrows(PoslovnoPraviloException.class,
                () -> servis.prijavi("admin@sczenica.ba", "x")).getMessage();

        assertEquals("Pogrešan e-mail ili lozinka.", nepoznat);
        assertEquals(nepoznat, pogresna);
        assertFalse(session.otvorena());
        assertEquals(1, korisnik.getNeuspjesnePrijave());
    }

    @Test
    void petiPromasajZakljucavaNalog() {
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(korisnik));

        for (int i = 0; i < 4; i++) {
            assertThrows(PoslovnoPraviloException.class, () -> servis.prijavi("admin@sczenica.ba", "x"));
        }
        String poruka = assertThrows(PoslovnoPraviloException.class,
                () -> servis.prijavi("admin@sczenica.ba", "x")).getMessage();

        assertTrue(poruka.contains("03.12.2026. 17:01"));
        assertEquals(0, korisnik.getNeuspjesnePrijave());
        assertEquals(SAD.plusMinutes(1), korisnik.getZakljucanDo());
        assertFalse(session.otvorena());
    }

    @Test
    void zakljucanNalogOdbijaIIspravnuLozinku() {
        korisnik.setZakljucanDo(SAD.plusMinutes(10));
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(korisnik));

        String poruka = assertThrows(PoslovnoPraviloException.class,
                () -> servis.prijavi("admin@sczenica.ba", "tajna")).getMessage();

        assertTrue(poruka.contains("zaključan"));
        verify(lozinke, never()).provjeri("tajna", "HASH");
        verify(korisnikDao, never()).updatePrijava(korisnik);
    }

    @Test
    void isteklaBlokadaDozvoljavaPrijavu() {
        korisnik.setZakljucanDo(SAD.minusMinutes(1));
        korisnik.setNeuspjesnePrijave(4);
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(korisnik));
        when(lozinke.provjeri("tajna", "HASH")).thenReturn(true);
        when(godinaDao.findAktivna()).thenReturn(Optional.empty());

        servis.prijavi("admin@sczenica.ba", "tajna");

        assertTrue(session.otvorena());
        assertTrue(session.aktivnaGodina().isEmpty());
        assertNull(korisnik.getZakljucanDo());
        assertEquals(0, korisnik.getNeuspjesnePrijave());
    }

    @Test
    void neaktivanNalogSeNePrijavljuje() {
        korisnik.setAktivan(false);
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(korisnik));

        assertEquals("Nalog nije aktivan.",
                assertThrows(PoslovnoPraviloException.class, () -> servis.prijavi("admin@sczenica.ba", "tajna"))
                        .getMessage());
        verify(korisnikDao, never()).updatePrijava(korisnik);
    }

    @Test
    void odjavaZatvaraSesiju() {
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(korisnik));
        when(lozinke.provjeri("tajna", "HASH")).thenReturn(true);
        when(godinaDao.findAktivna()).thenReturn(Optional.empty());
        servis.prijavi("admin@sczenica.ba", "tajna");

        servis.odjavi();

        assertFalse(session.otvorena());
        assertNull(session.korisnikId());
    }

    @Test
    void promjenaLozinkeSkidaZastavicu() {
        korisnik.setMoraPromijenitiLozinku(true);
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(korisnik));
        when(lozinke.provjeri("tajna", "HASH")).thenReturn(true);
        when(lozinke.provjeri("nova-lozinka", "HASH")).thenReturn(false);
        when(lozinke.hash("nova-lozinka")).thenReturn("NOVI");
        when(godinaDao.findAktivna()).thenReturn(Optional.empty());
        servis.prijavi("admin@sczenica.ba", "tajna");

        servis.promijeniLozinku("nova-lozinka", "nova-lozinka");

        assertEquals("NOVI", korisnik.getLozinkaHash());
        assertFalse(korisnik.isMoraPromijenitiLozinku());
        verify(korisnikDao, times(2)).updatePrijava(korisnik);
    }

    @Test
    void istaIKratkaLozinkaSeOdbijaju() {
        when(korisnikDao.findByEmail("admin@sczenica.ba")).thenReturn(Optional.of(korisnik));
        when(lozinke.provjeri("tajna", "HASH")).thenReturn(true);
        when(godinaDao.findAktivna()).thenReturn(Optional.empty());
        servis.prijavi("admin@sczenica.ba", "tajna");
        when(lozinke.provjeri("tajna-duga", "HASH")).thenReturn(true);

        assertThrows(ValidacijaException.class, () -> servis.promijeniLozinku("kratka", "kratka"));
        assertThrows(ValidacijaException.class, () -> servis.promijeniLozinku("tajna-duga", "druga-duga"));
        assertThrows(ValidacijaException.class, () -> servis.promijeniLozinku("tajna-duga", "tajna-duga"));
        assertEquals("HASH", korisnik.getLozinkaHash());
    }
}

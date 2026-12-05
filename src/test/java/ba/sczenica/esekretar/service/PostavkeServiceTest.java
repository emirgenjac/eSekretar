package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.KorisnikDao;
import ba.sczenica.esekretar.dao.PostavkeDao;
import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.model.Tema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PostavkeServiceTest {

    @Mock
    private PostavkeDao postavkeDao;
    @Mock
    private KorisnikDao korisnikDao;

    private Session session;
    private PostavkeService servis;

    @BeforeEach
    void setUp() {
        session = new Session();
        servis = new PostavkeService(postavkeDao, korisnikDao, session);
    }

    @Test
    void cuvaPostavkeKojeBackupCita() {
        // Z-03: sacuvaj prvo čita stare vrijednosti za historiju promjena.
        org.mockito.Mockito.lenient().when(postavkeDao.vrijednost(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(null);
        when(postavkeDao.sacuvaj(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenReturn(1);
        when(postavkeDao.vrijednost(PostavkeService.MYSQLDUMP)).thenReturn("C:/mysql/mysqldump.exe");
        when(postavkeDao.vrijednost(PostavkeService.INTERVAL)).thenReturn("14");
        when(postavkeDao.vrijednost(PostavkeService.UPOZORENJE)).thenReturn("3");

        servis.sacuvaj(" Studentski centar ", " Crkvice ", " C:/mysql/mysqldump.exe ", " D:/backup ", "14", "3");

        verify(postavkeDao).sacuvaj(PostavkeService.USTANOVA_NAZIV, "Studentski centar");
        verify(postavkeDao).sacuvaj(PostavkeService.USTANOVA_ADRESA, "Crkvice");
        assertEquals(java.nio.file.Path.of("C:/mysql/mysqldump.exe"), servis.mysqldumpPutanja());
        assertEquals(14, servis.intervalDana());
        assertEquals(3, servis.upozorenjeNakonDana());
    }

    @Test
    void praznaPutanjaILosIntervalSeOdbijaju() {
        assertThrows(ValidacijaException.class,
                () -> servis.sacuvaj("", "adresa", "", "", "0", "7"));
        assertThrows(IllegalStateException.class, () -> servis.mysqldumpPutanja());
        verify(postavkeDao, never()).sacuvaj(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void temaSePamtiSamoZaPrijavljenog() {
        assertFalse(servis.promijeniTemu(Tema.TAMNA));
        assertEquals(Tema.SVIJETLA, servis.trenutnaTema());
        verify(korisnikDao, never()).updateTema(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());

        Korisnik korisnik = new Korisnik();
        korisnik.setId(4L);
        korisnik.setTema(Tema.SVIJETLA);
        session.otvori(korisnik, null);

        assertTrue(servis.promijeniTemu(Tema.TAMNA));
        assertEquals(Tema.TAMNA, korisnik.getTema());
        assertEquals(Tema.TAMNA, servis.trenutnaTema());
        verify(korisnikDao).updateTema(4L, Tema.TAMNA);
    }
}

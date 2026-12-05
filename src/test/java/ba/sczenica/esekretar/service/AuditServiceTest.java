package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.AuditDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.AuditFilter;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Z-03: upis u historiju promjena i pretraga. */
@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    AuditDao dao;

    Long korisnik = 7L;
    AuditService servis;

    @BeforeEach
    void setUp() {
        servis = new AuditService(dao, () -> korisnik);
    }

    @Test
    void upisujeKorisnikaIzSesije() {
        servis.zabiljezi(AkcijaAudita.DODAVANJE, PodrucjeAudita.SOBA, 5L, "  Dodana soba 12  ");
        verify(dao).insert(7L, AkcijaAudita.DODAVANJE, PodrucjeAudita.SOBA, 5L, "Dodana soba 12");
    }

    @Test
    void bezPrijaveKorisnikJeNull() {
        korisnik = null;
        servis.zabiljezi(AkcijaAudita.BACKUP, PodrucjeAudita.BACKUP, null, "Napravljen backup");
        verify(dao).insert(null, AkcijaAudita.BACKUP, PodrucjeAudita.BACKUP, null, "Napravljen backup");
    }

    @Test
    void greskaPriUpisuNeRusiPosao() {
        doThrow(new IllegalStateException("baza")).when(dao).insert(any(), any(), any(), any(), anyString());
        assertDoesNotThrow(() -> servis.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.UPLATA, 1L, "x"));
    }

    @Test
    void predugOpisSeSkrati() {
        servis.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.STUDENT, 1L, "a".repeat(1500));
        ArgumentCaptor<String> opis = ArgumentCaptor.forClass(String.class);
        verify(dao).insert(eq(7L), eq(AkcijaAudita.IZMJENA), eq(PodrucjeAudita.STUDENT), eq(1L), opis.capture());
        assertEquals(AuditService.MAX_OPIS, opis.getValue().length());
        assertTrue(opis.getValue().endsWith("…"));
    }

    @Test
    void prazanOpisPostajeCrtica() {
        assertEquals("-", AuditService.skrati("  "));
        assertEquals("-", AuditService.skrati(null));
    }

    @Test
    void imeStudentaIliRezervniTekst() {
        when(dao.imeStudentaZaPrijavu(3L)).thenReturn(Optional.of("Hodžić Amra"));
        when(dao.imeStudentaZaPrijavu(4L)).thenReturn(Optional.empty());
        when(dao.imeStudenta(9L)).thenThrow(new IllegalStateException("baza"));
        assertEquals("Hodžić Amra", servis.studentPrijave(3L));
        assertEquals("prijava 4", servis.studentPrijave(4L));
        assertEquals("student 9", servis.student(9L));
    }

    @Test
    void pretragaSaLimitom() {
        AuditFilter f = new AuditFilter(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5),
                PodrucjeAudita.UPLATA, null, "Hodžić");
        when(dao.pretrazi(f, AuditService.MAX_REDOVA)).thenReturn(List.of());
        assertEquals(List.of(), servis.pretrazi(f));
    }

    @Test
    void odPoslijeDoJeGreska() {
        AuditFilter f = new AuditFilter(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 1), null, null, null);
        assertThrows(ValidacijaException.class, () -> servis.pretrazi(f));
        verify(dao, never()).pretrazi(any(), anyInt());
    }

    @Test
    void nullFilterZnaciSve() {
        servis.pretrazi(null);
        verify(dao).pretrazi(AuditFilter.svi(), AuditService.MAX_REDOVA);
    }

    @Test
    void nistaNeRadiNista() {
        assertDoesNotThrow(() -> Audit.NISTA.zabiljezi(AkcijaAudita.BRISANJE, PodrucjeAudita.SOBA, 1L, "x"));
    }
}

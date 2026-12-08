package ba.sczenica.esekretar.query;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ba.sczenica.esekretar.service.ValidacijaException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** FR-16: SQL se gradi samo iz whitelista, a unos ide u parametre. */
class QueryBuilderTest {

    @Test
    void koloneIGodinaSuFiksne() {
        UpitSql upit = QueryBuilder.sastavi(new DefinicijaUpita(
                List.of(KolonaUpita.PREZIME, KolonaUpita.IME), List.of()), 7L);

        assertEquals("""
                SELECT prezime, ime FROM v_student_pregled WHERE akademska_godina_id = ? \
                ORDER BY prezime, ime, prijava_id""", upit.sql());
        assertEquals(List.of(7L), upit.parametri());
    }

    @Test
    void unosNeUlaziUSql() {
        String napad = "x' OR 1=1; DROP TABLE student; --";
        UpitSql upit = QueryBuilder.sastavi(new DefinicijaUpita(
                List.of(KolonaUpita.PREZIME, KolonaUpita.DUG),
                List.of(FilterUpita.jedan(KolonaUpita.PREZIME, OperatorUpita.SADRZI, napad))), 1L);

        assertFalse(upit.sql().contains(napad));
        assertFalse(upit.sql().toLowerCase().contains("drop"));
        assertFalse(upit.sql().contains(";"));
        assertTrue(upit.sql().contains("prezime LIKE ? ESCAPE '!'"));
        assertEquals("%" + QueryBuilder.escapeLike(napad) + "%", upit.parametri().get(1));
    }

    @Test
    void likeZnakoviSeEscapeuju() {
        UpitSql upit = QueryBuilder.sastavi(new DefinicijaUpita(
                List.of(KolonaUpita.IME),
                List.of(FilterUpita.jedan(KolonaUpita.IME, OperatorUpita.POCINJE, "100%_a"))), 1L);

        assertEquals("100!%!_a%", upit.parametri().get(1));
    }

    @Test
    void brojDatumIDaNePostajuParametri() {
        UpitSql upit = QueryBuilder.sastavi(new DefinicijaUpita(
                List.of(KolonaUpita.DUG, KolonaUpita.DATUM_PRIJAVE),
                List.of(
                        FilterUpita.jedan(KolonaUpita.DUG, OperatorUpita.VECE, "0"),
                        FilterUpita.izmedju(KolonaUpita.DATUM_PRIJAVE, "1.10.2026", "2026-12-01"),
                        FilterUpita.jedan(KolonaUpita.STRANI, OperatorUpita.JEDNAKO, "da"))), 3L);

        assertTrue(upit.sql().contains("dug > ?"));
        assertTrue(upit.sql().contains("datum_prijave BETWEEN ? AND ?"));
        assertTrue(upit.sql().contains("strani = ?"));
        assertEquals(new BigDecimal("0"), upit.parametri().get(1));
        assertEquals(LocalDate.of(2026, 10, 1), upit.parametri().get(2));
        assertEquals(LocalDate.of(2026, 12, 1), upit.parametri().get(3));
        assertEquals(Boolean.TRUE, upit.parametri().get(4));
    }

    @Test
    void jednoOdIPrazno() {
        UpitSql upit = QueryBuilder.sastavi(new DefinicijaUpita(
                List.of(KolonaUpita.STATUS_PRIJAVE, KolonaUpita.JMBG),
                List.of(
                        FilterUpita.jednoOd(KolonaUpita.STATUS_PRIJAVE, List.of("PRIJAVLJEN", "PRIMLJEN")),
                        FilterUpita.prazno(KolonaUpita.JMBG))), 1L);

        assertTrue(upit.sql().contains("status_prijave IN (?, ?)"));
        assertTrue(upit.sql().contains("(jmbg IS NULL OR jmbg = '')"));
        assertEquals(List.of(1L, "PRIJAVLJEN", "PRIMLJEN"), upit.parametri());
    }

    @Test
    void nedozvoljenOperatorIKolona() {
        assertThrows(ValidacijaException.class, () -> QueryBuilder.sastavi(new DefinicijaUpita(
                List.of(KolonaUpita.IME),
                List.of(FilterUpita.jedan(KolonaUpita.IME, OperatorUpita.VECE, "a"))), 1L));
        assertThrows(ValidacijaException.class, () -> QueryBuilder.sastavi(new DefinicijaUpita(
                List.of(KolonaUpita.IME),
                List.of(FilterUpita.jedan(KolonaUpita.TELEFON, OperatorUpita.JEDNAKO, "061"))), 1L));
        assertThrows(ValidacijaException.class, () -> QueryBuilder.sastavi(new DefinicijaUpita(
                List.of(KolonaUpita.SPOL),
                List.of(FilterUpita.jedan(KolonaUpita.SPOL, OperatorUpita.JEDNAKO, "X"))), 1L));
        assertThrows(ValidacijaException.class, () -> QueryBuilder.provjeri(
                new DefinicijaUpita(List.of(), List.of())));
    }

    @Test
    void sqlImenaSuJedinstvenWhitelist() {
        Set<String> imena = new HashSet<>();
        for (KolonaUpita kolona : KolonaUpita.values()) {
            assertTrue(kolona.sql().matches("[a-z0-9_]+"), kolona.sql());
            assertTrue(imena.add(kolona.sql()), kolona.sql());
        }
    }
}

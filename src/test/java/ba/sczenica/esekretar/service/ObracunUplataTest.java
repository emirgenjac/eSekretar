package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Boravak;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.StanjeMjeseca;
import ba.sczenica.esekretar.model.Uplata;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;

/** N-04: obračun duga (FR-12, ER-model §5), TC-FR12-01, -04 .. -07. */
class ObracunUplataTest {

    static final AkademskaGodina AG = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 7, 15));
    static final BigDecimal CIJENA = new BigDecimal("165.00");
    static final LocalDate DAN_18_11 = LocalDate.of(2026, 11, 18);

    static Boravak boravak(String soba, LocalDate od, LocalDate doDana) {
        return new Boravak(1L, "Kovačević", "Tarik", "Edin", soba, od, doDana);
    }

    static Uplata uplata(int mjesec, String iznos) {
        return new Uplata(1L, mjesec, new BigDecimal(iznos), LocalDate.of(2026, 10, 20));
    }

    static KarticaUplata obracun(List<Boravak> b, List<Uplata> u, LocalDate stanjeNa) {
        return ObracunUplata.obracunaj(AG, CIJENA, b, u, stanjeNa);
    }

    /** TC-FR12-01 */
    @Test
    void mjeseciObracunaSuOktobarDoJulaUkljucenMaj() {
        List<Integer> mjeseci = ObracunUplata.mjeseci(AG).stream().map(YearMonth::getMonthValue).toList();
        assertEquals(List.of(10, 11, 12, 1, 2, 3, 4, 5, 6, 7), mjeseci);
        assertEquals(YearMonth.of(2027, 5), ObracunUplata.mjeseci(AG).get(7));
    }

    /** TC-FR12-04 */
    @Test
    void dugDoDanasRacunaTekuciMjesecADospjeliNe() {
        KarticaUplata k = obracun(List.of(boravak("3", LocalDate.of(2026, 10, 5), null)),
                List.of(uplata(10, "165.00")), DAN_18_11);

        assertEquals(new BigDecimal("330.00"), k.obaveza());
        assertEquals(new BigDecimal("165.00"), k.dug());
        assertEquals(new BigDecimal("0.00"), k.dugDospjeli());
        assertTrue(k.isDuznik());
        assertEquals(List.of(11), k.neplaceniMjeseci());
        assertEquals(StanjeMjeseca.PLACENO, k.mjesec(10).stanje());
        assertEquals(StanjeMjeseca.NEPLACENO, k.mjesec(11).stanje());
        assertEquals(StanjeMjeseca.NIJE_DOSPJELO, k.mjesec(12).stanje());
    }

    /** TC-FR12-05: djelimičan mjesec se plaća cijeli, ali mjeseci prije zaduženja ne. */
    @Test
    void obavezaKreceOdMjesecaZaduzenja() {
        KarticaUplata k = obracun(List.of(boravak("3", LocalDate.of(2026, 11, 4), null)), List.of(), DAN_18_11);

        assertEquals(CIJENA, k.obaveza());
        assertEquals(StanjeMjeseca.PRIJE_ZADUZENJA, k.mjesec(10).stanje());
        assertFalse(k.mjesec(10).imaObavezu());
        assertEquals(List.of(11), k.neplaceniMjeseci());
    }

    /** TC-FR12-06 */
    @Test
    void premjestajUTokuMjesecaRacunaMjesecJednom() {
        LocalDate premjestaj = LocalDate.of(2026, 11, 18);
        KarticaUplata k = obracun(List.of(
                        boravak("19", LocalDate.of(2026, 10, 1), premjestaj),
                        boravak("12", premjestaj, null)),
                List.of(), LocalDate.of(2026, 11, 30));

        assertEquals(new BigDecimal("330.00"), k.obaveza());
        assertEquals("12", k.soba());
        assertTrue(k.aktivan());
        assertEquals(LocalDate.of(2026, 10, 1), k.datumZaduzenja());
    }

    /** TC-FR12-07 */
    @Test
    void obavezaStajeRazduzenjem() {
        KarticaUplata k = obracun(List.of(boravak("19", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 2, 12))),
                List.of(), LocalDate.of(2027, 7, 15));

        assertEquals(new BigDecimal("825.00"), k.obaveza());
        assertFalse(k.aktivan());
        assertEquals(LocalDate.of(2027, 2, 12), k.datumRazduzenja());
        assertEquals(StanjeMjeseca.POSLIJE_RAZDUZENJA, k.mjesec(3).stanje());
        assertEquals(List.of(10, 11, 12, 1, 2), k.neplaceniMjeseci());
    }

    @Test
    void uplataUnaprijedSmanjujeDugIspodNule() {
        KarticaUplata k = obracun(List.of(boravak("3", LocalDate.of(2026, 10, 1), null)),
                List.of(uplata(10, "165.00"), uplata(11, "165.00"), uplata(12, "165.00")), DAN_18_11);

        assertEquals(new BigDecimal("-165.00"), k.dug());
        assertFalse(k.isDuznik());
        assertEquals(StanjeMjeseca.PLACENO, k.mjesec(12).stanje());
    }

    /** BUGOVI 6: uplata manja od cijene (stari podatak) ne čini mjesec plaćenim. */
    @Test
    void uplataManjaOdCijeneNeCiniMjesecPlacenim() {
        KarticaUplata k = obracun(List.of(boravak("3", LocalDate.of(2026, 10, 1), null)),
                List.of(uplata(10, "1.00"), uplata(11, "165.00")), DAN_18_11);

        assertEquals(StanjeMjeseca.NEPLACENO, k.mjesec(10).stanje());
        assertEquals(StanjeMjeseca.PLACENO, k.mjesec(11).stanje());
        assertEquals(List.of(10), k.neplaceniMjeseci());
        assertEquals(new BigDecimal("164.00"), k.dug());
    }

    @Test
    void boravakPrijePocetkaAgRacunaSeOdPocetkaAg() {
        assertTrue(ObracunUplata.boravio(YearMonth.of(2026, 10),
                List.of(boravak("3", LocalDate.of(2026, 9, 25), null)), AG));
        assertFalse(ObracunUplata.boravio(YearMonth.of(2026, 9),
                List.of(boravak("3", LocalDate.of(2026, 9, 25), null)), AG));
    }

    @Test
    void zaduzenPosljednjegDanaMjesecaPlacaTajMjesec() {
        KarticaUplata k = obracun(List.of(boravak("3", LocalDate.of(2026, 10, 31), null)), List.of(),
                LocalDate.of(2026, 10, 31));

        assertEquals(CIJENA, k.obaveza());
        assertEquals(CIJENA, k.dug());
        assertEquals(BigDecimal.ZERO, k.dugDospjeli());
    }

    /** Bug 10: uplata za VI ostaje, ali je student razdužen 31.10., pa je to preplata za povrat. */
    @Test
    void uplataPoslijeRazduzenjaJePreplataZaPovrat() {
        KarticaUplata k = obracun(List.of(boravak("3", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31))),
                List.of(uplata(10, "165.00"), uplata(6, "165.00")), DAN_18_11);

        assertEquals(StanjeMjeseca.PLACENO, k.mjesec(10).stanje());
        assertEquals(StanjeMjeseca.ZA_POVRAT, k.mjesec(6).stanje());
        assertFalse(k.mjesec(6).imaObavezu());
        assertEquals(new BigDecimal("-165.00"), k.dug());
        assertTrue(k.imaZaPovrat());
        assertEquals(CIJENA, k.zaPovrat());
        assertEquals(List.of(6), k.mjeseciZaPovrat());
        assertEquals(List.of(), k.neplaceniMjeseci());
    }

    /** Aktivni student koji plati unaprijed nema preplatu za povrat. */
    @Test
    void uplataUnaprijedAktivnogNijeZaPovrat() {
        KarticaUplata k = obracun(List.of(boravak("3", LocalDate.of(2026, 10, 1), null)),
                List.of(uplata(6, "165.00")), DAN_18_11);

        assertEquals(StanjeMjeseca.PLACENO, k.mjesec(6).stanje());
        assertFalse(k.imaZaPovrat());
        assertEquals(BigDecimal.ZERO, k.zaPovrat());
    }

    /** Bug 10: razduženje pita koje bi uplate postale preplata za dati datum razduženja. */
    @Test
    void uplatePoslijeDatumaRazduzenja() {
        KarticaUplata k = obracun(List.of(boravak("3", LocalDate.of(2026, 10, 1), null)),
                List.of(uplata(10, "165.00"), uplata(11, "165.00"), uplata(6, "165.00")), DAN_18_11);

        assertEquals(List.of(6), k.uplatePoslije(LocalDate.of(2026, 11, 30)).stream().map(m -> m.broj()).toList());
        assertEquals(List.of(11, 6), k.uplatePoslije(LocalDate.of(2026, 10, 31)).stream().map(m -> m.broj()).toList());
        assertEquals(List.of(6), k.uplatePoslije(LocalDate.of(2026, 11, 1)).stream().map(m -> m.broj()).toList());
        assertEquals(List.of(), k.uplatePoslije(LocalDate.of(2027, 6, 1)));
    }
}

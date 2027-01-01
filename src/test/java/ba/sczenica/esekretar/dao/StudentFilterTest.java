package ba.sczenica.esekretar.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanjeSmjestaja;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StudentPregledRed;
import ba.sczenica.esekretar.service.StudentService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** FR-14 pretraga i filteri nad učitanom listom (TC-FR14-01, TC-FR14-03). */
public class StudentFilterTest {

    public static StudentPregledRed red(long id, String ime, String prezime, Long prijavaId, StatusPrijave status) {
        return new StudentPregledRed(id, prijavaId, ime, prezime, "Edin", "061 552 019", 4L, "ZDK", "Kakanj",
                "Alije Izetbegovića 33", Spol.M, ime.toLowerCase() + "@gmail.com", "062 774 093", "090900317004" + id, "11K774012",
                false, null, null, null, true, status, prijavaId == null ? null : StanjeSmjestaja.BEZ_SMJESTAJA,
                prijavaId == null ? null : "09-130-820-31" + id + "/26",
                prijavaId == null ? null : "Politehnički fakultet", "III", 4, 2024, LocalDate.of(2026, 9, 9),
                "2691", true, prijavaId != null && id % 2 == 0, null, null, BigDecimal.ZERO);
    }

    private final StudentPregledRed tarik = red(1, "Tarik", "Kovačević", 10L, StatusPrijave.PRIJAVLJEN);
    private final StudentPregledRed amina = red(2, "Amina", "Čehić", 20L, StatusPrijave.LISTA_CEKANJA);
    private final StudentPregledRed bezPrijave = red(3, "Haris", "Đulić", null, null);
    private final List<StudentPregledRed> svi = List.of(tarik, amina, bezPrijave);

    @Test
    void podrazumijevanoSamoSaPrijavomUAg() {
        assertEquals(List.of(tarik, amina), StudentService.filtriraj(svi, new StudentFilter()));
    }

    @Test
    void bezPrijaveISviStudenti() {
        StudentFilter f = new StudentFilter();
        f.setSaPrijavom(false);
        assertEquals(List.of(bezPrijave), StudentService.filtriraj(svi, f));
        f.setSaPrijavom(null);
        assertEquals(3, StudentService.filtriraj(svi, f).size());
    }

    /** BUGOVI.md 41: "I" ne smije naći i "III". */
    @Test
    void godinaStudijaMoraBitiIsta() {
        StudentFilter f = new StudentFilter();
        f.setGodinaStudija("III");
        assertEquals(List.of(tarik, amina), StudentService.filtriraj(svi, f));
        f.setGodinaStudija("I");
        assertTrue(StudentService.filtriraj(svi, f).isEmpty());
    }

    @Test
    void tekstBezKvacicaIVelikihSlova() {
        StudentFilter f = new StudentFilter();
        f.setSaPrijavom(null);
        f.setTekst("cehic");
        assertEquals(List.of(amina), StudentService.filtriraj(svi, f));
        f.setTekst("DJULIC");
        assertTrue(StudentService.filtriraj(svi, f).isEmpty(), "đ se poredi kao d");
        f.setTekst("dulic");
        assertEquals(List.of(bezPrijave), StudentService.filtriraj(svi, f));
    }

    @Test
    void tekstSviDijeloviMorajuPostojati() {
        StudentFilter f = new StudentFilter();
        f.setTekst("tarik kovac");
        assertEquals(List.of(tarik), StudentService.filtriraj(svi, f));
        f.setTekst("tarik čehić");
        assertTrue(StudentService.filtriraj(svi, f).isEmpty());
    }

    @Test
    void pretragaPoJmbgUgovoruIKartici() {
        StudentFilter f = new StudentFilter();
        f.setTekst("0909003170042");
        assertEquals(List.of(amina), StudentService.filtriraj(svi, f));
        f.setTekst("820-311/26");
        assertEquals(List.of(tarik), StudentService.filtriraj(svi, f));
    }

    /** TC-FR14-03: posebni znakovi nisu SQL ni regex; ne vraćaju sve redove. */
    @Test
    void posebniZnakoviNeVracajuSve() {
        StudentFilter f = new StudentFilter();
        for (String t : List.of("O'Brien", "50%", "_", ".*", "' OR '1'='1")) {
            f.setTekst(t);
            assertTrue(StudentService.filtriraj(svi, f).isEmpty(), t);
        }
    }

    public static StudentPregledRed strani(long id, String ime, String prezime, String pasos, String drzava) {
        return new StudentPregledRed(id, 100L + id, ime, prezime, null, null, null, null, null, null, Spol.Z,
                null, null, null, null, true, pasos, drzava, null, false, StatusPrijave.PRIJAVLJEN,
                StanjeSmjestaja.BEZ_SMJESTAJA, null, "Filozofski fakultet", "II", null, null, null, null, true,
                false, null, null, BigDecimal.ZERO);
    }

    /** TC-FR11-04 (lista): strani student se nalazi po pasošu i državi, a filter "samo strani" radi. */
    @Test
    void straniPoPasosuIDrzavi() {
        StudentPregledRed elif = strani(9, "Elif", "Yılmaz", "U12345678", "Turska");
        List<StudentPregledRed> redovi = List.of(tarik, amina, elif);
        StudentFilter f = new StudentFilter();
        f.setTekst("u1234");
        assertEquals(List.of(elif), StudentService.filtriraj(redovi, f));
        f.setTekst("turska");
        assertEquals(List.of(elif), StudentService.filtriraj(redovi, f));
        f.setTekst(null);
        f.setStrani(true);
        assertEquals(List.of(elif), StudentService.filtriraj(redovi, f));
    }

    @Test
    void statusFakultetKantonSpolOpcina() {
        StudentFilter f = new StudentFilter();
        f.setStatus(StatusPrijave.LISTA_CEKANJA);
        assertEquals(List.of(amina), StudentService.filtriraj(svi, f));
        f.setStatus(null);
        f.setFakultet("politehnički fakultet");
        f.setKantonId(4L);
        f.setSpol(Spol.M);
        f.setOpcina("kakanj");
        assertEquals(List.of(tarik, amina), StudentService.filtriraj(svi, f));
        f.setOpcina("Zenica");
        assertTrue(StudentService.filtriraj(svi, f).isEmpty());
    }

    @Test
    void nedostajuUvjerenjaIBezFotografije() {
        StudentFilter f = new StudentFilter();
        f.setNedostajuUvjerenja(true);
        assertEquals(List.of(tarik), StudentService.filtriraj(svi, f));
        assertFalse(f.prihvata(bezPrijave), "bez prijave nema ni uvjerenja za AG");
        f.setNedostajuUvjerenja(false);
        f.setBezFotografije(true);
        assertTrue(StudentService.filtriraj(svi, f).isEmpty());
    }
}

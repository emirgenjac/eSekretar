package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.FotografijaDao;
import ba.sczenica.esekretar.dao.SifarnikDao;
import ba.sczenica.esekretar.dao.StudentDao;
import ba.sczenica.esekretar.dao.StudentPregledDao;
import ba.sczenica.esekretar.model.Fotografija;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import ba.sczenica.esekretar.util.TransactionManager;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    private StudentDao studentDao;
    @Mock
    private StudentPregledDao pregledDao;
    @Mock
    private FotografijaDao fotografijaDao;
    @Mock
    private SifarnikDao sifarnikDao;
    @Mock
    private TransactionManager tx;

    private StudentService servis;

    @BeforeEach
    void setUp() {
        TxMock.izvrsava(tx);
        servis = new StudentService(studentDao, pregledDao, fotografijaDao, sifarnikDao, tx);
    }

    static Student tarik() {
        Student s = new Student();
        s.setPrezime("Kovačević");
        s.setIme("Tarik");
        s.setImeRoditelja("Edin");
        s.setSpol(Spol.M);
        s.setJmbg("0911003170045");
        s.setBrojLicne("11K774012");
        s.setOpcina("Kakanj");
        s.setAdresa("Alije Izetbegovića 33");
        s.setEmail("tarik.kovacevic@gmail.com");
        s.setTelefoniRoditelja(new ArrayList<>(List.of(
                new TelefonRoditelja("otac", "061 552 019"), new TelefonRoditelja("majka", "061 552 020"))));
        return s;
    }

    @Test
    void kreirajUpisujeStudentaITelefoneUTransakciji() {
        when(studentDao.insert(any())).thenReturn(7L);
        Student s = tarik();

        assertEquals(7L, servis.kreiraj(s));

        verify(studentDao).snimiTelefoneRoditelja(eq(7L), eq(s.getTelefoniRoditelja()));
        verify(tx).inTransaction(any(java.util.function.Supplier.class));
        assertEquals(2, s.getTelefoniRoditelja().size());
    }

    @Test
    void prazniTelefoniIRazmaciSeCiste() {
        when(studentDao.insert(any())).thenReturn(1L);
        Student s = tarik();
        s.setIme("  Tarik ");
        s.setJmbg("0911003 170045");
        s.setEmail("   ");
        s.getTelefoniRoditelja().add(new TelefonRoditelja("  ", "  "));

        servis.kreiraj(s);

        assertEquals("Tarik", s.getIme());
        assertEquals("0911003170045", s.getJmbg());
        assertNull(s.getEmail());
        assertEquals(2, s.getTelefoniRoditelja().size());
    }

    /** TC-FR05-03 */
    @Test
    void jmbgMoraImati13Cifara() {
        for (String jmbg : List.of("091100317004", "09110031700A5", "09110031700451")) {
            Student s = tarik();
            s.setJmbg(jmbg);
            ValidacijaException e = assertThrows(ValidacijaException.class, () -> servis.kreiraj(s), jmbg);
            assertEquals("JMBG mora imati tačno 13 cifara.", e.getGreske().get("jmbg"));
        }
        verify(studentDao, never()).insert(any());
    }

    /** TC-FR05-04 */
    @Test
    void potrebanJmbgIliPasos() {
        Student s = tarik();
        s.setJmbg(null);
        ValidacijaException e = assertThrows(ValidacijaException.class, () -> servis.kreiraj(s));
        assertTrue(e.getGreske().containsKey("jmbg"));

        Student strani = tarik();
        strani.setJmbg(null);
        strani.setStrani(true);
        strani.setDrzava("Turska");
        strani.setBrojPasosa("P1234567");
        when(studentDao.insert(any())).thenReturn(2L);
        assertEquals(2L, servis.kreiraj(strani));
    }

    @Test
    void obaveznaPoljaIEmail() {
        Student s = new Student();
        s.setJmbg("0911003170045");
        s.setEmail("nije-mail");
        ValidacijaException e = assertThrows(ValidacijaException.class, () -> servis.kreiraj(s));
        assertEquals(java.util.Set.of("prezime", "ime", "spol", "email"), e.getGreske().keySet());
    }

    /** TC-FR05-02 (servisni dio; baza ima i uk_student_jmbg). */
    @Test
    void dupliJmbgOdbijen() {
        Student postojeci = tarik();
        postojeci.setId(3L);
        when(studentDao.findByJmbg("0911003170045")).thenReturn(Optional.of(postojeci));

        ValidacijaException e = assertThrows(ValidacijaException.class, () -> servis.kreiraj(tarik()));

        assertTrue(e.getGreske().get("jmbg").startsWith("Student s ovim JMBG-om već postoji"));
        verify(studentDao, never()).insert(any());
    }

    @Test
    void izmjenaIstogStudentaNijeDuplikat() {
        Student s = tarik();
        s.setId(3L);
        when(studentDao.findByJmbg("0911003170045")).thenReturn(Optional.of(s));

        servis.izmijeni(s);

        verify(studentDao).update(s);
        verify(studentDao).snimiTelefoneRoditelja(3L, s.getTelefoniRoditelja());
    }

    @Test
    void dupliPasosOdbijen() {
        Student drugi = tarik();
        drugi.setId(9L);
        when(studentDao.findByBrojPasosa("P1")).thenReturn(Optional.of(drugi));
        Student s = tarik();
        s.setStrani(true);
        s.setDrzava("Slovenija");
        s.setBrojPasosa("P1");
        assertTrue(assertThrows(ValidacijaException.class, () -> servis.kreiraj(s))
                .getGreske().containsKey("brojPasosa"));
    }

    /** TC-FR11-01 (servisni dio): strani student bez JMBG-a, s državom i pasošem. */
    @Test
    void straniStudentTraziPasosIDrzavu() {
        Student s = tarik();
        s.setJmbg(null);
        s.setStrani(true);
        ValidacijaException e = assertThrows(ValidacijaException.class, () -> servis.kreiraj(s));
        assertEquals(java.util.Set.of("brojPasosa", "drzava"), e.getGreske().keySet());

        s.setBrojPasosa(" U12345678 ");
        s.setDrzava("Turska");
        s.setProgramRazmjene("Erasmus+");
        s.setBoravakOd(java.time.LocalDate.of(2026, 10, 1));
        s.setBoravakDo(java.time.LocalDate.of(2027, 2, 28));
        when(studentDao.insert(any())).thenReturn(8L);
        assertEquals(8L, servis.kreiraj(s));
        assertEquals("U12345678", s.getBrojPasosa());
        assertEquals("Erasmus+", s.getProgramRazmjene());
    }

    /** TC-FR11-03 */
    @Test
    void boravakDoNeMozeBitiPrijeOd() {
        Student s = tarik();
        s.setStrani(true);
        s.setDrzava("Turska");
        s.setBrojPasosa("U1");
        s.setBoravakOd(java.time.LocalDate.of(2027, 3, 1));
        s.setBoravakDo(java.time.LocalDate.of(2027, 2, 1));
        ValidacijaException e = assertThrows(ValidacijaException.class, () -> servis.kreiraj(s));
        assertEquals("Kraj boravka ne može biti prije početka.", e.getGreske().get("boravak"));
    }

    @Test
    void domaciStudentNeCuvaPoljaStranog() {
        when(studentDao.insert(any())).thenReturn(1L);
        Student s = tarik();
        s.setStrani(false);
        s.setDrzava("Turska");
        s.setBrojPasosa("U1");
        s.setProgramRazmjene("Erasmus+");
        s.setBoravakOd(java.time.LocalDate.of(2027, 3, 1));
        s.setBoravakDo(java.time.LocalDate.of(2027, 2, 1));

        servis.kreiraj(s);

        assertNull(s.getDrzava());
        assertNull(s.getBrojPasosa());
        assertNull(s.getProgramRazmjene());
        assertNull(s.getBoravakOd());
        assertNull(s.getBoravakDo());
        verify(studentDao, never()).findByBrojPasosa(any());
    }

    @Test
    void globalnaPretragaNeTraziZaManjeOdDvaZnaka() {
        assertTrue(servis.globalnaPretraga(" a ", 1L).isEmpty());
        assertTrue(servis.globalnaPretraga(null, 1L).isEmpty());
        verify(pregledDao, never()).pretrazi(any(), any(), org.mockito.ArgumentMatchers.anyInt());

        servis.globalnaPretraga(" ko ", 1L);
        verify(pregledDao).pretrazi("ko", 1L, StudentService.MAX_REZULTATA_PRETRAGE);
    }

    /** TC-FR05-07 (servisni dio). */
    @Test
    void studentSaSmjestajemIliUplatamaSeNeBrise() {
        when(studentDao.imaSmjestajIliUplate(5L)).thenReturn(true);
        assertThrows(PoslovnoPraviloException.class, () -> servis.obrisi(5L));
        verify(studentDao, never()).delete(anyLong());

        servis.obrisi(6L);
        verify(studentDao).delete(6L);
    }

    @Test
    void fotografijaSeSmanjujeISnimaKaoJpeg() throws IOException {
        BufferedImage img = new BufferedImage(1200, 1600, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);

        servis.snimiFotografiju(4L, out.toByteArray());

        ArgumentCaptor<Fotografija> f = ArgumentCaptor.forClass(Fotografija.class);
        verify(fotografijaDao).save(f.capture());
        assertEquals(4L, f.getValue().getStudentId());
        assertEquals("image/jpeg", f.getValue().getMimeTip());
    }

    @Test
    void fajlKojiNijeSlikaSeOdbija() {
        ValidacijaException e = assertThrows(ValidacijaException.class,
                () -> servis.snimiFotografiju(4L, new byte[] {1, 2, 3}));
        assertTrue(e.getGreske().containsKey("fotografija"));
        verify(fotografijaDao, never()).save(any());
    }
}

package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Kanton;
import ba.sczenica.esekretar.model.KarticaStudenta;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.Smjestaj;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.report.KarticaStudentaPdf;
import ba.sczenica.esekretar.report.SnimanjeFajla;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * PDF kartica studenta (Z-04, FR-23, UC-24). Skuplja podatke iz servisa koje koristi i ekran kartice
 * (student, prijava u aktivnoj AG, smještaj, uplate, historija statusa) i snima PDF.
 */
public class KarticaStudentaService {

    private final StudentService studentService;
    private final PrijavaService prijavaService;
    private final SmjestajService smjestajService;
    private final SobaService sobaService;
    private final UplataService uplataService;
    private final AkademskaGodinaDao godinaDao;
    private final PostavkeService postavkeService;
    private final Clock sat;
    private final KarticaStudentaPdf pdf = new KarticaStudentaPdf();

    public KarticaStudentaService(StudentService studentService, PrijavaService prijavaService,
                                  SmjestajService smjestajService, SobaService sobaService,
                                  UplataService uplataService, AkademskaGodinaDao godinaDao,
                                  PostavkeService postavkeService, Clock sat) {
        this.studentService = Objects.requireNonNull(studentService);
        this.prijavaService = Objects.requireNonNull(prijavaService);
        this.smjestajService = Objects.requireNonNull(smjestajService);
        this.sobaService = Objects.requireNonNull(sobaService);
        this.uplataService = Objects.requireNonNull(uplataService);
        this.godinaDao = Objects.requireNonNull(godinaDao);
        this.postavkeService = Objects.requireNonNull(postavkeService);
        this.sat = Objects.requireNonNull(sat);
    }

    /** Podaci kartice za aktivnu AG; bez aktivne AG kartica ima samo lične podatke. */
    public KarticaStudenta pripremi(Long studentId) {
        Objects.requireNonNull(studentId, "studentId");
        Student s = studentService.getStudent(studentId);
        String kanton = s.getKantonId() == null ? null : studentService.getKantoni().stream()
                .filter(k -> s.getKantonId().equals(k.getId())).map(Kanton::getNaziv).findFirst().orElse(null);
        byte[] foto = studentService.getFotografija(studentId).orElse(null);
        PostavkeService.PostavkeEkran postavke = postavkeService.ucitaj();
        String ustanova = postavke.naziv() == null || postavke.naziv().isBlank()
                ? postavkeService.nazivUstanove() : postavke.naziv();

        Optional<AkademskaGodina> ag = godinaDao.findAktivna();
        Prijava prijava = ag.flatMap(g -> prijavaService.getPrijava(studentId, g.getId())).orElse(null);
        List<KarticaStudenta.RedSmjestaja> smjestaj = List.of();
        KarticaUplata uplate = null;
        List<PrijavaStatusHistorija> historija = List.of();
        if (prijava != null) {
            smjestaj = smjestajService.getHistorija(prijava.getId()).stream().map(this::red).toList();
            historija = prijavaService.getHistorija(prijava.getId());
            try {
                uplate = uplataService.getKarticaAkoImaSmjestaj(prijava.getId()).orElse(null);
            } catch (PoslovnoPraviloException e) {
                // AG bez cijene: kartica se ipak pravi, samo bez uplata (isto kao tab Uplate).
                uplate = null;
            }
        }
        return new KarticaStudenta(ustanova, postavke.adresa(), LocalDate.now(sat), s, kanton, foto,
                ag.map(AkademskaGodina::getNaziv).orElse(null), prijava, smjestaj, uplate, historija);
    }

    /** Snima PDF preko privremenog fajla; greška je {@code IzvozException} s porukom za korisnika. */
    public void izvezi(KarticaStudenta kartica, Path fajl) {
        Objects.requireNonNull(kartica, "kartica");
        SnimanjeFajla.snimi(fajl, "pdf", out -> pdf.izvezi(kartica, out));
    }

    /** "Kartica_Prezime_Ime_2026-12-06": bez znakova koje Windows ne dozvoljava u nazivu fajla. */
    public static String nazivFajla(Student s, LocalDate datum) {
        String ime = (s.getPrezime() + "_" + s.getIme()).strip()
                .replaceAll("[\\\\/:*?\"<>|]", "")
                .replaceAll("\\s+", "_");
        return "Kartica_" + ime + "_" + datum;
    }

    private KarticaStudenta.RedSmjestaja red(Smjestaj sm) {
        String soba = sobaService.getSoba(sm.getSobaId()).map(Soba::getBroj).orElse("?");
        return new KarticaStudenta.RedSmjestaja(soba, sm.getDatumZaduzenja(), sm.getDatumRazduzenja(),
                sm.getRazlogRazduzenja() == null ? null : sm.getRazlogRazduzenja().getNaziv());
    }

}

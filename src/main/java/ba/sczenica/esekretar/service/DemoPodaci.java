package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Kanton;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Izmišljeni studenti i prijave za razvoj i demo (SRS §2.5: pun Excel ne treba, mock seed u F3).
 * Uključuje se s {@code demo.podaci=true} u config.properties i radi samo nad praznom tabelom student.
 * Sve ide kroz servise, pa demo podaci prolaze istu validaciju kao ručni unos.
 * Smještaj i uplate ovdje nema: to dodaju N-03 i N-04.
 */
public class DemoPodaci {

    private static final Logger log = LoggerFactory.getLogger(DemoPodaci.class);

    /** prezime, ime roditelja, ime, spol, kanton, općina, adresa, fakultet, godina, trajanje, upis, uvjerenja, bodovi. */
    private record Red(String prezime, String roditelj, String ime, Spol spol, String kanton, String opcina,
                       String adresa, String fakultet, String godina, int trajanje, int upis, boolean uvjerenja,
                       String bodovi) {
    }

    private static final List<Red> REDOVI = List.of(
            new Red("Hodžić", "Senad", "Amar", Spol.M, "ZDK", "Zenica", "Bulevar Kulina bana 12",
                    "Politehnički fakultet", "II", 4, 2025, true, null),
            new Red("Mehić", "Mirsad", "Lejla", Spol.Z, "SBK", "Travnik", "Šumeća 4",
                    "Filozofski fakultet", "I", 4, 2026, true, null),
            new Red("Kovačević", "Edin", "Tarik", Spol.M, "ZDK", "Kakanj", "Alije Izetbegovića 33",
                    "Politehnički fakultet", "III", 4, 2024, true, null),
            new Red("Begić", "Nermin", "Kenan", Spol.M, "TK", "Gračanica", "Mehmeda Spahe 8",
                    "Mašinski fakultet", "II", 4, 2025, true, null),
            new Red("Alić", "Fikret", "Selma", Spol.Z, "ZDK", "Maglaj", "Prijeko 17",
                    "Medicinski fakultet", "I", 6, 2026, false, null),
            new Red("Delić", "Asim", "Emin", Spol.M, "BPK", "Goražde", "Zaima Imamovića 21",
                    "Fakultet inženjerstva i prirodnih nauka", "II", 4, 2025, true, null),
            new Red("Softić", "Suad", "Faris", Spol.M, "ZDK", "Visoko", "Alije Izetbegovića 92",
                    "Ekonomski fakultet", "III", 3, 2024, true, null),
            new Red("Hadžić", "Hasan", "Hana", Spol.Z, "SBK", "Bugojno", "Sultan Ahmedova 5",
                    "Pravni fakultet", "II", 4, 2025, true, null),
            new Red("Omerović", "Zijad", "Armin", Spol.M, "ZDK", "Zavidovići", "Hasana Kikića 2",
                    "Islamski pedagoški fakultet", "I", 4, 2026, true, null),
            new Red("Čehić", "Ramiz", "Amina", Spol.Z, "ZDK", "Žepče", "Zelena ulica 14",
                    "Filozofski fakultet", "IV", 4, 2023, true, null),
            new Red("Šabić", "Muhamed", "Dino", Spol.M, "TK", "Lukavac", "Branilaca 3",
                    "Mašinski fakultet", "I", 4, 2026, false, null),
            new Red("Kadrić", "Enes", "Ajla", Spol.Z, "USK", "Bihać", "Bosanska 41",
                    "Ekonomski fakultet", "II", 3, 2025, true, null),
            new Red("Đulić", "Alija", "Harun", Spol.M, "KS", "Ilidža", "Butmirska cesta 77",
                    "Fakultet inženjerstva i prirodnih nauka", "III", 4, 2024, true, null),
            new Red("Imamović", "Safet", "Merima", Spol.Z, "ZDK", "Tešanj", "Titova 9",
                    "Medicinski fakultet", "II", 6, 2025, true, null),
            new Red("Mujić", "Hamdija", "Adnan", Spol.M, "ZDK", "Olovo", "Branilaca Olova 2",
                    "Politehnički fakultet", "I", 4, 2026, false, null),
            new Red("Bešić", "Sead", "Emina", Spol.Z, "HNK", "Konjic", "Maršala Tita 120",
                    "Pravni fakultet", "I", 4, 2026, true, null),
            // lista čekanja (FR-10): bodovi za rang
            new Red("Ibrahimović", "Mustafa", "Edina", Spol.Z, "ZDK", "Breza", "Bogumilska 6",
                    "Filozofski fakultet", "I", 4, 2026, true, "41.50"),
            new Red("Halilović", "Kemal", "Belmin", Spol.M, "SBK", "Vitez", "Stjepana Radića 30",
                    "Mašinski fakultet", "I", 4, 2026, true, "38.00"),
            new Red("Jusić", "Nedžad", "Lamija", Spol.Z, "TK", "Živinice", "Alije Izetbegovića 15",
                    "Ekonomski fakultet", "II", 3, 2025, false, "35.25"),
            new Red("Topalović", "Izet", "Haris", Spol.M, "ZDK", "Vareš", "Zvijezda 11",
                    "Politehnički fakultet", "I", 4, 2026, true, "33.00"));

    /** Strani studenti na razmjeni (FR-11): država, pasoš, program, boravak. */
    private record Strani(String prezime, String ime, Spol spol, String drzava, String pasos, String program,
                          String fakultet) {
    }

    private static final List<Strani> STRANI = List.of(
            new Strani("Yılmaz", "Elif", Spol.Z, "Turska", "U12345678", "Erasmus+", "Filozofski fakultet"),
            new Strani("Novak", "Luka", Spol.M, "Slovenija", "PB0456721", "CEEPUS", "Mašinski fakultet"));

    private final StudentService studentService;
    private final PrijavaService prijavaService;
    private final AkademskaGodinaService godinaService;

    public DemoPodaci(StudentService studentService, PrijavaService prijavaService,
                      AkademskaGodinaService godinaService) {
        this.studentService = studentService;
        this.prijavaService = prijavaService;
        this.godinaService = godinaService;
    }

    /** Vraća broj upisanih studenata (0 ako baza već ima studente ili nema aktivne AG). */
    public int upisiAkoJePrazno() {
        AkademskaGodina ag;
        try {
            ag = godinaService.getAktivna();
        } catch (PoslovnoPraviloException e) {
            log.info("Demo podaci preskočeni: {}", e.getMessage());
            return 0;
        }
        if (!studentService.getPregled(ag.getId()).isEmpty()) {
            return 0;
        }
        Map<String, Long> kantoni = studentService.getKantoni().stream()
                .collect(Collectors.toMap(Kanton::getSifra, Kanton::getId));
        String sufiksGodine = ag.getNaziv().substring(2, 4);
        LocalDate konkurs = ag.getDatumOd().minusDays(30);
        for (int i = 0; i < REDOVI.size(); i++) {
            Red r = REDOVI.get(i);
            Long studentId = studentService.kreiraj(student(r, i, kantoni::get));

            Prijava p = new Prijava();
            p.setStudentId(studentId);
            p.setAkademskaGodinaId(ag.getId());
            p.setFakultet(r.fakultet());
            p.setGodinaStudijaCiklus(r.godina());
            p.setTrajanjeStudija(r.trajanje());
            p.setGodinaUpisa(r.upis());
            p.setDatumPrijave(konkurs.plusDays(i % 10));
            p.setLjekarskoUvjerenje(true);
            p.setFakultetskoUvjerenje(r.uvjerenja());
            if (r.bodovi() == null) {
                p.setBrojUgovora("09-130-820-" + (301 + i) + "/" + sufiksGodine);
                p.setBrojKartice(String.valueOf(2651 + i));
            } else {
                p.setBodovi(new BigDecimal(r.bodovi()));
            }
            Long prijavaId = prijavaService.kreiraj(p);
            if (r.bodovi() != null) {
                prijavaService.promijeniStatus(prijavaId, StatusPrijave.LISTA_CEKANJA, "Bodovi " + r.bodovi());
            }
        }
        for (int i = 0; i < STRANI.size(); i++) {
            Strani r = STRANI.get(i);
            Student s = new Student();
            s.setPrezime(r.prezime());
            s.setIme(r.ime());
            s.setSpol(r.spol());
            s.setStrani(true);
            s.setDrzava(r.drzava());
            s.setBrojPasosa(r.pasos());
            s.setProgramRazmjene(r.program());
            s.setBoravakOd(ag.getDatumOd());
            s.setBoravakDo(ag.getDatumOd().plusMonths(5).minusDays(1));
            s.setEmail(ascii(r.ime() + "." + r.prezime()).toLowerCase().replace("ı", "i") + "@exchange.eu");
            Long studentId = studentService.kreiraj(s);

            Prijava p = new Prijava();
            p.setStudentId(studentId);
            p.setAkademskaGodinaId(ag.getId());
            p.setFakultet(r.fakultet());
            p.setGodinaStudijaCiklus("II");
            p.setDatumPrijave(konkurs.plusDays(i));
            p.setLjekarskoUvjerenje(true);
            p.setBrojUgovora("09-130-820-" + (401 + i) + "/" + sufiksGodine);
            prijavaService.kreiraj(p);
        }
        int ukupno = REDOVI.size() + STRANI.size();
        log.info("Upisano {} demo studenata za AG {}", ukupno, ag.getNaziv());
        return ukupno;
    }

    private static Student student(Red r, int i, Function<String, Long> kanton) {
        Student s = new Student();
        s.setPrezime(r.prezime());
        s.setImeRoditelja(r.roditelj());
        s.setIme(r.ime());
        s.setSpol(r.spol());
        s.setKantonId(kanton.apply(r.kanton()));
        s.setOpcina(r.opcina());
        s.setAdresa(r.adresa());
        // Izmišljen JMBG: 13 cifara, jedinstven po redu (kontrolna cifra se ne provjerava).
        int dan = 1 + i % 28;
        int mjesec = 1 + i % 12;
        s.setJmbg(String.format("%02d%02d%03d%02d%03d%d", dan, mjesec, 4 + i % 3, 17,
                r.spol() == Spol.M ? 100 + i : 500 + i, i % 10));
        s.setBrojLicne(String.format("%02dK%06d", 7 + i % 9, 120000 + i * 3711));
        s.setTelefon(String.format("06%d %03d %03d", 1 + i % 3, 100 + i * 37 % 900, 200 + i * 53 % 800));
        s.setEmail(ascii(r.ime() + "." + r.prezime()).toLowerCase() + "@gmail.com");
        s.setTelefoniRoditelja(List.of(new TelefonRoditelja("otac",
                String.format("06%d %03d %03d", 1 + (i + 1) % 3, 300 + i * 29 % 600, 100 + i * 17 % 900))));
        return s;
    }

    private static String ascii(String s) {
        return s.replace("č", "c").replace("ć", "c").replace("š", "s").replace("ž", "z").replace("đ", "dj")
                .replace("Č", "C").replace("Ć", "C").replace("Š", "S").replace("Ž", "Z").replace("Đ", "Dj");
    }
}

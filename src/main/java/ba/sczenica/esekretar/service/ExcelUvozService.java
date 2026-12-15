package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.ExcelPregledDao;
import ba.sczenica.esekretar.dao.SobaDao;
import ba.sczenica.esekretar.excel.ExcelCitaoc;
import ba.sczenica.esekretar.excel.ExcelPisac;
import ba.sczenica.esekretar.excel.ExcelRed;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Kanton;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import ba.sczenica.esekretar.util.TransactionManager;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Uvoz Excela sekretarice i izvoz "Pregled kao Excel" (FR-21, FR-15, ESK-26).
 * Kolone su tačno primjer iz SRS §8.2. Razduženi su drugi sheet, ne kolona.
 */
public class ExcelUvozService implements ExcelBackupIzvoz {

    private final StudentService studenti;
    private final PrijavaService prijave;
    private final SmjestajService smjestaj;
    private final UplataService uplate;
    private final SobaDao sobaDao;
    private final ExcelPregledDao pregledDao;
    private final AkademskaGodinaService godine;
    private final TransactionManager tx;
    private final Clock sat;

    public ExcelUvozService(StudentService studenti, PrijavaService prijave, SmjestajService smjestaj,
                            UplataService uplate, SobaDao sobaDao, ExcelPregledDao pregledDao,
                            AkademskaGodinaService godine, TransactionManager tx) {
        this(studenti, prijave, smjestaj, uplate, sobaDao, pregledDao, godine, tx, Clock.systemDefaultZone());
    }

    public ExcelUvozService(StudentService studenti, PrijavaService prijave, SmjestajService smjestaj,
                            UplataService uplate, SobaDao sobaDao, ExcelPregledDao pregledDao,
                            AkademskaGodinaService godine, TransactionManager tx, Clock sat) {
        this.studenti = Objects.requireNonNull(studenti);
        this.prijave = Objects.requireNonNull(prijave);
        this.smjestaj = Objects.requireNonNull(smjestaj);
        this.uplate = Objects.requireNonNull(uplate);
        this.sobaDao = Objects.requireNonNull(sobaDao);
        this.pregledDao = Objects.requireNonNull(pregledDao);
        this.godine = Objects.requireNonNull(godine);
        this.tx = Objects.requireNonNull(tx);
        this.sat = Objects.requireNonNull(sat);
    }

    public List<ExcelRed> ucitaj(Path fajl, AkademskaGodina godina) {
        List<ExcelRed> redovi = ExcelCitaoc.procitaj(fajl);
        validiraj(redovi, godina);
        return redovi;
    }

    /** Uvozi samo ispravne redove. Jedna transakcija: greška poništava cijeli uvoz. */
    public int uvezi(AkademskaGodina godina, List<ExcelRed> redovi) {
        List<ExcelRed> ispravni = redovi.stream().filter(ExcelRed::ispravan).toList();
        if (ispravni.isEmpty()) {
            throw new ValidacijaException("Nema ispravnih redova za uvoz.");
        }
        Map<String, Long> kantoni = kantoni();
        return tx.inTransaction(() -> {
            int broj = 0;
            for (ExcelRed red : ispravni) {
                uveziRed(godina, red, kantoni);
                broj++;
            }
            return broj;
        });
    }

    public void izveziPregled(long godinaId, Path odrediste) {
        try {
            ExcelPisac.zapisi(odrediste, pregledDao.aktivni(godinaId), pregledDao.razduzeni(godinaId));
        } catch (IOException e) {
            throw new ValidacijaException("Excel se ne može snimiti: " + e.getMessage());
        }
    }

    public void izveziGreske(List<ExcelRed> redovi, Path odrediste) {
        try {
            ExcelPisac.greske(odrediste, redovi);
        } catch (IOException e) {
            throw new ValidacijaException("Izvještaj grešaka se ne može snimiti: " + e.getMessage());
        }
    }

    /** Backup ekran: pregled aktivne akademske godine, dva sheeta. */
    @Override
    public void izvezi(Path odrediste) {
        izveziPregled(godine.getAktivna().getId(), odrediste);
    }

    void validiraj(List<ExcelRed> redovi, AkademskaGodina godina) {
        Map<String, Long> kantoni = kantoni();
        Set<String> sobe = new HashSet<>();
        for (Soba soba : sobaDao.findAll()) {
            sobe.add(soba.getBroj().toLowerCase(Locale.ROOT));
        }
        Set<String> jmbgovi = new HashSet<>();
        Set<String> ugovori = new HashSet<>();
        for (ExcelRed red : redovi) {
            if (red.prezime() == null || red.ime() == null) {
                if (red.greske().stream().noneMatch(g -> g.contains("ime"))) {
                    red.greska("nema ime i prezime");
                }
            }
            if (red.jmbg() == null || !red.jmbg().matches("\\d{13}")) {
                red.greska("nema JMBG");
            } else if (!jmbgovi.add(red.jmbg())) {
                red.greska("JMBG se ponavlja u fajlu");
            }
            if (spol(red.spol()) == null) {
                red.greska("spol mora biti M ili Z");
            }
            if (red.kanton() != null && !kantoni.containsKey(red.kanton().toLowerCase(Locale.ROOT))) {
                red.greska("nepoznat kanton");
            }
            if (red.email() != null && !red.email().contains("@")) {
                red.greska("e-mail nije ispravan");
            }
            if (red.brojUgovora() != null && !ugovori.add(red.brojUgovora().toLowerCase(Locale.ROOT))) {
                red.greska("broj ugovora se ponavlja u fajlu");
            }
            if (red.soba() != null && !sobe.contains(red.soba().toLowerCase(Locale.ROOT))) {
                red.greska("soba ne postoji");
            }
            if (red.soba() != null && red.datumZaduzenja() == null) {
                red.greska("uz sobu treba datum zaduženja");
            }
            if (red.datumZaduzenja() != null && !uPeriodu(red.datumZaduzenja(), godina)) {
                red.greska("datum zaduženja nije u periodu akademske godine");
            }
            if (!red.uplate().isEmpty() && red.soba() == null) {
                red.greska("uplata bez smještaja");
            }
            if (red.razduzeniSheet() && red.soba() == null) {
                red.greska("razduženi sheet traži sobu");
            }
        }
    }

    private void uveziRed(AkademskaGodina godina, ExcelRed red, Map<String, Long> kantoni) {
        Student student = new Student();
        student.setPrezime(red.prezime());
        student.setIme(red.ime());
        student.setImeRoditelja(red.imeRoditelja());
        student.setJmbg(red.jmbg());
        student.setBrojLicne(red.brojLicne());
        student.setSpol(spol(red.spol()));
        student.setAdresa(red.adresa());
        student.setOpcina(red.opcina());
        student.setEmail(red.email());
        student.setTelefon(red.telefon());
        if (red.kanton() != null) {
            student.setKantonId(kantoni.get(red.kanton().toLowerCase(Locale.ROOT)));
        }
        int redoslijed = 1;
        for (String broj : red.telefoniRoditelja()) {
            TelefonRoditelja telefon = new TelefonRoditelja();
            telefon.setBroj(broj);
            telefon.setRedoslijed(redoslijed++);
            student.getTelefoniRoditelja().add(telefon);
        }
        Long studentId = studenti.kreiraj(student);

        Prijava prijava = new Prijava();
        prijava.setStudentId(studentId);
        prijava.setAkademskaGodinaId(godina.getId());
        prijava.setFakultet(red.fakultet());
        prijava.setGodinaStudijaCiklus(red.godinaStudija());
        prijava.setTrajanjeStudija(red.trajanjeStudija());
        prijava.setGodinaUpisa(red.godinaUpisa());
        prijava.setDatumPrijave(red.datumPrijave());
        prijava.setBrojUgovora(red.brojUgovora());
        prijava.setBrojKartice(red.brojKartice());
        prijava.setLjekarskoUvjerenje(red.ljekarsko());
        prijava.setFakultetskoUvjerenje(red.fakultetsko());
        Long prijavaId = prijave.kreiraj(prijava);

        if (red.soba() != null) {
            Soba soba = sobaDao.findByBroj(red.soba()).orElseThrow(
                    () -> new PoslovnoPraviloException("Soba " + red.soba() + " ne postoji."));
            smjestaj.zaduzi(prijavaId, soba.getId(), red.datumZaduzenja(), red.brojKartice(), null);
            if (red.razduzeniSheet()) {
                // Razduženje ne može biti u budućnosti: za tekuću AG uzima se današnji dan, inače kraj AG.
                LocalDate danas = LocalDate.now(sat);
                LocalDate datum = godina.getDatumDo().isAfter(danas) ? danas : godina.getDatumDo();
                smjestaj.razduzi(prijavaId, datum, RazlogRazduzenja.KRAJ_GODINE, "Uvoz sheeta razduzeni");
            }
            int godinaOd = godina.getDatumOd().getYear();
            for (Map.Entry<Integer, BigDecimal> uplata : red.uplate().entrySet()) {
                int mjesec = uplata.getKey();
                int kalendar = mjesec >= 10 ? godinaOd : godinaOd + 1;
                uplate.evidentiraj(prijavaId, mjesec, uplata.getValue(), LocalDate.of(kalendar, mjesec, 1));
            }
        }
    }

    private Map<String, Long> kantoni() {
        Map<String, Long> mapa = new HashMap<>();
        for (Kanton kanton : studenti.getKantoni()) {
            if (kanton.getSifra() != null) {
                mapa.put(kanton.getSifra().toLowerCase(Locale.ROOT), kanton.getId());
            }
            if (kanton.getNaziv() != null) {
                mapa.put(kanton.getNaziv().toLowerCase(Locale.ROOT), kanton.getId());
            }
        }
        return mapa;
    }

    private static Spol spol(String tekst) {
        if (tekst == null) {
            return null;
        }
        return switch (tekst.strip().toUpperCase(Locale.ROOT)) {
            case "M" -> Spol.M;
            case "Z", "Ž" -> Spol.Z;
            default -> null;
        };
    }

    private static boolean uPeriodu(LocalDate datum, AkademskaGodina godina) {
        return !datum.isBefore(godina.getDatumOd()) && !datum.isAfter(godina.getDatumDo());
    }
}

package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.ExcelPregledDao;
import ba.sczenica.esekretar.dao.SobaDao;
import ba.sczenica.esekretar.excel.ExcelCitaoc;
import ba.sczenica.esekretar.excel.ExcelKolone;
import ba.sczenica.esekretar.excel.ExcelPisac;
import ba.sczenica.esekretar.excel.ExcelRed;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Boravak;
import ba.sczenica.esekretar.model.Kanton;
import ba.sczenica.esekretar.model.PopunjenostSobe;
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
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Uvoz Excela sekretarice i izvoz "Pregled kao Excel" (FR-21, FR-15, ESK-26).
 * Standardne kolone su SRS §8.2. Prihvaćaju se i kraći nazivi iz trenutnog fajla sekretarice.
 * Razduženi su drugi sheet, ne kolona.
 */
public class ExcelUvozService implements ExcelBackupIzvoz {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final NotifikacijaObjava BEZ_OBAVIJESTI = new NotifikacijaObjava() {
        @Override public void objavi(String kljuc, String naslov, String poruka) { }
        @Override public void ukloni(String kljuc) { }
    };
    private static final String UPLATA_ZA_MJESEC = "uplata za mjesec ";
    /** Stabilni tipovi zvonceta. Ponovni uvoz ažurira istu nepročitanu obavijest. */
    private static final List<String> POZNATI_KLJUCEVI = List.of(
            "UVOZ_IME", "UVOZ_IME_OBLIK", "UVOZ_IME_DUZINA", "UVOZ_JMBG", "UVOZ_JMBG_FAJL",
            "UVOZ_JMBG_BAZA", "UVOZ_SPOL", "UVOZ_KANTON", "UVOZ_EMAIL", "UVOZ_EMAIL_DUZINA",
            "UVOZ_UGOVOR", "UVOZ_UGOVOR_DUZINA", "UVOZ_SOBA", "UVOZ_SOBA_PUNA", "UVOZ_SOBA_SPOL",
            "UVOZ_DATUM", "UVOZ_DATUM_AG", "UVOZ_RAZDUZEN", "UVOZ_TELEFON", "UVOZ_TELEFON_RODITELJ",
            "UVOZ_LICNA", "UVOZ_ADRESA", "UVOZ_OPCINA", "UVOZ_RODITELJ", "UVOZ_FAKULTET",
            "UVOZ_CIKLUS", "UVOZ_TRAJANJE", "UVOZ_UPIS", "UVOZ_KARTICA", "UVOZ_UGOVOR_BAZA",
            "UVOZ_SOBA_UPOTREBA", "UVOZ_RAZDUZEN_DATUM");

    /** Greške uplata imaju svoj ključ po mjesecu, da jedan mjesec ne prepiše obavijest drugog. */
    private static final List<String> KLJUCEVI_UPLATA =
            List.of("UVOZ_UPLATA_IZNOS_", "UVOZ_UPLATA_BORAVAK_", "UVOZ_UPLATA_FORMAT_");

    private final StudentService studenti;
    private final PrijavaService prijave;
    private final SmjestajService smjestaj;
    private final UplataService uplate;
    private final SobaDao sobaDao;
    private final ExcelPregledDao pregledDao;
    private final AkademskaGodinaService godine;
    private final TransactionManager tx;
    private final NotifikacijaObjava obavijesti;
    private final Clock sat;

    public ExcelUvozService(StudentService studenti, PrijavaService prijave, SmjestajService smjestaj,
                            UplataService uplate, SobaDao sobaDao, ExcelPregledDao pregledDao,
                            AkademskaGodinaService godine, TransactionManager tx) {
        this(studenti, prijave, smjestaj, uplate, sobaDao, pregledDao, godine, tx,
                BEZ_OBAVIJESTI, Clock.systemDefaultZone());
    }

    public ExcelUvozService(StudentService studenti, PrijavaService prijave, SmjestajService smjestaj,
                            UplataService uplate, SobaDao sobaDao, ExcelPregledDao pregledDao,
                            AkademskaGodinaService godine, TransactionManager tx,
                            NotifikacijaObjava obavijesti) {
        this(studenti, prijave, smjestaj, uplate, sobaDao, pregledDao, godine, tx,
                obavijesti, Clock.systemDefaultZone());
    }

    public ExcelUvozService(StudentService studenti, PrijavaService prijave, SmjestajService smjestaj,
                            UplataService uplate, SobaDao sobaDao, ExcelPregledDao pregledDao,
                            AkademskaGodinaService godine, TransactionManager tx, Clock sat) {
        this(studenti, prijave, smjestaj, uplate, sobaDao, pregledDao, godine, tx, BEZ_OBAVIJESTI, sat);
    }

    public ExcelUvozService(StudentService studenti, PrijavaService prijave, SmjestajService smjestaj,
                            UplataService uplate, SobaDao sobaDao, ExcelPregledDao pregledDao,
                            AkademskaGodinaService godine, TransactionManager tx,
                            NotifikacijaObjava obavijesti, Clock sat) {
        this.studenti = Objects.requireNonNull(studenti);
        this.prijave = Objects.requireNonNull(prijave);
        this.smjestaj = Objects.requireNonNull(smjestaj);
        this.uplate = Objects.requireNonNull(uplate);
        this.sobaDao = Objects.requireNonNull(sobaDao);
        this.pregledDao = Objects.requireNonNull(pregledDao);
        this.godine = Objects.requireNonNull(godine);
        this.tx = Objects.requireNonNull(tx);
        this.obavijesti = Objects.requireNonNull(obavijesti);
        this.sat = Objects.requireNonNull(sat);
    }

    public List<ExcelRed> ucitaj(Path fajl, AkademskaGodina godina) {
        List<ExcelRed> redovi = ExcelCitaoc.procitaj(fajl);
        validiraj(redovi, godina);
        return redovi;
    }

    /**
     * Uvozi svaki red koji ima ime, jedinstven JMBG i spol. Pogrešno polje se preskače,
     * a greška ide u zvonce tek nakon uspješnog upisa. Razduženi idu prvi, dok u njihovoj sobi
     * još nema aktivnih koji su došli poslije njih.
     */
    public int uvezi(AkademskaGodina godina, List<ExcelRed> redovi) {
        List<ExcelRed> zaUvoz = redovi.stream().filter(ExcelUvozService::mozeSeUvesti)
                .sorted(Comparator.comparing(ExcelRed::razduzeniSheet).reversed()).toList();
        int broj = 0;
        if (!zaUvoz.isEmpty()) {
            Map<String, Long> kantoni = kantoni();
            broj = tx.inTransaction(() -> {
                int n = 0;
                for (ExcelRed red : zaUvoz) {
                    uveziRed(godina, red, kantoni);
                    n++;
                }
                return n;
            });
        }
        objaviGreske(redovi);
        return broj;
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
        Map<String, Soba> poBroju = new HashMap<>();
        Map<String, Integer> zauzeto = new HashMap<>();
        Map<String, Spol> spolUSobi = new HashMap<>();
        for (Soba soba : sobaDao.findAll()) {
            poBroju.put(soba.getBroj().toLowerCase(Locale.ROOT), soba);
        }
        List<PopunjenostSobe> popunjenost = sobaDao.findPopunjenost();
        if (popunjenost != null) {
            for (PopunjenostSobe p : popunjenost) {
                String broj = p.soba().getBroj().toLowerCase(Locale.ROOT);
                poBroju.putIfAbsent(broj, p.soba());
                zauzeto.put(broj, p.zauzeto());
                if (p.spolStanara() != null) {
                    spolUSobi.put(broj, p.spolStanara());
                }
            }
        }
        // Razduženi iz fajla se uvoze prvi, pa njihovu sobu mogu popuniti samo oni koji su već u bazi.
        Map<String, Integer> zauzetoUBazi = new HashMap<>(zauzeto);
        Map<String, Spol> spolUBazi = new HashMap<>(spolUSobi);
        Set<String> jmbgovi = new HashSet<>();
        Set<String> ugovori = new HashSet<>();
        for (ExcelRed red : redovi) {
            if (red.prezime() == null || red.ime() == null) {
                if (red.greske().stream().noneMatch(g -> g.contains("ime"))) {
                    red.greska("nema ime i prezime");
                }
            } else if (red.prezime().length() > 100 || red.ime().length() > 100) {
                red.greska("ime ili prezime ima više od 100 znakova");
            }
            if (red.jmbg() == null || !red.jmbg().matches("\\d{13}")) {
                red.greska("nema JMBG");
            } else if (!jmbgovi.add(red.jmbg())) {
                red.greska("JMBG se ponavlja u fajlu");
            } else {
                Optional<Student> postojeci = studenti.findByJmbg(red.jmbg());
                if (postojeci != null && postojeci.isPresent()) {
                    red.greska("JMBG već postoji u bazi");
                }
            }
            if (spol(red.spol()) == null) {
                red.greska("spol mora biti M ili Z");
            }
            if (red.kanton() != null && !kantoni.containsKey(red.kanton().toLowerCase(Locale.ROOT))) {
                red.greska("nepoznat kanton");
            }
            if (red.email() != null && (red.email().length() > 150 || !EMAIL.matcher(red.email()).matches())) {
                red.greska(red.email().length() > 150
                        ? "e-mail ima više od 150 znakova" : "e-mail nije ispravan");
            }
            if (red.brojUgovora() != null && red.brojUgovora().length() > 50) {
                red.greska("broj ugovora ima više od 50 znakova");
            } else if (red.brojUgovora() != null && !ugovori.add(red.brojUgovora().toLowerCase(Locale.ROOT))) {
                red.greska("broj ugovora se ponavlja u fajlu");
            } else if (red.brojUgovora() != null && mozeSeUvesti(red)
                    && prijave.postojiUgovor(godina.getId(), red.brojUgovora())) {
                red.greska("broj ugovora već postoji u bazi");
            }
            predugo(red, red.telefon(), 30, "telefon ima više od 30 znakova");
            predugo(red, red.brojLicne(), 20, "broj lične ima više od 20 znakova");
            predugo(red, red.adresa(), 255, "adresa ima više od 255 znakova");
            predugo(red, red.opcina(), 100, "općina ima više od 100 znakova");
            predugo(red, red.imeRoditelja(), 100, "ime roditelja ima više od 100 znakova");
            predugo(red, red.fakultet(), 150, "fakultet ima više od 150 znakova");
            predugo(red, red.godinaStudija(), 20, "godina studija ima više od 20 znakova");
            predugo(red, red.brojKartice(), 20, "broj kartice ima više od 20 znakova");
            if (red.telefoniRoditelja().stream().anyMatch(t -> t != null && t.length() > 30)) {
                red.greska("telefon roditelja ima više od 30 znakova");
            }
            if (red.trajanjeStudija() != null && (red.trajanjeStudija() < 1 || red.trajanjeStudija() > 8)) {
                red.greska("trajanje studija nije od 1 do 8");
            }
            if (red.godinaUpisa() != null && (red.godinaUpisa() < 1990 || red.godinaUpisa() > 2100)) {
                red.greska("godina upisa nije između 1990 i 2100");
            }
            if (red.razduzeniSheet()) {
                provjeriSobu(red, godina, poBroju, zauzetoUBazi, spolUBazi);
            } else {
                provjeriSobu(red, godina, poBroju, zauzeto, spolUSobi);
            }
            if (red.razduzeniSheet() && red.soba() == null) {
                red.greska("razduženi sheet traži sobu");
            }
        }
        provjeriUplate(redovi, godina);
    }

    /**
     * Ista pravila kao {@link UplataService#evidentiraj}: tačno cijena AG i samo mjesec u kojem je student
     * bio u domu. Provjera ide prije upisa, da jedna pogrešna uplata ne zaustavi uvoz svih redova.
     */
    private void provjeriUplate(List<ExcelRed> redovi, AkademskaGodina godina) {
        List<ExcelRed> saUplatama = redovi.stream()
                .filter(r -> !r.uplate().isEmpty() && smjestajSeUvozi(r))
                .toList();
        if (saUplatama.isEmpty()) {
            return;
        }
        BigDecimal cijena = uplate.getCijena(godina.getId());
        for (ExcelRed red : saUplatama) {
            Boravak boravak = new Boravak(null, red.prezime(), red.ime(), red.imeRoditelja(), red.soba(),
                    red.datumZaduzenja(), red.razduzeniSheet() ? datumRazduzenja(godina) : null);
            red.uplate().forEach((mjesec, iznos) -> {
                if (!ObracunUplata.boravio(mjesecAg(mjesec, godina), List.of(boravak), godina)) {
                    red.pogresnaUplata(mjesec, uplataVanBoravka(mjesec));
                } else if (iznos.compareTo(cijena) != 0) {
                    red.pogresnaUplata(mjesec, UPLATA_ZA_MJESEC + mjesec + " nije tačno "
                            + Izmjene.prikaz(cijena) + " KM");
                }
            });
        }
    }

    private void provjeriSobu(ExcelRed red, AkademskaGodina godina, Map<String, Soba> poBroju,
                              Map<String, Integer> zauzeto, Map<String, Spol> spolUSobi) {
        if (red.soba() == null) {
            return;
        }
        String broj = red.soba().toLowerCase(Locale.ROOT);
        Soba soba = poBroju.get(broj);
        if (soba == null) {
            red.greska("soba ne postoji");
        } else if (!soba.getStatus().uUpotrebi()) {
            red.greska("soba nije u upotrebi");
        }
        boolean datumOk = red.datumZaduzenja() != null && uPeriodu(red.datumZaduzenja(), godina);
        if (red.datumZaduzenja() == null) {
            red.greska("uz sobu treba datum zaduženja");
        } else if (!datumOk) {
            red.greska("datum zaduženja nije u periodu akademske godine");
        } else if (red.razduzeniSheet() && red.datumZaduzenja().isAfter(datumRazduzenja(godina))) {
            red.greska("razduženi student ima datum zaduženja u budućnosti");
        }
        if (soba == null || !datumOk || !mozeSeUvesti(red) || !smjestajSeUvozi(red)) {
            return;
        }
        Spol spolReda = spol(red.spol());
        int brojStanara = zauzeto.getOrDefault(broj, 0);
        Spol tu = spolUSobi.get(broj);
        if (soba.getKapacitet() > 0 && brojStanara >= soba.getKapacitet()) {
            red.greska("soba je puna");
        } else if (tu != null && spolReda != null && tu != spolReda) {
            red.greska("u sobi je drugi spol");
        } else if (spolReda != null && !red.razduzeniSheet()) {
            zauzeto.put(broj, brojStanara + 1);
            spolUSobi.putIfAbsent(broj, spolReda);
        }
    }

    private void uveziRed(AkademskaGodina godina, ExcelRed red, Map<String, Long> kantoni) {
        Student student = new Student();
        student.setPrezime(red.prezime());
        student.setIme(red.ime());
        student.setJmbg(red.jmbg());
        student.setBrojLicne(dozvoljeno(red.brojLicne(), 20, ima(red, "lične")));
        student.setSpol(spol(red.spol()));
        student.setAdresa(dozvoljeno(red.adresa(), 255, ima(red, "adresa")));
        student.setOpcina(dozvoljeno(red.opcina(), 100, ima(red, "općina")));
        student.setImeRoditelja(dozvoljeno(red.imeRoditelja(), 100, ima(red, "ime roditelja")));
        student.setEmail(email(red));
        student.setTelefon(dozvoljeno(red.telefon(), 30, ima(red, "telefon ima")));
        if (red.kanton() != null && !ima(red, "kanton")) {
            student.setKantonId(kantoni.get(red.kanton().toLowerCase(Locale.ROOT)));
        }
        int redoslijed = 1;
        for (String broj : red.telefoniRoditelja()) {
            if (broj == null || broj.length() > 30) {
                continue;
            }
            TelefonRoditelja telefon = new TelefonRoditelja();
            telefon.setBroj(broj);
            telefon.setRedoslijed(redoslijed++);
            student.getTelefoniRoditelja().add(telefon);
        }
        Long studentId = studenti.kreiraj(student);

        Prijava prijava = new Prijava();
        prijava.setStudentId(studentId);
        prijava.setAkademskaGodinaId(godina.getId());
        prijava.setFakultet(dozvoljeno(red.fakultet(), 150, ima(red, "fakultet ima")));
        prijava.setGodinaStudijaCiklus(dozvoljeno(red.godinaStudija(), 20, ima(red, "godina studija")));
        if (!ima(red, "trajanje studija")) {
            prijava.setTrajanjeStudija(red.trajanjeStudija());
        }
        if (!ima(red, "godina upisa")) {
            prijava.setGodinaUpisa(red.godinaUpisa());
        }
        prijava.setDatumPrijave(red.datumPrijave());
        prijava.setBrojUgovora(dozvoljeno(red.brojUgovora(), 50, ima(red, "ugovor")));
        String kartica = dozvoljeno(red.brojKartice(), 20, ima(red, "kartice"));
        prijava.setBrojKartice(kartica);
        prijava.setLjekarskoUvjerenje(red.ljekarsko());
        prijava.setFakultetskoUvjerenje(red.fakultetsko());
        Long prijavaId = prijave.kreiraj(prijava);

        if (smjestajSeUvozi(red)) {
            Soba soba = sobaDao.findByBroj(red.soba()).orElseThrow(
                    () -> new PoslovnoPraviloException("Soba " + red.soba() + " ne postoji."));
            smjestaj.zaduzi(prijavaId, soba.getId(), red.datumZaduzenja(), kartica, null);
            if (red.razduzeniSheet()) {
                smjestaj.razduzi(prijavaId, datumRazduzenja(godina), RazlogRazduzenja.KRAJ_GODINE, "Uvoz sheeta razduzeni");
            }
            int godinaOd = godina.getDatumOd().getYear();
            LocalDate danas = LocalDate.now(sat);
            for (Map.Entry<Integer, BigDecimal> uplata : red.uplate().entrySet()) {
                int mjesec = uplata.getKey();
                if (red.jePogresnaUplata(mjesec)) {
                    continue;
                }
                uplate.evidentiraj(prijavaId, mjesec, uplata.getValue(),
                        datumUplate(mjesec, godinaOd, danas));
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

    /**
     * Excel nema datum uplate, samo iznos po mjesecu. Datum je prvi dan tog mjeseca.
     * Ako taj dan još nije došao, uplata se vodi na dan uvoza: ručni unos ne prima budući datum.
     */
    static LocalDate datumUplate(int mjesec, int godinaOd, LocalDate danas) {
        LocalDate prvi = mjesecOd(mjesec, godinaOd).atDay(1);
        return prvi.isAfter(danas) ? danas : prvi;
    }

    private static YearMonth mjesecAg(int mjesec, AkademskaGodina godina) {
        return mjesecOd(mjesec, godina.getDatumOd().getYear());
    }

    private static YearMonth mjesecOd(int mjesec, int godinaOd) {
        return YearMonth.of(mjesec >= 10 ? godinaOd : godinaOd + 1, mjesec);
    }

    /** Razduženje ne može biti u budućnosti: za tekuću AG uzima se današnji dan, inače kraj AG. */
    private LocalDate datumRazduzenja(AkademskaGodina godina) {
        LocalDate danas = LocalDate.now(sat);
        return godina.getDatumDo().isAfter(danas) ? danas : godina.getDatumDo();
    }

    private static boolean smjestajSeUvozi(ExcelRed red) {
        return red.soba() != null && red.greske().stream().noneMatch(ExcelUvozService::kvariSmjestaj);
    }

    private static String uplataVanBoravka(int mjesec) {
        return UPLATA_ZA_MJESEC + mjesec + ", a student tada nije bio u domu";
    }

    private static boolean uPeriodu(LocalDate datum, AkademskaGodina godina) {
        return !datum.isBefore(godina.getDatumOd()) && !datum.isAfter(godina.getDatumDo());
    }

    private static void predugo(ExcelRed red, String vrijednost, int max, String poruka) {
        if (vrijednost != null && vrijednost.length() > max) {
            red.greska(poruka);
        }
    }

    /** Red se upisuje ako ima ime, spol i JMBG koji nije duplikat. Ostale greške ne zaustavljaju red. */
    private static boolean mozeSeUvesti(ExcelRed red) {
        if (red.prezime() == null || red.ime() == null || red.prezime().length() > 100 || red.ime().length() > 100) {
            return false;
        }
        if (red.jmbg() == null || !red.jmbg().matches("\\d{13}")) {
            return false;
        }
        if (spol(red.spol()) == null) {
            return false;
        }
        for (String greska : red.greske()) {
            if (greska.contains("ime i prezime") || greska.contains("„Prezime")
                    || greska.contains("više od 100 znakova") && greska.contains("ime ili prezime")
                    || greska.contains("nema JMBG") || greska.contains("JMBG se ponavlja")
                    || greska.contains("JMBG već postoji") || greska.contains("spol mora biti")) {
                return false;
            }
        }
        return true;
    }

    private static boolean kvariSmjestaj(String greska) {
        return greska.contains("soba") || greska.contains("sobi") || greska.contains("zaduženj")
                || greska.contains("zaduzenj") || greska.contains("razduž");
    }

    private static boolean ima(ExcelRed red, String dio) {
        String kljuc = dio.toLowerCase(Locale.ROOT);
        return red.greske().stream().anyMatch(g -> g.toLowerCase(Locale.ROOT).contains(kljuc));
    }

    private static String email(ExcelRed red) {
        String email = red.email();
        if (email == null || ima(red, "e-mail") || email.length() > 150 || !EMAIL.matcher(email).matches()) {
            return null;
        }
        return email;
    }

    private static String dozvoljeno(String vrijednost, int max, boolean odbij) {
        if (odbij || vrijednost == null || vrijednost.length() > max) {
            return null;
        }
        return vrijednost;
    }

    private void objaviGreske(List<ExcelRed> redovi) {
        Map<String, List<ExcelRed>> grupe = new LinkedHashMap<>();
        for (ExcelRed red : redovi) {
            for (String greska : red.greske()) {
                grupe.computeIfAbsent(greska, k -> new ArrayList<>()).add(red);
            }
        }
        Set<String> aktivni = new HashSet<>();
        for (String greska : grupe.keySet()) {
            aktivni.add(kljucGreske(greska));
        }
        for (String kljuc : POZNATI_KLJUCEVI) {
            if (!aktivni.contains(kljuc)) {
                obavijesti.ukloni(kljuc);
            }
        }
        for (String kljuc : KLJUCEVI_UPLATA) {
            for (int mjesec : ExcelKolone.MJESECI) {
                if (!aktivni.contains(kljuc + mjesec)) {
                    obavijesti.ukloni(kljuc + mjesec);
                }
            }
        }
        for (Map.Entry<String, List<ExcelRed>> grupa : grupe.entrySet()) {
            obavijesti.objavi(kljucGreske(grupa.getKey()), skrati("Uvoz: " + grupa.getKey(), 200),
                    porukaGreske(grupa.getValue()));
        }
    }

    private static String porukaGreske(List<ExcelRed> redovi) {
        StringBuilder sb = new StringBuilder();
        int sakriveno = 0;
        for (ExcelRed red : redovi) {
            String ime = Student.punoIme(red.prezime(), red.imeRoditelja(), red.ime());
            String linija = "Red " + red.brojReda() + (ime.isBlank() ? "" : " " + ime);
            int dodatak = linija.length() + (sb.isEmpty() ? 0 : 2);
            if (sb.length() + dodatak > 960) {
                sakriveno++;
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append("; ");
            }
            sb.append(linija);
        }
        if (sakriveno > 0) {
            String nastavak = "; i još " + sakriveno;
            if (sb.length() + nastavak.length() <= 1000) {
                sb.append(nastavak);
            }
        }
        return skrati(sb.toString(), 1000);
    }

    private static String kljucGreske(String greska) {
        if (greska.startsWith(UPLATA_ZA_MJESEC)) {
            String mjesec = greska.substring(UPLATA_ZA_MJESEC.length()).split("\\D", 2)[0];
            if (greska.endsWith("nije iznos")) {
                return "UVOZ_UPLATA_FORMAT_" + mjesec;
            }
            return (greska.endsWith("nije bio u domu") ? "UVOZ_UPLATA_BORAVAK_" : "UVOZ_UPLATA_IZNOS_") + mjesec;
        }
        String kljuc = switch (greska) {
            case "nema ime i prezime" -> "UVOZ_IME";
            case "ime nije u obliku „Prezime (ime roditelja) Ime“" -> "UVOZ_IME_OBLIK";
            case "ime ili prezime ima više od 100 znakova" -> "UVOZ_IME_DUZINA";
            case "nema JMBG" -> "UVOZ_JMBG";
            case "JMBG se ponavlja u fajlu" -> "UVOZ_JMBG_FAJL";
            case "JMBG već postoji u bazi" -> "UVOZ_JMBG_BAZA";
            case "spol mora biti M ili Z" -> "UVOZ_SPOL";
            case "nepoznat kanton" -> "UVOZ_KANTON";
            case "e-mail nije ispravan" -> "UVOZ_EMAIL";
            case "e-mail ima više od 150 znakova" -> "UVOZ_EMAIL_DUZINA";
            case "broj ugovora se ponavlja u fajlu" -> "UVOZ_UGOVOR";
            case "broj ugovora već postoji u bazi" -> "UVOZ_UGOVOR_BAZA";
            case "broj ugovora ima više od 50 znakova" -> "UVOZ_UGOVOR_DUZINA";
            case "soba ne postoji" -> "UVOZ_SOBA";
            case "soba nije u upotrebi" -> "UVOZ_SOBA_UPOTREBA";
            case "soba je puna" -> "UVOZ_SOBA_PUNA";
            case "u sobi je drugi spol" -> "UVOZ_SOBA_SPOL";
            case "uz sobu treba datum zaduženja" -> "UVOZ_DATUM";
            case "datum zaduženja nije u periodu akademske godine" -> "UVOZ_DATUM_AG";
            case "razduženi student ima datum zaduženja u budućnosti" -> "UVOZ_RAZDUZEN_DATUM";
            case "razduženi sheet traži sobu" -> "UVOZ_RAZDUZEN";
            case "telefon ima više od 30 znakova" -> "UVOZ_TELEFON";
            case "telefon roditelja ima više od 30 znakova" -> "UVOZ_TELEFON_RODITELJ";
            case "broj lične ima više od 20 znakova" -> "UVOZ_LICNA";
            case "adresa ima više od 255 znakova" -> "UVOZ_ADRESA";
            case "općina ima više od 100 znakova" -> "UVOZ_OPCINA";
            case "ime roditelja ima više od 100 znakova" -> "UVOZ_RODITELJ";
            case "fakultet ima više od 150 znakova" -> "UVOZ_FAKULTET";
            case "godina studija ima više od 20 znakova" -> "UVOZ_CIKLUS";
            case "trajanje studija nije od 1 do 8" -> "UVOZ_TRAJANJE";
            case "godina upisa nije između 1990 i 2100" -> "UVOZ_UPIS";
            case "broj kartice ima više od 20 znakova" -> "UVOZ_KARTICA";
            default -> "UVOZ_" + Integer.toHexString(greska.hashCode());
        };
        return kljuc.length() <= 50 ? kljuc : kljuc.substring(0, 50);
    }

    private static String skrati(String tekst, int max) {
        if (tekst == null || tekst.length() <= max) {
            return tekst == null ? "" : tekst;
        }
        return tekst.substring(0, max);
    }
}

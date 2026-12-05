package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.FotografijaDao;
import ba.sczenica.esekretar.dao.SifarnikDao;
import ba.sczenica.esekretar.dao.StudentDao;
import ba.sczenica.esekretar.dao.StudentFilter;
import ba.sczenica.esekretar.dao.StudentPregledDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.Fakultet;
import ba.sczenica.esekretar.model.Fotografija;
import ba.sczenica.esekretar.model.Kanton;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.StudentPregledRed;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import ba.sczenica.esekretar.util.SlikaUtil;
import ba.sczenica.esekretar.util.TransactionManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Studenti (FR-05): unos, izmjena, brisanje, lista s filterima i fotografija.
 * Ključevi grešaka u {@link ValidacijaException} su imena polja na formi.
 */
public class StudentService {

    /** Najveći fajl koji se uopšte čita; u bazu ide smanjena kopija. */
    static final long MAX_FAJL_FOTOGRAFIJE = 15L * 1024 * 1024;
    static final int FOTO_SIRINA = 600;
    static final int FOTO_VISINA = 800;
    /** Najviše redova u popupu globalne pretrage. */
    static final int MAX_REZULTATA_PRETRAGE = 30;

    private static final Pattern JMBG = Pattern.compile("\\d{13}");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final StudentDao studentDao;
    private final StudentPregledDao pregledDao;
    private final FotografijaDao fotografijaDao;
    private final SifarnikDao sifarnikDao;
    private final TransactionManager tx;
    private final Audit audit;

    public StudentService(StudentDao studentDao, StudentPregledDao pregledDao, FotografijaDao fotografijaDao,
                          SifarnikDao sifarnikDao, TransactionManager tx) {
        this(studentDao, pregledDao, fotografijaDao, sifarnikDao, tx, Audit.NISTA);
    }

    public StudentService(StudentDao studentDao, StudentPregledDao pregledDao, FotografijaDao fotografijaDao,
                          SifarnikDao sifarnikDao, TransactionManager tx, Audit audit) {
        this.studentDao = Objects.requireNonNull(studentDao);
        this.pregledDao = Objects.requireNonNull(pregledDao);
        this.fotografijaDao = Objects.requireNonNull(fotografijaDao);
        this.sifarnikDao = Objects.requireNonNull(sifarnikDao);
        this.tx = Objects.requireNonNull(tx);
        this.audit = Objects.requireNonNull(audit);
    }

    // --- unos i izmjena ---

    public Long kreiraj(Student s) {
        pripremi(s);
        provjeriJedinstvenost(s);
        return tx.inTransaction(() -> {
            Long id = studentDao.insert(s);
            studentDao.snimiTelefoneRoditelja(id, s.getTelefoniRoditelja());
            audit.zabiljezi(AkcijaAudita.DODAVANJE, PodrucjeAudita.STUDENT, id,
                    "Dodan student " + imeZaHistoriju(s) + identifikacija(s));
            return id;
        });
    }

    public void izmijeni(Student s) {
        Objects.requireNonNull(s.getId(), "id");
        pripremi(s);
        provjeriJedinstvenost(s);
        tx.inTransaction(() -> {
            Student stari = studentDao.findById(s.getId()).orElse(null);
            studentDao.update(s);
            studentDao.snimiTelefoneRoditelja(s.getId(), s.getTelefoniRoditelja());
            audit.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.STUDENT, s.getId(),
                    izmjene(stari, s, this::nazivKantona).opis("Izmijenjen student " + imeZaHistoriju(s)));
        });
    }

    /**
     * Briše studenta s prijavama, historijom, telefonima i fotografijom. Ako je ikad bio smješten ili
     * je nešto uplatio, ne briše se: taj trag treba za obračun i izvještaje (TC-FR05-07).
     */
    public void obrisi(Long studentId) {
        tx.inTransaction(() -> {
            if (studentDao.imaSmjestajIliUplate(studentId)) {
                throw new PoslovnoPraviloException("Student ima smještaj ili uplate, pa se ne može obrisati. "
                        + "Prijava ostaje u evidenciji (npr. kao iseljen).");
            }
            String ime = audit.student(studentId);
            studentDao.delete(studentId);
            audit.zabiljezi(AkcijaAudita.BRISANJE, PodrucjeAudita.STUDENT, studentId, "Obrisan student " + ime);
        });
    }

    public Student getStudent(Long id) {
        return studentDao.findById(id)
                .orElseThrow(() -> new PoslovnoPraviloException("Student više ne postoji u bazi."));
    }

    public Optional<Student> findByJmbg(String jmbg) {
        String j = prazanUNull(jmbg);
        return j == null ? Optional.empty() : studentDao.findByJmbg(j.replace(" ", ""));
    }

    // --- lista i pretraga (FR-14) ---

    /** Svi studenti s podacima prijave u AG, nefiltrirano; filter se primjenjuje s {@link #filtriraj}. */
    public List<StudentPregledRed> getPregled(Long godinaId) {
        return pregledDao.findByGodina(godinaId);
    }

    public List<StudentPregledRed> pretrazi(Long godinaId, StudentFilter filter) {
        return filtriraj(getPregled(godinaId), filter);
    }

    public static List<StudentPregledRed> filtriraj(List<StudentPregledRed> redovi, StudentFilter filter) {
        return redovi.stream().filter(filter::prihvata).toList();
    }

    /**
     * Globalna pretraga iz headera (FR-14, FR-11): ime, JMBG, pasoš, ugovor, soba... Kraći tekst od dva
     * znaka ne traži ništa, da popup ne izbaci pola baze na prvo slovo.
     */
    public List<StudentPregledRed> globalnaPretraga(String tekst, Long godinaId) {
        String t = prazanUNull(tekst);
        if (t == null || t.length() < 2) {
            return List.of();
        }
        return pregledDao.pretrazi(t, godinaId, MAX_REZULTATA_PRETRAGE);
    }

    public List<Kanton> getKantoni() {
        return sifarnikDao.findKantoni();
    }

    public List<String> getFakultetiPrijedlozi() {
        return sifarnikDao.findFakulteti(true).stream().map(Fakultet::getNaziv).toList();
    }

    public List<String> getOpcine() {
        return studentDao.findOpcine();
    }

    // --- fotografija ---

    public Optional<byte[]> getFotografija(Long studentId) {
        return fotografijaDao.findByStudent(studentId).map(Fotografija::getSlika);
    }

    public void snimiFotografiju(Long studentId, Path fajl) {
        try {
            if (Files.size(fajl) > MAX_FAJL_FOTOGRAFIJE) {
                throw new ValidacijaException(Map.of("fotografija", "Fotografija je veća od 15 MB."));
            }
            snimiFotografiju(studentId, Files.readAllBytes(fajl));
        } catch (IOException e) {
            throw new PoslovnoPraviloException("Fajl se ne može pročitati: " + fajl.getFileName());
        }
    }

    public void snimiFotografiju(Long studentId, byte[] sadrzaj) {
        byte[] smanjena = SlikaUtil.skaliraj(sadrzaj, FOTO_SIRINA, FOTO_VISINA)
                .orElseThrow(() -> new ValidacijaException(
                        Map.of("fotografija", "Izabrani fajl nije slika (JPG ili PNG).")));
        Fotografija f = new Fotografija();
        f.setStudentId(studentId);
        f.setSlika(smanjena);
        f.setMimeTip(SlikaUtil.MIME_JPEG);
        tx.inTransaction(() -> {
            fotografijaDao.save(f);
            audit.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.STUDENT, studentId,
                    "Snimljena fotografija studenta " + audit.student(studentId));
        });
    }

    public void obrisiFotografiju(Long studentId) {
        tx.inTransaction(() -> {
            fotografijaDao.delete(studentId);
            audit.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.STUDENT, studentId,
                    "Obrisana fotografija studenta " + audit.student(studentId));
        });
    }

    // --- historija promjena (Z-03) ---

    private String nazivKantona(Long kantonId) {
        if (kantonId == null) {
            return null;
        }
        return sifarnikDao.findKantoni().stream().filter(k -> kantonId.equals(k.getId()))
                .map(Kanton::getNaziv).findFirst().orElse(String.valueOf(kantonId));
    }

    private static String imeZaHistoriju(Student s) {
        return s.getPrezime() + " " + s.getIme();
    }

    private static String identifikacija(Student s) {
        if (s.getJmbg() != null) {
            return " (JMBG " + s.getJmbg() + ")";
        }
        return s.getBrojPasosa() == null ? "" : " (pasoš " + s.getBrojPasosa() + ")";
    }

    static Izmjene izmjene(Student stari, Student novi, Function<Long, String> kantoni) {
        Izmjene i = new Izmjene();
        if (stari == null) {
            return i;
        }
        return i.polje("ime", stari.getIme(), novi.getIme())
                .polje("prezime", stari.getPrezime(), novi.getPrezime())
                .polje("ime roditelja", stari.getImeRoditelja(), novi.getImeRoditelja())
                .polje("JMBG", stari.getJmbg(), novi.getJmbg())
                .polje("broj lične", stari.getBrojLicne(), novi.getBrojLicne())
                .polje("spol", stari.getSpol(), novi.getSpol())
                .polje("adresa", stari.getAdresa(), novi.getAdresa())
                .polje("općina", stari.getOpcina(), novi.getOpcina())
                .polje("kanton", stari.getKantonId(), novi.getKantonId(), kantoni)
                .polje("telefon", stari.getTelefon(), novi.getTelefon())
                .polje("e-mail", stari.getEmail(), novi.getEmail())
                .polje("strani", stari.isStrani(), novi.isStrani())
                .polje("država", stari.getDrzava(), novi.getDrzava())
                .polje("pasoš", stari.getBrojPasosa(), novi.getBrojPasosa())
                .polje("program razmjene", stari.getProgramRazmjene(), novi.getProgramRazmjene())
                .polje("boravak od", stari.getBoravakOd(), novi.getBoravakOd())
                .polje("boravak do", stari.getBoravakDo(), novi.getBoravakDo())
                .tekst("napomena", stari.getNapomena(), novi.getNapomena());
    }

    // --- validacija ---

    /** Sređuje unos (trim, prazno -> null) i baca ValidacijaException ako nešto ne valja. */
    void pripremi(Student s) {
        s.setIme(prazanUNull(s.getIme()));
        s.setPrezime(prazanUNull(s.getPrezime()));
        s.setImeRoditelja(prazanUNull(s.getImeRoditelja()));
        s.setJmbg(prazanUNull(s.getJmbg() == null ? null : s.getJmbg().replace(" ", "")));
        s.setBrojLicne(prazanUNull(s.getBrojLicne()));
        s.setAdresa(prazanUNull(s.getAdresa()));
        s.setOpcina(prazanUNull(s.getOpcina()));
        s.setTelefon(prazanUNull(s.getTelefon()));
        s.setEmail(prazanUNull(s.getEmail()));
        s.setDrzava(prazanUNull(s.getDrzava()));
        s.setBrojPasosa(prazanUNull(s.getBrojPasosa()));
        s.setProgramRazmjene(prazanUNull(s.getProgramRazmjene()));
        s.setNapomena(prazanUNull(s.getNapomena()));
        if (!s.isStrani()) {
            // Polja FR-11 važe samo za strane studente; domaći se vodi po JMBG-u.
            s.setDrzava(null);
            s.setBrojPasosa(null);
            s.setProgramRazmjene(null);
            s.setBoravakOd(null);
            s.setBoravakDo(null);
        }

        List<TelefonRoditelja> telefoni = new ArrayList<>();
        for (TelefonRoditelja t : s.getTelefoniRoditelja() == null ? List.<TelefonRoditelja>of()
                : s.getTelefoniRoditelja()) {
            String broj = prazanUNull(t.getBroj());
            if (broj != null) {
                telefoni.add(new TelefonRoditelja(prazanUNull(t.getOpis()), broj));
            }
        }
        s.setTelefoniRoditelja(telefoni);

        Map<String, String> g = new LinkedHashMap<>();
        obavezno(g, "prezime", "Prezime", s.getPrezime(), 100);
        obavezno(g, "ime", "Ime", s.getIme(), 100);
        duzina(g, "imeRoditelja", "Ime roditelja", s.getImeRoditelja(), 100);
        if (s.getSpol() == null) {
            g.put("spol", "Spol je obavezan.");
        }
        if (s.getJmbg() != null && !JMBG.matcher(s.getJmbg()).matches()) {
            g.put("jmbg", "JMBG mora imati tačno 13 cifara.");
        }
        if (s.isStrani()) {
            if (s.getBrojPasosa() == null) {
                g.put("brojPasosa", "Za stranog studenta je obavezan broj pasoša.");
            }
            if (s.getDrzava() == null) {
                g.put("drzava", "Za stranog studenta je obavezna država.");
            }
        } else if (s.getJmbg() == null) {
            g.put("jmbg", "JMBG je obavezan. Za stranog studenta označi \"Strani student\" i unesi pasoš.");
        }
        duzina(g, "brojLicne", "Broj lične", s.getBrojLicne(), 20);
        duzina(g, "adresa", "Adresa", s.getAdresa(), 255);
        duzina(g, "opcina", "Općina", s.getOpcina(), 100);
        duzina(g, "telefon", "Telefon", s.getTelefon(), 30);
        if (s.getEmail() != null && !EMAIL.matcher(s.getEmail()).matches()) {
            g.put("email", "E-mail nije ispravan (npr. ime@domena.ba).");
        }
        duzina(g, "email", "E-mail", s.getEmail(), 150);
        duzina(g, "drzava", "Država", s.getDrzava(), 100);
        duzina(g, "brojPasosa", "Broj pasoša", s.getBrojPasosa(), 30);
        duzina(g, "programRazmjene", "Program razmjene", s.getProgramRazmjene(), 150);
        if (s.getBoravakOd() != null && s.getBoravakDo() != null && s.getBoravakDo().isBefore(s.getBoravakOd())) {
            g.put("boravak", "Kraj boravka ne može biti prije početka.");
        }
        duzina(g, "napomena", "Napomena", s.getNapomena(), 1000);
        for (TelefonRoditelja t : telefoni) {
            if (t.getBroj().length() > 30 || (t.getOpis() != null && t.getOpis().length() > 50)) {
                g.put("telefoniRoditelja", "Broj telefona roditelja ima najviše 30, a opis 50 znakova.");
            }
        }
        if (!g.isEmpty()) {
            throw new ValidacijaException(g);
        }
    }

    private void provjeriJedinstvenost(Student s) {
        if (s.getJmbg() != null) {
            studentDao.findByJmbg(s.getJmbg())
                    .filter(drugi -> !drugi.getId().equals(s.getId()))
                    .ifPresent(drugi -> {
                        throw new ValidacijaException(Map.of("jmbg",
                                "Student s ovim JMBG-om već postoji: " + drugi.getPunoIme() + "."));
                    });
        }
        if (s.getBrojPasosa() != null) {
            studentDao.findByBrojPasosa(s.getBrojPasosa())
                    .filter(drugi -> !drugi.getId().equals(s.getId()))
                    .ifPresent(drugi -> {
                        throw new ValidacijaException(Map.of("brojPasosa",
                                "Student s ovim brojem pasoša već postoji: " + drugi.getPunoIme() + "."));
                    });
        }
    }

    static String prazanUNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }

    private static void obavezno(Map<String, String> g, String polje, String naziv, String vrijednost, int max) {
        if (vrijednost == null) {
            g.put(polje, naziv + " je obavezno polje.");
        } else {
            duzina(g, polje, naziv, vrijednost, max);
        }
    }

    private static void duzina(Map<String, String> g, String polje, String naziv, String vrijednost, int max) {
        if (vrijednost != null && vrijednost.length() > max) {
            g.put(polje, naziv + " smije imati najviše " + max + " znakova.");
        }
    }
}

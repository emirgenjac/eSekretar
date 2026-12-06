package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.ListaCekanja;
import ba.sczenica.esekretar.model.SobeSazetak;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StudentPregledRed;
import ba.sczenica.esekretar.report.Formatiranje;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * NOT pravila za studente (M-05, FR-18), za aktivnu AG:
 * <ul>
 *   <li>{@link #LISTA_CEKANJA}: neko čeka na listi, a za njegov spol ima slobodnih mjesta;</li>
 *   <li>{@link #BORAVAK}: stranom studentu boravak ističe za {@value #DANA_DO_ISTEKA} dana ili je istekao;</li>
 *   <li>{@link #BEZ_FOTOGRAFIJE}: primljen student nema fotografiju;</li>
 *   <li>{@link #UVJERENJA}: primljenom studentu fali ljekarsko ili fakultetsko uvjerenje.</li>
 * </ul>
 * Svako pravilo ima jednu obavijest (ključ = {@code notifikacija.tip}). Kad uslov prestane, obavijest se
 * ukloni. Ista poruka se ne objavljuje ponovo, pa provjera poslije svake promjene ekrana ne pravi toast
 * niti vraća obavijest koju je sekretarica već pročitala; nova poruka (npr. promijenio se broj) se objavi.
 */
public class NotifikacijaPravilaStudenata {

    public static final String LISTA_CEKANJA = "LISTA_CEKANJA_SLOBODNO";
    public static final String BORAVAK = "BORAVAK_ISTICE";
    public static final String BEZ_FOTOGRAFIJE = "BEZ_FOTOGRAFIJE";
    public static final String UVJERENJA = "NEDOSTAJU_UVJERENJA";

    public static final int DANA_DO_ISTEKA = 30;

    /** Statusi koji znače da je student (ili će biti) u domu; odbijeni i iseljeni se ne gledaju. */
    static final Set<StatusPrijave> U_TOKU =
            EnumSet.of(StatusPrijave.PRIJAVLJEN, StatusPrijave.LISTA_CEKANJA, StatusPrijave.PRIMLJEN);

    static final int IMENA_U_PORUCI = 5;

    private final AkademskaGodinaDao godinaDao;
    private final ListaCekanjaService listaCekanjaService;
    private final StudentService studentService;
    private final NotifikacijaObjava notifikacije;
    private final Clock sat;

    /** Posljednja objavljena poruka po ključu; null = obavijest nije aktivna. */
    private final Map<String, String> objavljeno = new HashMap<>();

    public NotifikacijaPravilaStudenata(AkademskaGodinaDao godinaDao, ListaCekanjaService listaCekanjaService,
                                        StudentService studentService, NotifikacijaObjava notifikacije,
                                        Clock sat) {
        this.godinaDao = Objects.requireNonNull(godinaDao);
        this.listaCekanjaService = Objects.requireNonNull(listaCekanjaService);
        this.studentService = Objects.requireNonNull(studentService);
        this.notifikacije = Objects.requireNonNull(notifikacije);
        this.sat = Objects.requireNonNull(sat);
    }

    /**
     * Provjeri sva četiri pravila i objavi ili ukloni obavijesti.
     *
     * @return broj aktivnih upozorenja (0..4)
     */
    public synchronized int provjeri() {
        Optional<AkademskaGodina> aktivna = godinaDao.findAktivna();
        if (aktivna.isEmpty()) {
            for (String kljuc : List.of(LISTA_CEKANJA, BORAVAK, BEZ_FOTOGRAFIJE, UVJERENJA)) {
                postavi(kljuc, null, null);
            }
            return 0;
        }
        Long godinaId = aktivna.get().getId();
        LocalDate danas = LocalDate.now(sat);
        List<StudentPregledRed> redovi = studentService.getPregled(godinaId);
        int aktivnih = 0;
        aktivnih += postavi(LISTA_CEKANJA, "Lista čekanja",
                porukaListeCekanja(listaCekanjaService.getLista(godinaId), listaCekanjaService.getSlobodnaMjesta()));
        aktivnih += postavi(BORAVAK, "Boravak stranih studenata", porukaBoravka(redovi, danas));
        aktivnih += postavi(BEZ_FOTOGRAFIJE, "Fotografije", porukaBezFotografije(redovi));
        aktivnih += postavi(UVJERENJA, "Uvjerenja", porukaUvjerenja(redovi));
        return aktivnih;
    }

    // --- pravila: vraćaju tekst obavijesti, ili null kad nema upozorenja ---

    /** Neko čeka, a ima slobodnih mjesta za njegov spol. */
    static String porukaListeCekanja(ListaCekanja lista, SobeSazetak sobe) {
        long m = lista.naListi(Spol.M);
        long z = lista.naListi(Spol.Z);
        boolean muski = m > 0 && sobe.slobodnoMuska() > 0;
        boolean zenski = z > 0 && sobe.slobodnoZenska() > 0;
        if (!muski && !zenski) {
            return null;
        }
        String rijec = studenata(m + z);
        StringBuilder sb = new StringBuilder("Na listi čekanja ").append(rijec.equals("studenta") ? "su " : "je ")
                .append(m + z).append(' ').append(rijec).append(", a ima slobodnih mjesta: ");
        if (muski) {
            sb.append("muška ").append(sobe.slobodnoMuska()).append(" (čeka ").append(m).append(')');
        }
        if (muski && zenski) {
            sb.append(", ");
        }
        if (zenski) {
            sb.append("ženska ").append(sobe.slobodnoZenska()).append(" (čeka ").append(z).append(')');
        }
        return sb.append(". Primi ih na ekranu Lista čekanja.").toString();
    }

    /** Strani studenti kojima boravak ističe za najviše {@value #DANA_DO_ISTEKA} dana ili je već istekao. */
    static String porukaBoravka(List<StudentPregledRed> redovi, LocalDate danas) {
        List<StudentPregledRed> istice = redovi.stream()
                .filter(r -> boravakIstice(r, danas))
                .sorted(Comparator.comparing(StudentPregledRed::boravakDo))
                .toList();
        if (istice.isEmpty()) {
            return null;
        }
        List<String> imena = istice.stream()
                .map(r -> r.punoIme() + (r.boravakDo().isBefore(danas) ? " (istekao " : " (do ")
                        + Formatiranje.datum(r.boravakDo()) + ")")
                .toList();
        return "Boravak ističe ili je istekao: " + spisak(imena) + ". Produžene datume upiši na kartici studenta.";
    }

    /** Primljeni (smješteni ili čekaju sobu) bez fotografije. */
    static String porukaBezFotografije(List<StudentPregledRed> redovi) {
        List<String> imena = redovi.stream()
                .filter(r -> r.status() == StatusPrijave.PRIMLJEN && !r.imaFotografiju())
                .map(StudentPregledRed::punoIme)
                .toList();
        if (imena.isEmpty()) {
            return null;
        }
        return imena.size() + " " + primljenih(imena.size()) + " bez fotografije: " + spisak(imena) + ".";
    }

    /** Primljeni kojima fali bar jedno uvjerenje. */
    static String porukaUvjerenja(List<StudentPregledRed> redovi) {
        List<StudentPregledRed> bez = redovi.stream()
                .filter(r -> r.status() == StatusPrijave.PRIMLJEN && r.nedostajuUvjerenja())
                .toList();
        if (bez.isEmpty()) {
            return null;
        }
        List<String> imena = bez.stream().map(r -> r.punoIme() + " (" + koje(r) + ")").toList();
        return bez.size() + " " + primljenih(bez.size()) + " bez uvjerenja: " + spisak(imena) + ".";
    }

    /** Strani student s prijavom u toku kojem boravak ističe za najviše {@value #DANA_DO_ISTEKA} dana. */
    public static boolean boravakIstice(StudentPregledRed r, LocalDate danas) {
        return r.strani() && r.boravakDo() != null && r.status() != null && U_TOKU.contains(r.status())
                && !r.boravakDo().isAfter(danas.plusDays(DANA_DO_ISTEKA));
    }

    // --- pomoćne ---

    /** Objavi ako se poruka promijenila, ukloni ako je null. Vraća 1 ako je upozorenje aktivno. */
    private int postavi(String kljuc, String naslov, String poruka) {
        String prethodna = objavljeno.get(kljuc);
        if (poruka == null) {
            if (prethodna != null || !objavljeno.containsKey(kljuc)) {
                notifikacije.ukloni(kljuc);
            }
            objavljeno.put(kljuc, null);
            return 0;
        }
        if (!poruka.equals(prethodna)) {
            notifikacije.objavi(kljuc, naslov, poruka);
            objavljeno.put(kljuc, poruka);
        }
        return 1;
    }

    private static String koje(StudentPregledRed r) {
        if (!r.ljekarskoUvjerenje() && !r.fakultetskoUvjerenje()) {
            return "ljekarsko i fakultetsko";
        }
        return r.ljekarskoUvjerenje() ? "fakultetsko" : "ljekarsko";
    }

    private static String spisak(List<String> imena) {
        String spisak = String.join(", ", imena.subList(0, Math.min(IMENA_U_PORUCI, imena.size())));
        if (imena.size() > IMENA_U_PORUCI) {
            spisak += " i još " + (imena.size() - IMENA_U_PORUCI);
        }
        return spisak;
    }

    /** 1 student, 2 studenta, 5 studenata, 21 student. */
    public static String studenata(long n) {
        long zadnje = n % 10;
        long zadnjaDva = n % 100;
        if (zadnje == 1 && zadnjaDva != 11) {
            return "student";
        }
        if (zadnje >= 2 && zadnje <= 4 && (zadnjaDva < 12 || zadnjaDva > 14)) {
            return "studenta";
        }
        return "studenata";
    }

    /** 1 primljeni student, 3 primljena studenta, 5 primljenih studenata. */
    static String primljenih(long n) {
        return switch (studenata(n)) {
            case "student" -> "primljeni student";
            case "studenta" -> "primljena studenta";
            default -> "primljenih studenata";
        };
    }
}

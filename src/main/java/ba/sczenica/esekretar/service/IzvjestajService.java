package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.IzvjestajDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.IzvjestajRed;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.MjesecUplate;
import ba.sczenica.esekretar.model.Mjeseci;
import ba.sczenica.esekretar.model.NedostajuciPodaci;
import ba.sczenica.esekretar.model.ObuhvatIzvjestaja;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.SobeSazetak;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanarSobe;
import ba.sczenica.esekretar.model.StanjeSmjestaja;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.VrstaIzvjestaja;
import ba.sczenica.esekretar.report.ExcelExporter;
import ba.sczenica.esekretar.report.Exporter;
import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.report.Formatiranje;
import ba.sczenica.esekretar.report.IzvozException;
import ba.sczenica.esekretar.report.Kolona;
import ba.sczenica.esekretar.report.PdfExporter;
import ba.sczenica.esekretar.report.TableData;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Predefinisani izvještaji i izvoz u PDF / .xlsx (FR-15, N-05). {@link #generisi} pravi {@link TableData}
 * koji se prikazuje na ekranu i izvozi bez izmjene, pa su ekran, PDF i Excel isti. Spisak za ministarstvo
 * prati format D-07 (docs/izvjestaji/ministarstvo-format.pdf).
 */
public class IzvjestajService {

    private final IzvjestajDao izvjestajDao;
    private final AkademskaGodinaDao godinaDao;
    private final SobaService sobaService;
    private final UplataService uplataService;
    private final PostavkeService postavkeService;
    private final Clock sat;
    private final Exporter pdf;
    private final Exporter excel;

    public IzvjestajService(IzvjestajDao izvjestajDao, AkademskaGodinaDao godinaDao, SobaService sobaService,
                            UplataService uplataService, PostavkeService postavkeService, Clock sat) {
        this(izvjestajDao, godinaDao, sobaService, uplataService, postavkeService, sat,
                new PdfExporter(), new ExcelExporter());
    }

    IzvjestajService(IzvjestajDao izvjestajDao, AkademskaGodinaDao godinaDao, SobaService sobaService,
                     UplataService uplataService, PostavkeService postavkeService, Clock sat,
                     Exporter pdf, Exporter excel) {
        this.izvjestajDao = Objects.requireNonNull(izvjestajDao);
        this.godinaDao = Objects.requireNonNull(godinaDao);
        this.sobaService = Objects.requireNonNull(sobaService);
        this.uplataService = Objects.requireNonNull(uplataService);
        this.postavkeService = Objects.requireNonNull(postavkeService);
        this.sat = Objects.requireNonNull(sat);
        this.pdf = Objects.requireNonNull(pdf);
        this.excel = Objects.requireNonNull(excel);
    }

    public LocalDate danas() {
        return LocalDate.now(sat);
    }

    // --- generisanje ---

    /** Po UML-u: izvještaj za AG, obuhvat "Smješteni (aktivni)". */
    public TableData generisi(VrstaIzvjestaja vrsta, Long godinaId) {
        return generisi(vrsta, godinaId, ObuhvatIzvjestaja.AKTIVNI);
    }

    public TableData generisi(VrstaIzvjestaja vrsta, Long godinaId, ObuhvatIzvjestaja obuhvat) {
        Objects.requireNonNull(vrsta, "vrsta");
        ObuhvatIzvjestaja o = obuhvat == null ? ObuhvatIzvjestaja.AKTIVNI : obuhvat;
        if (vrsta == VrstaIzvjestaja.SOBE) {
            return sobe(sobaService.getPopunjenost(), null);
        }
        AkademskaGodina ag = godina(godinaId);
        return switch (vrsta) {
            case SMJESTENI -> smjesteni(ag, o);
            case LISTA_CEKANJA -> listaCekanja(ag);
            case STRANI -> strani(ag, o);
            case UPLATE -> uplate(ag, o);
            case STATISTIKA -> statistika(ag);
            case MINISTARSTVO -> ministarstvo(ag, o);
            case SOBE -> throw new IllegalStateException();
        };
    }

    /** Studenti iz spiska za ministarstvo kojima fali neko polje iz D-07 §4 (provjera prije izvoza, §6). */
    public List<NedostajuciPodaci> nedostajuciPodaciZaMinistarstvo(Long godinaId, ObuhvatIzvjestaja obuhvat) {
        List<NedostajuciPodaci> lista = new ArrayList<>();
        for (IzvjestajRed r : ministarstvoRedovi(godinaId, obuhvat)) {
            List<String> fale = new ArrayList<>();
            provjeri(fale, r.imeRoditelja(), "ime roditelja");
            provjeri(fale, r.opcina(), "općina");
            provjeri(fale, r.adresa(), "adresa");
            provjeri(fale, r.fakultet(), "fakultet");
            provjeri(fale, r.godinaStudija(), "godina studija");
            provjeri(fale, r.trajanjeStudija(), "trajanje studija");
            provjeri(fale, r.godinaUpisa(), "godina upisa");
            provjeri(fale, r.brojUgovora(), "broj ugovora");
            provjeri(fale, r.jmbg(), "JMBG");
            if (!fale.isEmpty()) {
                lista.add(new NedostajuciPodaci(r.studentId(), r.punoIme(), fale));
            }
        }
        return lista;
    }

    private static void provjeri(List<String> fale, Object vrijednost, String polje) {
        if (vrijednost == null || (vrijednost instanceof String s && s.isBlank())) {
            fale.add(polje);
        }
    }

    // --- Ministarstvo (D-07) ---

    private List<IzvjestajRed> ministarstvoRedovi(Long godinaId, ObuhvatIzvjestaja obuhvat) {
        ObuhvatIzvjestaja o = obuhvat == null ? ObuhvatIzvjestaja.AKTIVNI : obuhvat;
        // Strani nemaju JMBG i ne ulaze u spisak; za njih je izvještaj "Strani studenti" (D-07 §2).
        return redovi(godina(godinaId).getId(), r -> o.obuhvata(r) && !r.strani());
    }

    private TableData ministarstvo(AkademskaGodina ag, ObuhvatIzvjestaja o) {
        TableData.Builder b = osnova(VrstaIzvjestaja.MINISTARSTVO, ag, o,
                "SPISAK STUDENATA SMJEŠTENIH U STUDENTSKOM DOMU")
                .naslovDokumenta("Spisak za ministarstvo AG " + ag.getNaziv())
                .podnozje("eSekretar · Spisak za ministarstvo · AG " + ag.getNaziv())
                .nazivSheeta("Ministarstvo")
                .sluzbeni(true)
                .kolona(Kolona.broj("R.br.", 6))
                .kolona(Kolona.tekst("Ime", 12))
                .kolona(Kolona.tekst("Prezime", 14))
                .kolona(Kolona.tekst("Ime roditelja", 13))
                .kolona(Kolona.tekst("Općina", 15))
                .kolona(Kolona.tekst("Adresa", 24))
                .kolona(Kolona.tekst("Fakultet", 34).sPrelomom())
                .kolona(Kolona.sifra("Godina studija / ciklus", 13).centar())
                .kolona(Kolona.broj("Trajanje studija", 10))
                .kolona(Kolona.broj("Godina upisa", 9))
                .kolona(Kolona.sifra("Broj ugovora", 18))
                .kolona(Kolona.sifra("JMBG", 15));
        List<IzvjestajRed> redovi = ministarstvoRedovi(ag.getId(), o);
        int rbr = 1;
        for (IzvjestajRed r : redovi) {
            b.red(rbr++, r.ime(), r.prezime(), prazno(r.imeRoditelja()), prazno(r.opcina()), prazno(r.adresa()),
                    prazno(r.fakultet()), prazno(r.godinaStudija()), r.trajanjeStudija(), r.godinaUpisa(),
                    prazno(r.brojUgovora()), prazno(r.jmbg()));
        }
        return b.ukupno("Ukupno studenata: " + redovi.size()).build();
    }

    // --- spiskovi ---

    private TableData smjesteni(AkademskaGodina ag, ObuhvatIzvjestaja o) {
        boolean svi = o == ObuhvatIzvjestaja.SVI;
        TableData.Builder b = osnova(VrstaIzvjestaja.SMJESTENI, ag, o, "SPISAK SMJEŠTENIH STUDENATA")
                .kolona(Kolona.broj("R.br.", 6))
                .kolona(Kolona.tekst("Prezime (ime roditelja) ime", 30))
                .kolona(Kolona.tekst("Spol", 6).centar())
                .kolona(Kolona.sifra("Soba", 8).centar())
                .kolona(Kolona.tekst("Fakultet", 30).sPrelomom())
                .kolona(Kolona.sifra("Godina studija", 10).centar())
                .kolona(Kolona.tekst("Kanton / država", 14))
                .kolona(Kolona.sifra("Kartica", 9).centar())
                .kolona(Kolona.datum("Zadužen", 12));
        if (svi) {
            b.kolona(Kolona.datum("Razdužen", 12));
        }
        List<IzvjestajRed> redovi = redovi(ag.getId(), o::obuhvata);
        int rbr = 1;
        for (IzvjestajRed r : redovi) {
            List<Object> red = new ArrayList<>(List.of(rbr++, r.punoIme()));
            red.add(r.spol() == null ? null : r.spol().getOznaka());
            red.add(r.soba());
            red.add(r.fakultet());
            red.add(r.godinaStudija());
            red.add(r.strani() ? r.drzava() : r.kantonSifra());
            red.add(r.brojKartice());
            red.add(r.datumZaduzenja());
            if (svi) {
                red.add(r.datumRazduzenja());
            }
            b.red(red);
        }
        return b.ukupno("Ukupno studenata: " + redovi.size()).build();
    }

    private TableData strani(AkademskaGodina ag, ObuhvatIzvjestaja o) {
        TableData.Builder b = osnova(VrstaIzvjestaja.STRANI, ag, o, "SPISAK STRANIH STUDENATA")
                .kolona(Kolona.broj("R.br.", 6))
                .kolona(Kolona.tekst("Prezime (ime roditelja) ime", 30))
                .kolona(Kolona.tekst("Država", 16))
                .kolona(Kolona.sifra("Broj pasoša", 14))
                .kolona(Kolona.tekst("Spol", 6).centar())
                .kolona(Kolona.tekst("Fakultet", 30).sPrelomom())
                .kolona(Kolona.sifra("Godina studija", 10).centar())
                .kolona(Kolona.sifra("Soba", 8).centar())
                .kolona(Kolona.datum("Zadužen", 12))
                .kolona(Kolona.datum("Razdužen", 12));
        List<IzvjestajRed> redovi = redovi(ag.getId(), r -> r.strani() && o.obuhvata(r));
        int rbr = 1;
        for (IzvjestajRed r : redovi) {
            b.red(rbr++, r.punoIme(), r.drzava(), r.brojPasosa(), r.spol() == null ? null : r.spol().getOznaka(),
                    r.fakultet(), r.godinaStudija(), r.soba(), r.datumZaduzenja(), r.datumRazduzenja());
        }
        return b.ukupno("Ukupno studenata: " + redovi.size()).build();
    }

    /** Lista čekanja po rangu kao na ekranu (FR-10): bodovi opadajuće, kod istih bodova ranija prijava. */
    private TableData listaCekanja(AkademskaGodina ag) {
        TableData.Builder b = osnova(VrstaIzvjestaja.LISTA_CEKANJA, ag, null, "LISTA ČEKANJA")
                .kolona(Kolona.broj("Rang", 6))
                .kolona(Kolona.tekst("Prezime (ime roditelja) ime", 30))
                .kolona(Kolona.tekst("Spol", 6).centar())
                .kolona(Kolona.tekst("Fakultet", 30).sPrelomom())
                .kolona(Kolona.sifra("Godina studija", 10).centar())
                .kolona(Kolona.tekst("Kanton / država", 14))
                .kolona(Kolona.tekst("Općina", 15))
                .kolona(Kolona.datum("Datum prijave", 12))
                .kolona(Kolona.iznos("Bodovi", 9));
        List<IzvjestajRed> redovi = new ArrayList<>(
                redovi(ag.getId(), r -> r.status() == StatusPrijave.LISTA_CEKANJA));
        redovi.sort(Comparator
                .comparing(IzvjestajRed::bodovi, Comparator.nullsLast(Comparator.<BigDecimal>reverseOrder()))
                .thenComparing(IzvjestajRed::datumPrijave, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder())));
        int rbr = 1;
        for (IzvjestajRed r : redovi) {
            b.red(rbr++, r.punoIme(), r.spol() == null ? null : r.spol().getOznaka(), r.fakultet(),
                    r.godinaStudija(), r.strani() ? r.drzava() : r.kantonSifra(), r.opcina(), r.datumPrijave(),
                    r.bodovi());
        }
        return b.ukupno("Ukupno na listi čekanja: " + redovi.size()).build();
    }

    // --- sobe ---

    /** Sobe s popunjenošću i trenutnim stanarima; isto koristi i dugme izvoza na ekranu "Sobe". */
    public TableData sobe(List<PopunjenostSobe> sobe, String opisFiltera) {
        LocalDate danas = danas();
        String podnaslov = "Stanje na dan " + Formatiranje.datum(danas)
                + (opisFiltera == null || opisFiltera.isBlank() ? "" : " · " + opisFiltera);
        TableData.Builder b = zaglavlje(TableData.builder("SOBE I POPUNJENOST"))
                .podnaslov(podnaslov)
                .naslovDokumenta("Sobe i popunjenost " + Formatiranje.datum(danas))
                .podnozje("eSekretar · Sobe i popunjenost")
                .nazivSheeta("Sobe")
                .nazivFajla("Sobe_" + danas)
                .kolona(Kolona.sifra("Soba", 8).centar())
                .kolona(Kolona.tekst("Sprat", 11))
                .kolona(Kolona.tekst("Tip", 8).centar())
                .kolona(Kolona.broj("Kapacitet", 10))
                .kolona(Kolona.broj("Zauzeto", 9))
                .kolona(Kolona.broj("Slobodno", 9))
                .kolona(Kolona.tekst("Status", 13))
                .kolona(Kolona.tekst("Stanari", 70).sPrelomom());
        int mjesta = 0;
        int zauzeto = 0;
        int slobodno = 0;
        for (PopunjenostSobe p : sobe) {
            Soba s = p.soba();
            String stanari = sobaService.getStanari(s.getId()).stream()
                    .filter(StanarSobe::isAktivan)
                    .map(StanarSobe::getPunoIme)
                    .collect(Collectors.joining("; "));
            b.red(s.getBroj(), Soba.nazivSprata(s.getSprat()), s.getTip().getOznaka(), s.getKapacitet(),
                    p.zauzeto(), p.slobodno(), s.getStatus().getNaziv(), stanari);
            if (p.uUpotrebi()) {
                mjesta += s.getKapacitet();
            }
            zauzeto += p.zauzeto();
            slobodno += p.slobodno();
        }
        String ukupno = "Ukupno soba: " + sobe.size() + " · mjesta: " + mjesta + " · zauzeto: " + zauzeto
                + " · slobodno: " + slobodno + " · popunjenost: "
                + Objects.requireNonNullElse(procenat(zauzeto, mjesta), "0 %");
        return b.ukupno(ukupno).build();
    }

    // --- uplate ---

    private TableData uplate(AkademskaGodina ag, ObuhvatIzvjestaja o) {
        List<KarticaUplata> kartice = uplataService.getMatrica(ag.getId(), danas()).stream()
                .filter(k -> o == ObuhvatIzvjestaja.SVI || k.aktivan())
                .toList();
        return matrica(ag, kartice, osnova(VrstaIzvjestaja.UPLATE, ag, o, "UPLATE I DUGOVANJA"),
                o == ObuhvatIzvjestaja.SVI);
    }

    /** Matrica uplata kako je prikazana na ekranu "Uplate" (izabrani pregled i filter). */
    public TableData matricaUplata(Long godinaId, List<KarticaUplata> kartice, String opisPregleda) {
        AkademskaGodina ag = godina(godinaId);
        TableData.Builder b = osnova(VrstaIzvjestaja.UPLATE, ag, ObuhvatIzvjestaja.AKTIVNI, "MATRICA UPLATA");
        LocalDate danas = danas();
        b.podnaslov("Akademska " + ag.getNaziv() + ". godina · stanje na dan " + Formatiranje.datum(danas)
                + (opisPregleda == null ? "" : " · " + opisPregleda))
                .nazivFajla("Uplate_matrica_" + ag.getNaziv().replace('/', '-') + "_" + danas)
                .naslovDokumenta("Matrica uplata AG " + ag.getNaziv())
                .nazivSheeta("Matrica uplata");
        return matrica(ag, kartice, b, false);
    }

    private TableData matrica(AkademskaGodina ag, List<KarticaUplata> kartice, TableData.Builder b,
                              boolean oznaciRazduzene) {
        List<YearMonth> mjeseci = ObracunUplata.mjeseci(ag);
        b.kolona(Kolona.broj("R.br.", 6))
                .kolona(Kolona.tekst("Prezime (ime roditelja) ime", 30))
                .kolona(Kolona.sifra("Soba", 7).centar());
        for (YearMonth m : mjeseci) {
            b.kolona(Kolona.iznos(Mjeseci.rimski(m.getMonthValue()), 8));
        }
        b.kolona(Kolona.iznos("Uplaćeno", 10)).kolona(Kolona.iznos("Dug", 10));

        Map<Integer, BigDecimal> zbir = new LinkedHashMap<>();
        BigDecimal uplaceno = BigDecimal.ZERO;
        BigDecimal dug = BigDecimal.ZERO;
        int duznika = 0;
        int rbr = 1;
        for (KarticaUplata k : kartice) {
            List<Object> red = new ArrayList<>();
            red.add(rbr++);
            red.add(k.punoIme() + (oznaciRazduzene && !k.aktivan() ? " (razdužen)" : ""));
            red.add(k.soba());
            for (YearMonth m : mjeseci) {
                MjesecUplate mu = k.mjesec(m.getMonthValue());
                BigDecimal iznos = mu == null || mu.uplata() == null ? null : mu.uplaceno();
                red.add(iznos);
                if (iznos != null) {
                    zbir.merge(m.getMonthValue(), iznos, BigDecimal::add);
                }
            }
            red.add(k.uplaceno());
            red.add(k.dug());
            b.red(red);
            uplaceno = uplaceno.add(k.uplaceno());
            dug = dug.add(k.dug());
            if (k.isDuznik()) {
                duznika++;
            }
        }
        if (!kartice.isEmpty()) {
            List<Object> ukupno = new ArrayList<>(List.of("", "Ukupno", ""));
            for (YearMonth m : mjeseci) {
                ukupno.add(zbir.get(m.getMonthValue()));
            }
            ukupno.add(uplaceno);
            ukupno.add(dug);
            b.istaknutRed(ukupno);
        }
        return b.ukupno("Ukupno studenata: " + kartice.size() + " · dužnika: " + duznika + " · ukupan dug: "
                + Formatiranje.iznos(dug) + " KM").build();
    }

    /** Pregled dugovanja s ekrana "Uplate" (D06-07). */
    public TableData dugovanja(Long godinaId, List<KarticaUplata> duznici, LocalDate stanjeNa) {
        AkademskaGodina ag = godina(godinaId);
        LocalDate dan = stanjeNa == null ? danas() : stanjeNa;
        TableData.Builder b = osnova(VrstaIzvjestaja.UPLATE, ag, ObuhvatIzvjestaja.AKTIVNI, "DUGOVANJA")
                .podnaslov("Akademska " + ag.getNaziv() + ". godina · stanje na dan " + Formatiranje.datum(dan))
                .naslovDokumenta("Dugovanja AG " + ag.getNaziv())
                .podnozje("eSekretar · Dugovanja · AG " + ag.getNaziv())
                .nazivSheeta("Dugovanja")
                .nazivFajla("Dugovanja_" + ag.getNaziv().replace('/', '-') + "_" + danas())
                .kolona(Kolona.broj("R.br.", 6))
                .kolona(Kolona.tekst("Prezime (ime roditelja) ime", 32))
                .kolona(Kolona.sifra("Soba", 8).centar())
                .kolona(Kolona.tekst("Neplaćeni mjeseci", 22))
                .kolona(Kolona.iznos("Dug (KM)", 12))
                .kolona(Kolona.tekst("Smještaj", 12).centar());
        BigDecimal ukupno = BigDecimal.ZERO;
        int rbr = 1;
        for (KarticaUplata k : duznici) {
            b.red(rbr++, k.punoIme(), k.soba(), Mjeseci.lista(k.neplaceniMjeseci()), k.dug(),
                    k.aktivan() ? "aktivan" : "razdužen");
            ukupno = ukupno.add(k.dug());
        }
        return b.ukupno("Ukupno dužnika: " + duznici.size() + " · ukupan dug: " + Formatiranje.iznos(ukupno)
                + " KM").build();
    }

    // --- statistika ---

    private TableData statistika(AkademskaGodina ag) {
        TableData.Builder b = osnova(VrstaIzvjestaja.STATISTIKA, ag, ObuhvatIzvjestaja.AKTIVNI, "STATISTIKA")
                .polozeno(false)
                .kolona(Kolona.tekst("Pokazatelj", 46))
                .kolona(Kolona.broj("Broj", 14))
                .kolona(Kolona.tekst("Udio", 10).centar());
        List<IzvjestajRed> sve = redovi(ag.getId(), r -> true);
        List<IzvjestajRed> aktivni = sve.stream().filter(IzvjestajRed::smjesten).toList();

        b.istaknutRed("Prijave u AG", sve.size(), null);
        for (StatusPrijave s : StatusPrijave.values()) {
            long n = sve.stream().filter(r -> r.status() == s).count();
            b.red("   " + s.getOpis(), n, procenat(n, sve.size()));
        }

        b.istaknutRed("Smješteni (aktivni)", aktivni.size(), null);
        long muski = aktivni.stream().filter(r -> r.spol() == Spol.M).count();
        long strani = aktivni.stream().filter(IzvjestajRed::strani).count();
        b.red("   muški", muski, procenat(muski, aktivni.size()));
        b.red("   ženski", aktivni.size() - muski, procenat(aktivni.size() - muski, aktivni.size()));
        b.red("   strani", strani, procenat(strani, aktivni.size()));
        long razduzeni = sve.stream().filter(r -> r.stanje() == StanjeSmjestaja.RAZDUZEN).count();
        b.red("   razduženi u toku godine (nisu u zbiru)", razduzeni, null);

        grupa(b, "Smješteni po kantonu", aktivni,
                r -> r.strani() ? "strani studenti" : r.kanton() == null ? "nije uneseno" : r.kanton());
        grupa(b, "Smješteni po fakultetu", aktivni, r -> r.fakultet() == null ? "nije uneseno" : r.fakultet());

        SobeSazetak sobe = sobaService.getSazetak(sobaService.getPopunjenost());
        b.istaknutRed("Sobe (stanje danas)", null, null);
        b.red("   mjesta u sobama u upotrebi", sobe.mjesta(), null);
        b.red("   zauzeto", sobe.zauzeto(), sobe.popunjenostProcenat() + " %");
        b.red("   slobodno u muškim sobama", sobe.slobodnoMuska(), null);
        b.red("   slobodno u ženskim sobama", sobe.slobodnoZenska(), null);

        try {
            List<KarticaUplata> kartice = uplataService.getMatrica(ag.getId(), danas());
            BigDecimal obaveza = zbir(kartice, KarticaUplata::obaveza);
            BigDecimal uplaceno = zbir(kartice, KarticaUplata::uplaceno);
            BigDecimal dug = zbir(kartice.stream().filter(KarticaUplata::isDuznik).toList(), KarticaUplata::dug);
            b.istaknutRed("Uplate do danas (KM)", null, null);
            b.red("   obaveza", obaveza, null);
            b.red("   uplaćeno", uplaceno, procenat(uplaceno, obaveza));
            b.red("   dug", dug, null);
            b.red("   broj dužnika", kartice.stream().filter(KarticaUplata::isDuznik).count(), null);
        } catch (PoslovnoPraviloException e) {
            b.istaknutRed("Uplate: " + e.getMessage(), null, null);
        }
        return b.ukupno(null).build();
    }

    private static void grupa(TableData.Builder b, String naslov, List<IzvjestajRed> redovi,
                              Function<IzvjestajRed, String> kljuc) {
        b.istaknutRed(naslov, null, null);
        Map<String, Long> broj = redovi.stream().collect(Collectors.groupingBy(kljuc, Collectors.counting()));
        broj.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .forEach(e -> b.red("   " + e.getKey(), e.getValue(), procenat(e.getValue(), redovi.size())));
    }

    private static BigDecimal zbir(List<KarticaUplata> kartice, Function<KarticaUplata, BigDecimal> polje) {
        return kartice.stream().map(polje).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // --- izvoz ---

    /**
     * Snima izvještaj u fajl. Piše se u privremeni fajl u istom folderu pa se zamijeni, tako da prekinut izvoz
     * ne ostavi pola fajla. Ako je fajl otvoren u drugom programu, poruka je iz D-07 §9 (TC-FR15-11).
     */
    public void izvezi(TableData podaci, FormatIzvoza format, Path fajl) {
        Objects.requireNonNull(podaci, "podaci");
        Objects.requireNonNull(format, "format");
        Path cilj = fajl.toAbsolutePath();
        Path folder = cilj.getParent();
        Exporter exporter = format == FormatIzvoza.PDF ? pdf : excel;
        Path privremeni = null;
        try {
            privremeni = Files.createTempFile(folder, ".esekretar-izvoz-", "." + format.ekstenzija());
            try (OutputStream out = Files.newOutputStream(privremeni)) {
                exporter.izvezi(podaci, out);
            }
            try {
                Files.move(privremeni, cilj, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(privremeni, cilj, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (FileSystemException e) {
            if (Files.exists(cilj) && (e instanceof AccessDeniedException || zauzet(e))) {
                throw new IzvozException(IzvozException.FAJL_OTVOREN, e);
            }
            throw new IzvozException("Fajl se ne može snimiti u izabrani folder: " + e.getMessage(), e);
        } catch (IOException e) {
            throw new IzvozException("Izvoz nije uspio: " + e.getMessage(), e);
        } finally {
            if (privremeni != null) {
                try {
                    Files.deleteIfExists(privremeni);
                } catch (IOException ignorisano) {
                    // privremeni fajl je već premješten ili ga nije moguće obrisati
                }
            }
        }
    }

    private static boolean zauzet(FileSystemException e) {
        String poruka = String.valueOf(e.getMessage()) + " " + String.valueOf(e.getReason());
        return poruka.contains("another process") || poruka.contains("being used");
    }

    // --- pomoćno ---

    private AkademskaGodina godina(Long godinaId) {
        if (godinaId == null) {
            throw new PoslovnoPraviloException("Izaberite akademsku godinu.");
        }
        return godinaDao.findById(godinaId)
                .orElseThrow(() -> new PoslovnoPraviloException("Akademska godina ne postoji."));
    }

    private List<IzvjestajRed> redovi(Long godinaId, Predicate<IzvjestajRed> uslov) {
        return izvjestajDao.findByGodina(godinaId).stream().filter(uslov).toList();
    }

    /** Zaglavlje ustanove iz Postavki i datum izvoza. */
    private TableData.Builder zaglavlje(TableData.Builder b) {
        PostavkeService.PostavkeEkran p = postavkeService.ucitaj();
        String naziv = p.naziv() == null || p.naziv().isBlank() ? postavkeService.nazivUstanove() : p.naziv();
        return b.ustanova(naziv, p.adresa()).datum(danas());
    }

    /** Zajednički dio izvještaja za AG: zaglavlje, podnaslov, podnožje, naziv fajla (D-07 §3, §9). */
    private TableData.Builder osnova(VrstaIzvjestaja vrsta, AkademskaGodina ag, ObuhvatIzvjestaja o,
                                     String naslov) {
        LocalDate danas = danas();
        boolean svi = vrsta.imaObuhvat() && o == ObuhvatIzvjestaja.SVI;
        String podnaslov = "Akademska " + ag.getNaziv() + ". godina · "
                + (svi ? "svi smješteni u toku godine" : "stanje na dan " + Formatiranje.datum(danas));
        return zaglavlje(TableData.builder(naslov))
                .podnaslov(podnaslov)
                .naslovDokumenta(vrsta.getNaziv() + " AG " + ag.getNaziv())
                .podnozje("eSekretar · " + vrsta.getNaziv() + " · AG " + ag.getNaziv())
                .nazivSheeta(vrsta.getNaziv())
                .nazivFajla(nazivFajla(vrsta, ag, svi, danas));
    }

    /** "Ministarstvo_2026-2027_2026-11-18" ili "Ministarstvo_2026-2027_svi_2026-11-18" (TC-FR15-10). */
    static String nazivFajla(VrstaIzvjestaja vrsta, AkademskaGodina ag, boolean svi, LocalDate datum) {
        return vrsta.getPrefiksFajla() + "_" + ag.getNaziv().replace('/', '-') + (svi ? "_svi" : "") + "_" + datum;
    }

    private static String prazno(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    /** "45,2 %"; prazno kad nema osnove. */
    static String procenat(long dio, long ukupno) {
        return procenat(BigDecimal.valueOf(dio), BigDecimal.valueOf(ukupno));
    }

    static String procenat(BigDecimal dio, BigDecimal ukupno) {
        if (ukupno.signum() == 0) {
            return null;
        }
        BigDecimal p = dio.multiply(BigDecimal.valueOf(100)).divide(ukupno, 1, RoundingMode.HALF_UP);
        return p.toPlainString().replace('.', ',') + " %";
    }
}

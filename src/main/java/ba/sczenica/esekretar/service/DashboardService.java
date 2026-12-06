package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.DashboardPodaci;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.MjesecUplate;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.PopunjenostSprata;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StudentPregledRed;
import ba.sczenica.esekretar.model.UplateMjeseca;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Dashboard (M-05, FR-17, mockup D05-09): kartice i grafikoni za aktivnu AG. Ne računa ništa svoje,
 * nego sabira ono što već daju ekrani Sobe, Lista čekanja, Uplate i Studenti, pa su brojevi isti.
 */
public class DashboardService {

    private final AkademskaGodinaDao godinaDao;
    private final SobaService sobaService;
    private final ListaCekanjaService listaCekanjaService;
    private final UplataService uplataService;
    private final StudentService studentService;
    private final Clock sat;

    public DashboardService(AkademskaGodinaDao godinaDao, SobaService sobaService,
                            ListaCekanjaService listaCekanjaService, UplataService uplataService,
                            StudentService studentService, Clock sat) {
        this.godinaDao = Objects.requireNonNull(godinaDao);
        this.sobaService = Objects.requireNonNull(sobaService);
        this.listaCekanjaService = Objects.requireNonNull(listaCekanjaService);
        this.uplataService = Objects.requireNonNull(uplataService);
        this.studentService = Objects.requireNonNull(studentService);
        this.sat = Objects.requireNonNull(sat);
    }

    /** Podaci za aktivnu AG; prazno ako aktivne AG nema. */
    public Optional<DashboardPodaci> ucitaj() {
        Optional<AkademskaGodina> aktivna = godinaDao.findAktivna();
        if (aktivna.isEmpty()) {
            return Optional.empty();
        }
        AkademskaGodina ag = aktivna.get();
        LocalDate danas = LocalDate.now(sat);

        List<PopunjenostSobe> sobe = sobaService.getPopunjenost();
        List<StudentPregledRed> studenti = studentService.getPregled(ag.getId());

        Map<StatusPrijave, Integer> poStatusu = new EnumMap<>(StatusPrijave.class);
        int strani = 0;
        int boravakIstice = 0;
        for (StudentPregledRed r : studenti) {
            if (!r.imaPrijavu()) {
                continue;
            }
            poStatusu.merge(r.status(), 1, Integer::sum);
            if (r.strani() && NotifikacijaPravilaStudenata.U_TOKU.contains(r.status())) {
                strani++;
                if (NotifikacijaPravilaStudenata.boravakIstice(r, danas)) {
                    boravakIstice++;
                }
            }
        }

        List<YearMonth> mjeseci = ObracunUplata.mjeseci(ag);
        YearMonth zavrseni = mjeseci.stream().filter(m -> m.atEndOfMonth().isBefore(danas))
                .reduce((a, b) -> b).orElse(null);
        List<KarticaUplata> kartice;
        boolean cijenaUnesena = true;
        try {
            kartice = uplataService.getMatrica(ag.getId(), danas);
        } catch (PoslovnoPraviloException e) {
            // AG bez cijene: ekran Uplate javlja istu grešku, dashboard samo ne crta uplate.
            kartice = List.of();
            cijenaUnesena = false;
        }
        BigDecimal dospjeliDug = BigDecimal.ZERO;
        int duznici = 0;
        for (KarticaUplata k : kartice) {
            if (k.dugDospjeli().signum() > 0) {
                dospjeliDug = dospjeliDug.add(k.dugDospjeli());
                duznici++;
            }
        }

        return Optional.of(new DashboardPodaci(
                ag.getId(),
                ag.getNaziv(),
                danas,
                sobaService.getSazetak(sobe),
                poSpratovima(sobe),
                poStatusu,
                listaCekanjaService.getLista(ag.getId()).naListi(),
                strani,
                boravakIstice,
                cijenaUnesena,
                cijenaUnesena ? poMjesecima(mjeseci, kartice, danas) : List.of(),
                dospjeliDug,
                duznici,
                zavrseni));
    }

    /** Sobe u upotrebi po spratu, od najnižeg; zauzeto ne prelazi kapacitet (kao {@code getSazetak}). */
    static List<PopunjenostSprata> poSpratovima(List<PopunjenostSobe> sobe) {
        Map<Integer, int[]> spratovi = new TreeMap<>();
        for (PopunjenostSobe p : sobe) {
            if (!p.uUpotrebi()) {
                continue;
            }
            int[] zbir = spratovi.computeIfAbsent(p.soba().getSprat(), k -> new int[2]);
            zbir[0] += p.soba().getKapacitet();
            zbir[1] += Math.min(p.zauzeto(), p.soba().getKapacitet());
        }
        List<PopunjenostSprata> lista = new ArrayList<>();
        spratovi.forEach((sprat, zbir) -> lista.add(new PopunjenostSprata(sprat, zbir[0], zbir[1])));
        return lista;
    }

    /** Obaveza i uplaćeno po mjesecima AG (X..VII) iz matrice uplata. */
    static List<UplateMjeseca> poMjesecima(List<YearMonth> mjeseci, List<KarticaUplata> kartice, LocalDate danas) {
        List<UplateMjeseca> lista = new ArrayList<>();
        for (YearMonth m : mjeseci) {
            boolean poceo = !m.atDay(1).isAfter(danas);
            BigDecimal obaveza = BigDecimal.ZERO;
            BigDecimal uplaceno = BigDecimal.ZERO;
            for (KarticaUplata k : kartice) {
                MjesecUplate mu = k.mjesec(m.getMonthValue());
                if (mu == null) {
                    continue;
                }
                if (poceo) {
                    obaveza = obaveza.add(mu.obaveza());
                }
                uplaceno = uplaceno.add(mu.uplaceno());
            }
            lista.add(new UplateMjeseca(m, obaveza, uplaceno, poceo));
        }
        return lista;
    }
}

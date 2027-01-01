package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanjeSmjestaja;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StudentPregledRed;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Parametri pretrage liste studenata (UML D-03, FR-14). Lista za AG se učita jednom, a filter radi
 * u memoriji (~300 redova), pa tekst pretrage nikad ne ulazi u SQL. Null polje znači "bez filtera".
 *
 * <p>Tekst se dijeli na riječi; red prolazi ako svaka riječ postoji u imenu, prezimenu, imenu roditelja,
 * JMBG-u, ličnoj, pasošu, državi, ugovoru, sobi, fakultetu, kartici, telefonu ili e-mailu. Velika slova i
 * kvačice se ne gledaju ("cehic" nalazi "Čehić").
 */
public class StudentFilter {

    /** true = samo studenti s prijavom u AG, false = samo bez prijave, null = svi. */
    private Boolean saPrijavom = Boolean.TRUE;
    private String tekst;
    private StatusPrijave status;
    private StanjeSmjestaja stanjeSmjestaja;
    private String fakultet;
    /** Godina studija ili ciklus kako je upisana u prijavi, npr. "III". */
    private String godinaStudija;
    private Long kantonId;
    private Spol spol;
    private String opcina;
    private Boolean strani;
    private boolean bezFotografije;
    private boolean nedostajuUvjerenja;

    public boolean prihvata(StudentPregledRed red) {
        if (saPrijavom != null && saPrijavom != red.imaPrijavu()) {
            return false;
        }
        if (status != null && status != red.status()) {
            return false;
        }
        if (stanjeSmjestaja != null && stanjeSmjestaja != red.stanjeSmjestaja()) {
            return false;
        }
        if (fakultet != null && !fakultet.equalsIgnoreCase(red.fakultet())) {
            return false;
        }
        if (godinaStudija != null && !normalizuj(godinaStudija).equals(normalizuj(red.godinaStudijaCiklus()))) {
            return false;
        }
        if (kantonId != null && !kantonId.equals(red.kantonId())) {
            return false;
        }
        if (spol != null && spol != red.spol()) {
            return false;
        }
        if (opcina != null && !opcina.isBlank() && !normalizuj(opcina).equals(normalizuj(red.opcina()))) {
            return false;
        }
        if (strani != null && strani != red.strani()) {
            return false;
        }
        if (bezFotografije && red.imaFotografiju()) {
            return false;
        }
        if (nedostajuUvjerenja && !red.nedostajuUvjerenja()) {
            return false;
        }
        return odgovaraTekstu(red);
    }

    private boolean odgovaraTekstu(StudentPregledRed red) {
        if (tekst == null || tekst.isBlank()) {
            return true;
        }
        String polja = Stream.of(red.ime(), red.prezime(), red.imeRoditelja(), red.jmbg(), red.brojLicne(),
                        red.brojPasosa(), red.drzava(), red.brojUgovora(), red.soba(), red.fakultet(), red.brojKartice(),
                        red.telefon(), red.email())
                .filter(Objects::nonNull)
                .map(StudentFilter::normalizuj)
                .collect(Collectors.joining("\u0000"));
        return Arrays.stream(normalizuj(tekst).split("\\s+"))
                .filter(r -> !r.isEmpty())
                .allMatch(polja::contains);
    }

    /** Mala slova, bez kvačica (č, ć, š, ž, đ -> c, c, s, z, d). */
    static String normalizuj(String s) {
        if (s == null) {
            return "";
        }
        String bez = Normalizer.normalize(s.strip(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return bez.replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT);
    }

    public Boolean getSaPrijavom() {
        return saPrijavom;
    }

    public void setSaPrijavom(Boolean saPrijavom) {
        this.saPrijavom = saPrijavom;
    }

    public String getTekst() {
        return tekst;
    }

    public void setTekst(String tekst) {
        this.tekst = tekst;
    }

    public StatusPrijave getStatus() {
        return status;
    }

    public void setStatus(StatusPrijave status) {
        this.status = status;
    }

    public StanjeSmjestaja getStanjeSmjestaja() {
        return stanjeSmjestaja;
    }

    public void setStanjeSmjestaja(StanjeSmjestaja stanjeSmjestaja) {
        this.stanjeSmjestaja = stanjeSmjestaja;
    }

    public String getFakultet() {
        return fakultet;
    }

    public void setFakultet(String fakultet) {
        this.fakultet = fakultet;
    }

    public String getGodinaStudija() {
        return godinaStudija;
    }

    public void setGodinaStudija(String godinaStudija) {
        this.godinaStudija = godinaStudija;
    }

    public Long getKantonId() {
        return kantonId;
    }

    public void setKantonId(Long kantonId) {
        this.kantonId = kantonId;
    }

    public Spol getSpol() {
        return spol;
    }

    public void setSpol(Spol spol) {
        this.spol = spol;
    }

    public String getOpcina() {
        return opcina;
    }

    public void setOpcina(String opcina) {
        this.opcina = opcina;
    }

    public Boolean getStrani() {
        return strani;
    }

    public void setStrani(Boolean strani) {
        this.strani = strani;
    }

    public boolean isBezFotografije() {
        return bezFotografije;
    }

    public void setBezFotografije(boolean bezFotografije) {
        this.bezFotografije = bezFotografije;
    }

    public boolean isNedostajuUvjerenja() {
        return nedostajuUvjerenja;
    }

    public void setNedostajuUvjerenja(boolean nedostajuUvjerenja) {
        this.nedostajuUvjerenja = nedostajuUvjerenja;
    }
}

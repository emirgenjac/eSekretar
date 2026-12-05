package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Prijava iz izvorne AG ponuđena za prenos u novu AG (M-04, FR-13, mockup D05-07).
 *
 * @param zadnjaSoba     broj sobe iz zadnjeg smještaja u izvornoj AG ili null
 * @param prijavaUCilju  student već ima prijavu u ciljnoj AG, pa se ne može prenijeti
 * @param dug            dug iz izvorne AG (samo upozorenje) ili null ako nije računat
 */
public record KandidatZaPrenos(
        long prijavaId,
        long studentId,
        String ime,
        String prezime,
        String imeRoditelja,
        StatusPrijave status,
        String fakultet,
        String godinaStudijaCiklus,
        Integer trajanjeStudija,
        Integer godinaUpisa,
        String brojKartice,
        String zadnjaSoba,
        boolean prijavaUCilju,
        BigDecimal dug) {

    /** Godine studija kako ih sekretarica piše u Excelu. */
    static final List<String> GODINE_STUDIJA = List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII");

    public String getPunoIme() {
        if (imeRoditelja == null || imeRoditelja.isBlank()) {
            return prezime + " " + ime;
        }
        return prezime + " (" + imeRoditelja + ") " + ime;
    }

    public KandidatZaPrenos saDugom(BigDecimal noviDug) {
        return new KandidatZaPrenos(prijavaId, studentId, ime, prezime, imeRoditelja, status, fakultet,
                godinaStudijaCiklus, trajanjeStudija, godinaUpisa, brojKartice, zadnjaSoba, prijavaUCilju, noviDug);
    }

    public boolean mozeSePrenijeti() {
        return !prijavaUCilju;
    }

    public boolean primljenIliIseljen() {
        return status == StatusPrijave.PRIMLJEN || status == StatusPrijave.ISELJEN;
    }

    public boolean imaDug() {
        return dug != null && dug.signum() > 0;
    }

    /** Godina studija kao broj (I = 1), ili 0 kad je upisano nešto drugo (npr. "apsolvent"). */
    public int godinaStudija() {
        return godinaStudijaCiklus == null ? 0 : GODINE_STUDIJA.indexOf(godinaStudijaCiklus.trim()) + 1;
    }

    /** Završna godina: godina studija je jednaka trajanju (npr. IV od 4). */
    public boolean zavrsnaGodina() {
        int g = godinaStudija();
        return g > 0 && trajanjeStudija != null && g >= trajanjeStudija;
    }

    /** Sljedeća godina studija ("II" -> "III"); ista ako je završna ili nije rimski broj. */
    public String sljedecaGodinaStudija() {
        int g = godinaStudija();
        if (g == 0 || zavrsnaGodina() || g >= GODINE_STUDIJA.size()) {
            return godinaStudijaCiklus;
        }
        return GODINE_STUDIJA.get(g);
    }
}

package ba.sczenica.esekretar.model;

/**
 * Prijava koja se može zadužiti u sobu (dijalog D06-03): PRIJAVLJEN ili PRIMLJEN, bez aktivnog smještaja.
 * Lista čekanja ide preko "Primi" (M-03), pa ovdje nije.
 */
public record KandidatZaSmjestaj(
        Long prijavaId,
        String ime,
        String prezime,
        String imeRoditelja,
        Spol spol,
        StatusPrijave status,
        String fakultet,
        String godinaStudijaCiklus,
        String brojKartice) {

    /** "Prezime (ImeRoditelja) Ime", kao u Excelu sekretarice. */
    public String getPunoIme() {
        if (imeRoditelja == null || imeRoditelja.isBlank()) {
            return prezime + " " + ime;
        }
        return prezime + " (" + imeRoditelja + ") " + ime;
    }

    /** Tekst za izbor u dijalogu: "Mujić (Hasan) Imran — Ekonomski, I". */
    public String getOpis() {
        StringBuilder sb = new StringBuilder(getPunoIme());
        String dodatak = String.join(", ", java.util.stream.Stream.of(fakultet, godinaStudijaCiklus)
                .filter(s -> s != null && !s.isBlank()).toList());
        if (!dodatak.isEmpty()) {
            sb.append(" — ").append(dodatak);
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return getOpis();
    }
}

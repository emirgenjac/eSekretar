package ba.sczenica.esekretar.model;

/** Sačuvan custom upit (tabela {@code upit_sablon}). */
public record UpitSablon(long id, String naziv, String definicija) {

    @Override
    public String toString() {
        return naziv;
    }
}

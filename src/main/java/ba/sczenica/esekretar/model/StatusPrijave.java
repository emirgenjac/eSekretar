package ba.sczenica.esekretar.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Status prijave i dozvoljeni prelazi (dijagram stanja D-03, docs/dijagrami/stanja-prijave.png).
 * Status se mijenja samo kroz {@code PrijavaService.promijeniStatus}, koji provjerava {@link #mozePreciU}.
 */
public enum StatusPrijave {
    PRIJAVLJEN("prijavljen"),
    LISTA_CEKANJA("lista čekanja"),
    PRIMLJEN("primljen"),
    ODBIJEN("odbijen"),
    ISELJEN("iseljen");

    private final String opis;

    StatusPrijave(String opis) {
        this.opis = opis;
    }

    public String getOpis() {
        return opis;
    }

    public Set<StatusPrijave> dozvoljeniPrelazi() {
        return switch (this) {
            case PRIJAVLJEN -> EnumSet.of(LISTA_CEKANJA, PRIMLJEN, ODBIJEN);
            case LISTA_CEKANJA -> EnumSet.of(PRIMLJEN, ODBIJEN);
            case PRIMLJEN -> EnumSet.of(ISELJEN);
            case ODBIJEN, ISELJEN -> EnumSet.noneOf(StatusPrijave.class);
        };
    }

    public boolean mozePreciU(StatusPrijave novi) {
        return novi != null && dozvoljeniPrelazi().contains(novi);
    }

    @Override
    public String toString() {
        return opis;
    }
}

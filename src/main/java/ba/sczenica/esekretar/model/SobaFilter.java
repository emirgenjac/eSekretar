package ba.sczenica.esekretar.model;

/**
 * Filteri na ekranu Sobe. null znači "svi".
 */
public record SobaFilter(Integer sprat, TipSobe tip, boolean samoSaSlobodnimMjestima) {

    public static SobaFilter svi() {
        return new SobaFilter(null, null, false);
    }

    public boolean odgovara(PopunjenostSobe p) {
        if (sprat != null && p.soba().getSprat() != sprat) {
            return false;
        }
        if (tip != null && p.soba().getTip() != tip) {
            return false;
        }
        return !samoSaSlobodnimMjestima || p.imaSlobodnih();
    }
}

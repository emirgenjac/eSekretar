package ba.sczenica.esekretar.query;

/**
 * Operator filtera custom upita. Skup po tipu je iz ER-modela §6 (FR-16).
 * Ime konstante ide u JSON šablona, nikad u SQL.
 */
public enum OperatorUpita {
    JEDNAKO("="),
    RAZLICITO("≠"),
    SADRZI("sadrži"),
    POCINJE("počinje sa"),
    PRAZNO("je prazno"),
    MANJE("<"),
    MANJE_JEDNAKO("≤"),
    VECE(">"),
    VECE_JEDNAKO("≥"),
    IZMEDJU("između"),
    JEDNO_OD("jedno od");

    private final String labela;

    OperatorUpita(String labela) {
        this.labela = labela;
    }

    public String labela() {
        return labela;
    }

    public boolean dozvoljenZa(TipPolja tip) {
        return switch (tip) {
            case TEKST -> this == JEDNAKO || this == RAZLICITO || this == SADRZI || this == POCINJE || this == PRAZNO;
            case BROJ, NOVAC, DATUM -> this == JEDNAKO || this == RAZLICITO || this == MANJE || this == MANJE_JEDNAKO
                    || this == VECE || this == VECE_JEDNAKO || this == IZMEDJU || this == PRAZNO;
            case DA_NE -> this == JEDNAKO;
            case IZBOR -> this == JEDNAKO || this == JEDNO_OD;
        };
    }

    /** "je prazno" nema vrijednost. */
    public boolean bezVrijednosti() {
        return this == PRAZNO;
    }

    public boolean traziDvijeVrijednosti() {
        return this == IZMEDJU;
    }

    public boolean traziListu() {
        return this == JEDNO_OD;
    }

    @Override
    public String toString() {
        return labela;
    }
}

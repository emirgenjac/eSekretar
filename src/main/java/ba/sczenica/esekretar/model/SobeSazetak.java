package ba.sczenica.esekretar.model;

/** Brojke iznad pregleda soba (mjesta, zauzeto, slobodno po tipu, popunjenost). */
public record SobeSazetak(int mjesta, int zauzeto, int slobodnoMuska, int slobodnoZenska) {

    public int slobodno() {
        return slobodnoMuska + slobodnoZenska;
    }

    /** Popunjenost u procentima, zaokruženo na cijeli broj. */
    public int popunjenostProcenat() {
        return mjesta == 0 ? 0 : Math.round(zauzeto * 100f / mjesta);
    }
}

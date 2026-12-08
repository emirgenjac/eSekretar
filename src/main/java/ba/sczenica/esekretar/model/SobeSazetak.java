package ba.sczenica.esekretar.model;

/**
 * Brojke iznad pregleda soba. Slobodno za M i za Ž može se preklapati:
 * prazna soba je dostupna objema spolovima, pa se njen kapacitet računa u oba.
 */
public record SobeSazetak(int mjesta, int zauzeto, int slobodnoMuska, int slobodnoZenska) {

    /** Stvarno slobodna mjesta, bez duplog brojanja praznih soba. */
    public int slobodno() {
        return Math.max(0, mjesta - zauzeto);
    }

    /** Popunjenost u procentima, zaokruženo na cijeli broj. */
    public int popunjenostProcenat() {
        return mjesta == 0 ? 0 : Math.round(zauzeto * 100f / mjesta);
    }
}

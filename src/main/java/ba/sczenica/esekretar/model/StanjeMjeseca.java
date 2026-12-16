package ba.sczenica.esekretar.model;

/** Kako se mjesec prikazuje u matrici uplata (mockup D06-05). */
public enum StanjeMjeseca {
    /** Student još nije bio u domu (sivo, "—"). */
    PRIJE_ZADUZENJA,
    /** Student je razdužen prije ovog mjeseca (prazno). */
    POSLIJE_RAZDUZENJA,
    /** Postoji uplata. */
    PLACENO,
    /** Postoji uplata, a student je razdužen prije ovog mjeseca: preplata koju treba vratiti. */
    ZA_POVRAT,
    /** Mjesec je počeo, student je bio u domu, a uplate nema (crveno). */
    NEPLACENO,
    /** Mjesec još nije počeo (prazno, "nije dospjelo"). */
    NIJE_DOSPJELO
}

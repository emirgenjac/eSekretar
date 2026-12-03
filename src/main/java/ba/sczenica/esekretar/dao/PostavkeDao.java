package ba.sczenica.esekretar.dao;

/** Ključ-vrijednost iz tabele {@code postavka} (FR-20). */
public interface PostavkeDao {

    /**
     * @return vrijednost ili {@code null} ako je polje prazno
     * @throws IllegalStateException ako ključ ne postoji
     */
    String vrijednost(String kljuc);

    /** @return broj izmijenjenih redova (0 ako ključ ne postoji) */
    int sacuvaj(String kljuc, String vrijednost);
}

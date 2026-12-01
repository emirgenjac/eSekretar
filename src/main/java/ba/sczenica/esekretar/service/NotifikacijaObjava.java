package ba.sczenica.esekretar.service;

/**
 * Objava notifikacije (zvonce + toast, FR-18). Implementacija dolazi iz
 * NotifikacijaService (E-04). Ključ je {@code notifikacija.tip} (npr. BACKUP_ZASTARIO) i služi
 * da se ista notifikacija ne ponavlja dok je stara aktivna.
 */
public interface NotifikacijaObjava {

    void objavi(String kljuc, String naslov, String poruka);

    /** Uklanja aktivnu notifikaciju s datim ključem, ako postoji. */
    void ukloni(String kljuc);
}

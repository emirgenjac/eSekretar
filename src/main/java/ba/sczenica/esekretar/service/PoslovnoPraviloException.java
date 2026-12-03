package ba.sczenica.esekretar.service;

/** Prekršeno poslovno pravilo (npr. soba puna). Kontroler poruku prikazuje korisniku. */
public class PoslovnoPraviloException extends RuntimeException {
    public PoslovnoPraviloException(String poruka) {
        super(poruka);
    }
}

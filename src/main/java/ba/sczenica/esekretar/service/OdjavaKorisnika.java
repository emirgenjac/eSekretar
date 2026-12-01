package ba.sczenica.esekretar.service;

/**
 * Odjava trenutnog korisnika i povratak na prijavu (E-03).
 * Poziva se nakon uspješnog restore-a, jer se podaci o korisnicima mogu promijeniti.
 */
public interface OdjavaKorisnika {

    void odjaviIPonovoPrijavi();
}

package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.model.StatusPrijave;

/** Prelaz statusa prijave koji nije na dijagramu stanja D-03 (npr. odbijen -> primljen). */
public class NedozvoljenPrelazStatusaException extends PoslovnoPraviloException {

    public NedozvoljenPrelazStatusaException(StatusPrijave stari, StatusPrijave novi) {
        super("Prijava sa statusom „" + stari.getOpis() + "“ ne može preći u „" + novi.getOpis() + "“.");
    }
}

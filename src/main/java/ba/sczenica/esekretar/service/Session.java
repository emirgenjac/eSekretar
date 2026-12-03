package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Korisnik;
import java.util.Objects;
import java.util.Optional;

/** Prijavljeni korisnik i aktivna akademska godina. Živi samo u memoriji. */
public final class Session {

    private Korisnik korisnik;
    private AkademskaGodina aktivnaGodina;

    public void otvori(Korisnik korisnik, AkademskaGodina aktivnaGodina) {
        this.korisnik = Objects.requireNonNull(korisnik, "korisnik");
        this.aktivnaGodina = aktivnaGodina;
    }

    public void zatvori() {
        korisnik = null;
        aktivnaGodina = null;
    }

    public boolean otvorena() {
        return korisnik != null;
    }

    public Korisnik korisnik() {
        return korisnik;
    }

    public Long korisnikId() {
        return korisnik == null ? null : korisnik.getId();
    }

    public Optional<AkademskaGodina> aktivnaGodina() {
        return Optional.ofNullable(aktivnaGodina);
    }
}

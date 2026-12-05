package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.PodrucjeAudita;

/**
 * Bilježenje promjena u historiju (Z-03, FR-22). Servisi zovu {@link #zabiljezi} poslije uspješne promjene,
 * unutar svoje transakcije, pa poništena promjena ne ostavlja trag. Greška pri upisu ne ruši posao
 * (audit je Could), samo se zapiše u log aplikacije.
 */
public interface Audit {

    /** Za testove i servise napravljene bez audita: ništa ne bilježi. */
    Audit NISTA = new Audit() {
        @Override
        public void zabiljezi(AkcijaAudita akcija, PodrucjeAudita podrucje, Long entitetId, String opis) {
        }

        @Override
        public String studentPrijave(Long prijavaId) {
            return "prijava " + prijavaId;
        }

        @Override
        public String student(Long studentId) {
            return "student " + studentId;
        }
    };

    void zabiljezi(AkcijaAudita akcija, PodrucjeAudita podrucje, Long entitetId, String opis);

    /** "Prezime Ime" studenta čija je prijava, za početak opisa. */
    String studentPrijave(Long prijavaId);

    /** "Prezime Ime" studenta. */
    String student(Long studentId);
}

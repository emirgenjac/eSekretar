package ba.sczenica.esekretar.model;

import java.util.List;

/**
 * Šta je prenos upisao (korak 3 čarobnjaka).
 *
 * @param novePrijave id-jevi novih prijava u ciljnoj AG
 * @param preskoceno  odabrani koji su u međuvremenu dobili prijavu u ciljnoj AG
 */
public record RezultatPrenosa(List<Long> novePrijave, int preskoceno) {

    public int preneseno() {
        return novePrijave.size();
    }
}

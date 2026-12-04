package ba.sczenica.esekretar.model;

import java.util.List;

/**
 * Student kojem fale polja za spisak ministarstva (D-07 §6).
 *
 * @param polja nazivi polja koja fale, npr. ["adresa", "godina upisa"]
 */
public record NedostajuciPodaci(Long studentId, String punoIme, List<String> polja) {

    public NedostajuciPodaci {
        polja = List.copyOf(polja);
    }

    /** "Kovačević (Edin) Tarik: adresa, godina upisa" */
    public String opis() {
        return punoIme + ": " + String.join(", ", polja);
    }
}

package ba.sczenica.esekretar.service;

import java.util.Map;

/** Pogrešan unos; greske = polje -> poruka (UML D-03). */
public class ValidacijaException extends RuntimeException {
    private final Map<String, String> greske;

    public ValidacijaException(Map<String, String> greske) {
        super(String.join("\n", greske.values()));
        this.greske = Map.copyOf(greske);
    }

    /** Jedna greška koja nije vezana za konkretno polje (ključ "opste"). */
    public ValidacijaException(String poruka) {
        this(Map.of("opste", poruka));
    }

    public Map<String, String> getGreske() {
        return greske;
    }
}

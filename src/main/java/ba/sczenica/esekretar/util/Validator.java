package ba.sczenica.esekretar.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Jednostavna validacija formi (poruke na bosanskom).
 */
public final class Validator {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern JMBG = Pattern.compile("^\\d{13}$");

    private final List<String> errors = new ArrayList<>();

    public Validator requireNotBlank(String label, String value) {
        if (value == null || value.isBlank()) {
            errors.add(label + " je obavezno polje.");
        }
        return this;
    }

    public Validator requireEmail(String label, String value) {
        if (value == null || value.isBlank()) {
            errors.add(label + " je obavezno polje.");
        } else if (!EMAIL.matcher(value.trim()).matches()) {
            errors.add(label + " nije ispravan e-mail.");
        }
        return this;
    }

    public Validator requireJmbgOptional(String label, String value) {
        if (value != null && !value.isBlank() && !JMBG.matcher(value.trim()).matches()) {
            errors.add(label + " mora imati tačno 13 cifara.");
        }
        return this;
    }

    public Validator requireMaxLength(String label, String value, int max) {
        if (value != null && value.length() > max) {
            errors.add(label + " smije imati najviše " + max + " znakova.");
        }
        return this;
    }

    public boolean isValid() {
        return errors.isEmpty();
    }

    public List<String> errors() {
        return List.copyOf(errors);
    }

    public String joinedErrors() {
        return String.join("\n", errors);
    }

    public void throwIfInvalid() {
        if (!isValid()) {
            throw new IllegalArgumentException(joinedErrors());
        }
    }

    public static void requireNonNull(Object value, String name) {
        Objects.requireNonNull(value, name + " ne smije biti null");
    }
}

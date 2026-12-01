package ba.sczenica.esekretar.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidatorTest {

    @Test
    void acceptsValidEmail() {
        Validator validator = new Validator().requireEmail("E-mail", "sekretarica@sczenica.ba");
        assertTrue(validator.isValid());
    }

    @Test
    void rejectsBlankRequiredField() {
        Validator validator = new Validator().requireNotBlank("Ime", "  ");
        assertFalse(validator.isValid());
    }

    @Test
    void rejectsInvalidJmbg() {
        Validator validator = new Validator().requireJmbgOptional("JMBG", "123");
        assertFalse(validator.isValid());
    }
}

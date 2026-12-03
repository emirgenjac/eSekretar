package ba.sczenica.esekretar.util;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MysqlOpcijeFajlTest {

    @Test
    void pisePodatkeIBriseFajlPriZatvaranju() throws Exception {
        Path putanja;
        try (MysqlOpcijeFajl f = MysqlOpcijeFajl.napravi("localhost", 3306, "esekretar", "a\\b\"c")) {
            putanja = f.putanja();
            String s = Files.readString(putanja);
            assertTrue(s.startsWith("[client]\n"));
            assertTrue(s.contains("user=\"esekretar\""));
            assertTrue(s.contains("password=\"a\\\\b\\\"c\""));
            assertEquals("--defaults-extra-file=" + putanja.toAbsolutePath(), f.argument());
        }
        assertFalse(Files.exists(putanja));
    }
}

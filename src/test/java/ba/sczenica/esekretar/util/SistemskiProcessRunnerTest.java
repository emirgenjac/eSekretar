package ba.sczenica.esekretar.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SistemskiProcessRunnerTest {

    private static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    @TempDir Path tmp;

    @Test
    void preusmjeravaUlazIIzlazUFajlove() throws Exception {
        Path program = tmp.resolve("Kopiraj.java");
        Files.writeString(program, "public class Kopiraj { public static void main(String[] a) throws Exception {"
                + " System.in.transferTo(System.out); System.err.print(\"upozorenje\"); } }");
        Path ulaz = tmp.resolve("ulaz.txt");
        Path izlaz = tmp.resolve("izlaz.txt");
        Files.writeString(ulaz, "šđčćž sadržaj");

        ProcessRunner.Rezultat r = new SistemskiProcessRunner()
                .pokreni(List.of(JAVA, program.toString()), ulaz, izlaz, Duration.ofMinutes(1));

        assertTrue(r.uspjesno(), r.greska());
        assertTrue(r.greska().endsWith("upozorenje"));
        assertEquals("šđčćž sadržaj", Files.readString(izlaz));
    }

    @Test
    void vracaIzlazniKodGreske() throws Exception {
        Path program = tmp.resolve("Padni.java");
        Files.writeString(program, "public class Padni { public static void main(String[] a) { System.exit(3); } }");

        ProcessRunner.Rezultat r = new SistemskiProcessRunner()
                .pokreni(List.of(JAVA, program.toString()), null, null, Duration.ofMinutes(1));

        assertFalse(r.uspjesno());
        assertEquals(3, r.izlazniKod());
    }

    @Test
    void nepostojeciProgramSeRazlikujeOdNepostojecegFajla() {
        String nema = tmp.resolve("nema").toString();
        SistemskiProcessRunner runner = new SistemskiProcessRunner();

        assertThrows(ProgramNijePokrenutException.class,
                () -> runner.pokreni(List.of(nema), null, null, Duration.ofMinutes(1)));

        IOException e = assertThrows(IOException.class,
                () -> runner.pokreni(List.of(JAVA, "-version"), Path.of(nema), null, Duration.ofMinutes(1)));
        assertFalse(e instanceof ProgramNijePokrenutException);
    }
}

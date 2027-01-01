package ba.sczenica.esekretar.util;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/** Pokretanje vanjskog procesa. Izdvojeno da se BackupService može testirati bez MySQL-a. */
public interface ProcessRunner {

    /**
     * Pokreće komandu i čeka da završi.
     *
     * @param komanda  program i argumenti
     * @param ulaz     fajl koji ide na standardni ulaz, ili {@code null}
     * @param izlaz    fajl u koji ide standardni izlaz, ili {@code null} (izlaz se odbacuje)
     * @param timeout  najduže čekanje
     * @throws ProgramNijePokrenutException ako program ne postoji ili se ne može pokrenuti
     */
    Rezultat pokreni(List<String> komanda, Path ulaz, Path izlaz, Duration timeout)
            throws IOException, InterruptedException;

    /** Izlazni kod i tekst greške (stderr). */
    record Rezultat(int izlazniKod, String greska) {

        public boolean uspjesno() {
            return izlazniKod == 0;
        }
    }
}

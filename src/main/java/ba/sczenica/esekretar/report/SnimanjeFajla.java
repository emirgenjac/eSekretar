package ba.sczenica.esekretar.report;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

/**
 * Snimanje izvezenog fajla (izvještaji, PDF kartica). Piše se u privremeni fajl u istom folderu pa se
 * zamijeni, tako da prekinut izvoz ne ostavi pola fajla. Ako je fajl otvoren u drugom programu, poruka je
 * iz D-07 §9 (TC-FR15-11).
 */
public final class SnimanjeFajla {

    /** Upisuje sadržaj fajla. */
    @FunctionalInterface
    public interface Pisac {
        void pisi(OutputStream izlaz) throws IOException;
    }

    private SnimanjeFajla() {
    }

    public static void snimi(Path fajl, String ekstenzija, Pisac pisac) {
        Objects.requireNonNull(pisac, "pisac");
        Path cilj = fajl.toAbsolutePath();
        Path folder = cilj.getParent();
        Path privremeni = null;
        try {
            privremeni = Files.createTempFile(folder, ".esekretar-izvoz-", "." + ekstenzija);
            try (OutputStream out = Files.newOutputStream(privremeni)) {
                pisac.pisi(out);
            }
            try {
                Files.move(privremeni, cilj, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(privremeni, cilj, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (FileSystemException e) {
            if (Files.exists(cilj) && (e instanceof AccessDeniedException || zauzet(e))) {
                throw new IzvozException(IzvozException.FAJL_OTVOREN, e);
            }
            throw new IzvozException("Fajl se ne može snimiti u izabrani folder: " + e.getMessage(), e);
        } catch (IOException e) {
            throw new IzvozException("Izvoz nije uspio: " + e.getMessage(), e);
        } finally {
            if (privremeni != null) {
                try {
                    Files.deleteIfExists(privremeni);
                } catch (IOException ignorisano) {
                    // privremeni fajl je već premješten ili ga nije moguće obrisati
                }
            }
        }
    }

    private static boolean zauzet(FileSystemException e) {
        String poruka = String.valueOf(e.getMessage()) + " " + String.valueOf(e.getReason());
        return poruka.contains("another process") || poruka.contains("being used");
    }
}

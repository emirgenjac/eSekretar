package ba.sczenica.esekretar.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

/**
 * Privremeni fajl s opcijama za mysql/mysqldump ({@code --defaults-extra-file}),
 * da lozinka ne bude vidljiva u komandnoj liniji (npr. u Task Manageru).
 * Fajl se briše pri zatvaranju.
 */
public final class MysqlOpcijeFajl implements AutoCloseable {

    private final Path putanja;

    private MysqlOpcijeFajl(Path putanja) {
        this.putanja = putanja;
    }

    public static MysqlOpcijeFajl napravi(String host, int port, String korisnik, String lozinka) throws IOException {
        Path fajl;
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            fajl = Files.createTempFile("esekretar-mysql-", ".cnf",
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        } else {
            // Windows: fajl u korisnikovom TEMP folderu, koji je dostupan samo tom korisniku.
            fajl = Files.createTempFile("esekretar-mysql-", ".cnf");
        }
        String sadrzaj = "[client]\n"
                + "host=" + host + "\n"
                + "port=" + port + "\n"
                + "user=" + navodnici(korisnik) + "\n"
                + "password=" + navodnici(lozinka) + "\n";
        try {
            Files.writeString(fajl, sadrzaj, StandardCharsets.UTF_8);
        } catch (IOException e) {
            Files.deleteIfExists(fajl);
            throw e;
        }
        return new MysqlOpcijeFajl(fajl);
    }

    public Path putanja() {
        return putanja;
    }

    /** Argument koji mora biti prvi iza imena programa. */
    public String argument() {
        return "--defaults-extra-file=" + putanja.toAbsolutePath();
    }

    @Override
    public void close() throws IOException {
        Files.deleteIfExists(putanja);
    }

    /** MySQL option fajl: vrijednost u navodnicima, s escapeovanim \ i ". */
    static String navodnici(String vrijednost) {
        return "\"" + vrijednost.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}

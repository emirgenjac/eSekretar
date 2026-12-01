package ba.sczenica.esekretar.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Podiže razvojni MySQL iz {@code docker-compose.yml} (port 3307, korisnik esekretar).
 * Ne dira lokalni MySQL na 3306.
 */
public final class DockerDevMysql {

    private static final Logger log = LoggerFactory.getLogger(DockerDevMysql.class);

    private DockerDevMysql() {
    }

    public static void ensureRunning() throws IOException {
        Path composeFile = findComposeFile();
        if (composeFile == null) {
            throw new IOException(
                    "db.provision=docker, ali docker-compose.yml nije pronađen polazeći od "
                            + Path.of("").toAbsolutePath());
        }

        log.info("Pokrećem razvojni MySQL (docker compose)...");
        ProcessBuilder builder = new ProcessBuilder("docker", "compose", "up", "-d", "--wait");
        builder.directory(composeFile.getParent().toFile());
        builder.redirectErrorStream(true);
        builder.inheritIO();

        Process process;
        try {
            process = builder.start();
        } catch (IOException ex) {
            throw new IOException(
                    "Docker nije dostupan. Instaliraj i pokreni Docker Desktop, pa probaj ponovo.",
                    ex);
        }

        try {
            boolean finished = process.waitFor(6, TimeUnit.MINUTES);
            if (!finished) {
                process.destroyForcibly();
                throw new IOException("Razvojni MySQL nije spreman nakon 6 minuta.");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("Prekinuto pokretanje razvojnog MySQL-a.", ex);
        }

        if (process.exitValue() != 0) {
            throw new IOException(
                    "Docker nije pokrenuo razvojni MySQL (exit " + process.exitValue()
                            + "). Pokreni Docker Desktop i probaj ponovo.");
        }
        log.info("Razvojni MySQL je spreman");
    }

    private static Path findComposeFile() {
        Path dir = Path.of("").toAbsolutePath();
        for (int i = 0; i < 4 && dir != null; i++) {
            Path candidate = dir.resolve("docker-compose.yml");
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
            dir = dir.getParent();
        }
        return null;
    }
}

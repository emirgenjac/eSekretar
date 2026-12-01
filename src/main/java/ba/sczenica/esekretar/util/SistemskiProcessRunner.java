package ba.sczenica.esekretar.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/** Pokreće proces preko {@link ProcessBuilder}. */
public class SistemskiProcessRunner implements ProcessRunner {

    private static final int MAKS_ZNAKOVA_GRESKE = 4000;

    @Override
    public Rezultat pokreni(List<String> komanda, Path ulaz, Path izlaz, Duration timeout)
            throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(komanda);
        pb.redirectInput(ulaz == null ? ProcessBuilder.Redirect.PIPE : ProcessBuilder.Redirect.from(ulaz.toFile()));
        pb.redirectOutput(izlaz == null ? ProcessBuilder.Redirect.DISCARD : ProcessBuilder.Redirect.to(izlaz.toFile()));
        Process proces = pb.start();
        if (ulaz == null) {
            proces.getOutputStream().close();
        }
        CompletableFuture<String> greska = CompletableFuture.supplyAsync(() -> procitaj(proces.getErrorStream()));
        if (!proces.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
            proces.destroyForcibly();
            proces.waitFor(5, TimeUnit.SECONDS);
            return new Rezultat(-1, "Prekoračeno vrijeme izvršavanja (" + timeout.toMinutes() + " min)");
        }
        try {
            return new Rezultat(proces.exitValue(), greska.get(5, TimeUnit.SECONDS));
        } catch (ExecutionException | java.util.concurrent.TimeoutException e) {
            return new Rezultat(proces.exitValue(), "");
        }
    }

    private static String procitaj(InputStream in) {
        try (in) {
            String tekst = new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
            return tekst.length() > MAKS_ZNAKOVA_GRESKE ? tekst.substring(0, MAKS_ZNAKOVA_GRESKE) : tekst;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

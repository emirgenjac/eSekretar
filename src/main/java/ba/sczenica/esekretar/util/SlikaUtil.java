package ba.sczenica.esekretar.util;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import javax.imageio.ImageIO;

/**
 * Smanjuje fotografiju prije snimanja u bazu (student_fotografija je MEDIUMBLOB, NFR-08).
 * Rezultat je uvijek JPEG; providna pozadina PNG-a postaje bijela.
 */
public final class SlikaUtil {

    public static final String MIME_JPEG = "image/jpeg";

    private SlikaUtil() {
    }

    /** Prazno ako bajtovi nisu slika koju ImageIO zna pročitati (JPG, PNG, GIF, BMP). */
    public static Optional<byte[]> skaliraj(byte[] original, int maxSirina, int maxVisina) {
        BufferedImage ulaz;
        try {
            ulaz = ImageIO.read(new ByteArrayInputStream(original));
        } catch (IOException e) {
            return Optional.empty();
        }
        if (ulaz == null) {
            return Optional.empty();
        }
        double faktor = Math.min(1.0, Math.min((double) maxSirina / ulaz.getWidth(),
                (double) maxVisina / ulaz.getHeight()));
        int sirina = Math.max(1, (int) Math.round(ulaz.getWidth() * faktor));
        int visina = Math.max(1, (int) Math.round(ulaz.getHeight() * faktor));

        BufferedImage izlaz = new BufferedImage(sirina, visina, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = izlaz.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, sirina, visina);
            g.drawImage(ulaz, 0, 0, sirina, visina, null);
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(izlaz, "jpg", out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Optional.of(out.toByteArray());
    }
}

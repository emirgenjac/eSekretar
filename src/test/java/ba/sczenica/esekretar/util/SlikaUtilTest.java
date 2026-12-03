package ba.sczenica.esekretar.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class SlikaUtilTest {

    private static byte[] png(int sirina, int visina) throws IOException {
        BufferedImage img = new BufferedImage(sirina, visina, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    @Test
    void velikaSlikaSeSmanjujeUJpegSOdnosomStrana() throws IOException {
        byte[] jpeg = SlikaUtil.skaliraj(png(1200, 1600), 600, 800).orElseThrow();
        BufferedImage rez = ImageIO.read(new ByteArrayInputStream(jpeg));
        assertEquals(600, rez.getWidth());
        assertEquals(800, rez.getHeight());
        assertEquals((byte) 0xFF, jpeg[0]);
        assertEquals((byte) 0xD8, jpeg[1], "JPEG zaglavlje");
    }

    @Test
    void malaSlikaSeNePovecava() throws IOException {
        BufferedImage rez = ImageIO.read(new ByteArrayInputStream(
                SlikaUtil.skaliraj(png(300, 200), 600, 800).orElseThrow()));
        assertEquals(300, rez.getWidth());
        assertEquals(200, rez.getHeight());
    }

    @Test
    void fajlKojiNijeSlika() {
        assertTrue(SlikaUtil.skaliraj("nije slika".getBytes(), 600, 800).isEmpty());
    }
}

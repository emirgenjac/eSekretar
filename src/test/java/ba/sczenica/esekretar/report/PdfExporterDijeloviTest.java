package ba.sczenica.esekretar.report;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class PdfExporterDijeloviTest {

    @Test
    void uskeKoloneOstajuUJednomDijelu() {
        List<List<Integer>> dijelovi = PdfExporter.dijeloviKolona(new float[] {40, 40, 40}, 150);
        assertEquals(List.of(List.of(0, 1, 2)), dijelovi);
    }

    @Test
    void sirokeKoloneSeDijeleIPonavljajuPrvu() {
        List<List<Integer>> dijelovi = PdfExporter.dijeloviKolona(new float[] {50, 80, 80, 40}, 140);
        assertEquals(List.of(List.of(0, 1), List.of(0, 2), List.of(0, 3)), dijelovi);
    }
}

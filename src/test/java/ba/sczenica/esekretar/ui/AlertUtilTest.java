package ba.sczenica.esekretar.ui;

import javafx.scene.control.Alert.AlertType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AlertUtilTest {

    @Test
    void naslovProzoraJeNaBosanskom() {
        assertEquals("Greška", AlertUtil.naslov(AlertType.ERROR));
        assertEquals("Upozorenje", AlertUtil.naslov(AlertType.WARNING));
        assertEquals("Obavještenje", AlertUtil.naslov(AlertType.INFORMATION));
        assertEquals("Potvrda", AlertUtil.naslov(AlertType.CONFIRMATION));
    }
}

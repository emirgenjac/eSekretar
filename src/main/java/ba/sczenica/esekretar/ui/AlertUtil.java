package ba.sczenica.esekretar.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;

import java.util.Optional;

public final class AlertUtil {

    /** Dugmad na bosanskom umjesto JavaFX zadanih "OK", "Cancel" i "Close". */
    public static final ButtonType U_REDU = new ButtonType("U redu", ButtonData.OK_DONE);
    public static final ButtonType ODUSTANI = new ButtonType("Odustani", ButtonData.CANCEL_CLOSE);
    public static final ButtonType ZATVORI = new ButtonType("Zatvori", ButtonData.CANCEL_CLOSE);

    private AlertUtil() {
    }

    /**
     * Alert s dugmadi i naslovom na bosanskom: potvrda ima "U redu" i "Odustani", ostali samo "U redu".
     * Naslov prozora je zadano "Greška", "Upozorenje", "Obavještenje" ili "Potvrda" umjesto JavaFX
     * "Error", "Warning", "Information" i "Confirmation"; pozivalac ga može promijeniti.
     */
    public static Alert alert(Alert.AlertType type, String message) {
        Alert alert = type == Alert.AlertType.CONFIRMATION
                ? new Alert(type, message, U_REDU, ODUSTANI)
                : new Alert(type, message, U_REDU);
        alert.setTitle(naslov(type));
        return alert;
    }

    /** Zadani naslov prozora za vrstu poruke. */
    static String naslov(Alert.AlertType type) {
        return switch (type) {
            case ERROR -> "Greška";
            case WARNING -> "Upozorenje";
            case CONFIRMATION -> "Potvrda";
            case INFORMATION -> "Obavještenje";
            case NONE -> "";
        };
    }

    public static void info(String title, String message) {
        show(Alert.AlertType.INFORMATION, title, message);
    }

    public static void warn(String title, String message) {
        show(Alert.AlertType.WARNING, title, message);
    }

    public static void error(String title, String message) {
        show(Alert.AlertType.ERROR, title, message);
    }

    public static boolean confirm(String title, String message) {
        Alert alert = alert(Alert.AlertType.CONFIRMATION, message);
        alert.setTitle(title);
        alert.setHeaderText(null);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == U_REDU;
    }

    private static void show(Alert.AlertType type, String title, String message) {
        Alert alert = alert(type, message);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}

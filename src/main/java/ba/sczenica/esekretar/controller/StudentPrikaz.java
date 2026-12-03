package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.StatusPrijave;
import javafx.scene.control.Label;

/** Zajednički prikaz za ekrane studenata: bedž statusa prijave i DA/prazno za uvjerenja. */
final class StudentPrikaz {

    private StudentPrikaz() {
    }

    static void bedz(Label label, StatusPrijave status) {
        label.getStyleClass().removeIf(c -> c.startsWith("stu-badge"));
        if (status == null) {
            label.setText("");
            label.setVisible(false);
            label.setManaged(false);
            return;
        }
        label.setText(status.getOpis());
        label.getStyleClass().addAll("stu-badge", "stu-badge-" + status.name().toLowerCase());
        label.setVisible(true);
        label.setManaged(true);
    }

    static String da(boolean b) {
        return b ? "DA" : "";
    }
}

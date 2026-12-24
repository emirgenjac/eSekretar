package ba.sczenica.esekretar.controller;

import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;

/** Visina prozora dijaloga dok je otvoren. */
final class ProzorDijaloga {

    private ProzorDijaloga() {
    }

    /**
     * Prozor dijaloga se sam ne poveća kad se poruka pokaže ili promijeni, pa bi dugmad na dnu ostala odsječena.
     * Zato se poslije svake promjene ovih poruka visina prozora ponovo izračuna.
     */
    static void pratiPoruke(DialogPane dijalog, Label... poruke) {
        InvalidationListener promjena = o -> Platform.runLater(() -> {
            if (dijalog.getScene() != null && dijalog.getScene().getWindow() != null) {
                dijalog.getScene().getWindow().sizeToScene();
            }
        });
        for (Label poruka : poruke) {
            poruka.managedProperty().addListener(promjena);
            poruka.textProperty().addListener(promjena);
        }
    }
}

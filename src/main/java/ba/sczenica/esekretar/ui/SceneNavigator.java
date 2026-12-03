package ba.sczenica.esekretar.ui;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.Tema;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;

public final class SceneNavigator {

    private final Stage stage;
    private final AppContext appContext;
    private Tema tema = Tema.SVIJETLA;

    public SceneNavigator(Stage stage, AppContext appContext) {
        this.stage = Objects.requireNonNull(stage, "stage");
        this.appContext = Objects.requireNonNull(appContext, "appContext");
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
    }

    public Stage stage() {
        return stage;
    }

    public void showMain() {
        setRoot("/view/main.fxml");
    }

    public void showLogin() {
        setRoot("/view/login.fxml");
    }

    /** Svijetla ili tamna tema odmah, bez restarta. */
    public void primijeniTemu(Tema tema) {
        this.tema = tema == null ? Tema.SVIJETLA : tema;
        Application.setUserAgentStylesheet(this.tema == Tema.TAMNA
                ? new PrimerDark().getUserAgentStylesheet()
                : new PrimerLight().getUserAgentStylesheet());
        oznaciTemu();
    }

    public void setRoot(String fxmlClasspath) {
        try {
            Parent root = load(fxmlClasspath);
            Scene scene = stage.getScene();
            if (scene == null) {
                scene = new Scene(root, 1100, 700);
                URL css = getClass().getResource("/css/app.css");
                if (css != null) {
                    scene.getStylesheets().add(css.toExternalForm());
                }
                URL tamna = getClass().getResource("/css/theme-tamna.css");
                if (tamna != null) {
                    scene.getStylesheets().add(tamna.toExternalForm());
                }
                stage.setScene(scene);
            } else {
                scene.setRoot(root);
            }
            oznaciTemu();
        } catch (IOException ex) {
            throw new IllegalStateException("Ne mogu učitati FXML: " + fxmlClasspath, ex);
        }
    }

    private void oznaciTemu() {
        if (stage.getScene() == null || stage.getScene().getRoot() == null) {
            return;
        }
        stage.getScene().getRoot().getStyleClass().remove("tamna");
        if (tema == Tema.TAMNA) {
            stage.getScene().getRoot().getStyleClass().add("tamna");
        }
    }

    public <T> T load(String fxmlClasspath) throws IOException {
        URL url = Objects.requireNonNull(
                getClass().getResource(fxmlClasspath),
                "FXML nije na classpathu: " + fxmlClasspath);
        FXMLLoader loader = new FXMLLoader(url);
        loader.setControllerFactory(appContext.controllerFactory());
        return loader.load();
    }
}

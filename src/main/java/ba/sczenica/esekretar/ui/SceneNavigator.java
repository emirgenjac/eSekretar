package ba.sczenica.esekretar.ui;

import atlantafx.base.theme.PrimerLight;
import ba.sczenica.esekretar.config.AppContext;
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
                stage.setScene(scene);
            } else {
                scene.setRoot(root);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Ne mogu učitati FXML: " + fxmlClasspath, ex);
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

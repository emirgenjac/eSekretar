package ba.sczenica.esekretar;

import ba.sczenica.esekretar.config.AppConfig;
import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.config.Database;
import ba.sczenica.esekretar.config.DockerDevMysql;
import ba.sczenica.esekretar.service.DemoPodaci;
import ba.sczenica.esekretar.ui.AlertUtil;
import ba.sczenica.esekretar.ui.SceneNavigator;
import java.util.Locale;
import javafx.application.Application;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Main extends Application {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    private AppContext appContext;

    public static void main(String[] args) {
        // Kalendar u poljima za datum uzima jezik sistema, pa bi na engleskom Windowsu bio na engleskom.
        Locale.setDefault(Locale.forLanguageTag("bs-Latn-BA"));
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        try {
            AppConfig config = AppConfig.load();
            if (config.provisionDocker()) {
                DockerDevMysql.ensureRunning();
            }
            Database database = new Database(config);
            database.migrate();

            appContext = new AppContext(config, database);
            if (config.demoPodaci()) {
                new DemoPodaci(appContext.studentService(), appContext.prijavaService(),
                        appContext.akademskaGodinaService()).upisiAkoJePrazno();
            }
            appContext.automatskiBackup().pokreni();
            SceneNavigator navigator = new SceneNavigator(stage, appContext);
            appContext.setNavigator(navigator);

            if (config.prijavaUkljucena()) {
                navigator.showLogin();
            } else {
                navigator.showMain();
            }
            stage.setTitle("eSekretar");
            stage.setMinWidth(960);
            stage.setMinHeight(600);
            stage.show();
            log.info("eSekretar pokrenut");
        } catch (Exception ex) {
            log.error("Neuspješno pokretanje aplikacije", ex);
            AlertUtil.error("Pokretanje",
                    "Aplikacija se nije mogla pokrenuti.\n\n" + ex.getMessage()
                            + "\n\nProvjeri config.properties i da MySQL radi.");
            throw new IllegalStateException("Pokretanje nije uspjelo", ex);
        }
    }

    @Override
    public void stop() {
        if (appContext != null) {
            appContext.close();
        }
    }
}

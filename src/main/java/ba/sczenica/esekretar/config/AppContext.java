package ba.sczenica.esekretar.config;

import ba.sczenica.esekretar.ui.SceneNavigator;
import javafx.util.Callback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.util.Objects;

/**
 * Ručni DI kontejner + FXML controller factory.
 * Kontroleri mogu imati konstruktor {@code (AppContext)} ili bez argumenata.
 */
public final class AppContext implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AppContext.class);

    private final AppConfig config;
    private final Database database;
    private SceneNavigator navigator;

    public AppContext(AppConfig config, Database database) {
        this.config = Objects.requireNonNull(config, "config");
        this.database = Objects.requireNonNull(database, "database");
    }

    public AppConfig config() {
        return config;
    }

    public Database database() {
        return database;
    }

    public SceneNavigator navigator() {
        return navigator;
    }

    public void setNavigator(SceneNavigator navigator) {
        this.navigator = navigator;
    }

    public Callback<Class<?>, Object> controllerFactory() {
        return type -> {
            try {
                Constructor<?> withContext = findConstructor(type, AppContext.class);
                if (withContext != null) {
                    return withContext.newInstance(this);
                }
                Constructor<?> noArg = type.getDeclaredConstructor();
                noArg.setAccessible(true);
                return noArg.newInstance();
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Ne mogu kreirati kontroler: " + type.getName(), ex);
            }
        };
    }

    private static Constructor<?> findConstructor(Class<?> type, Class<?> param) {
        try {
            Constructor<?> ctor = type.getDeclaredConstructor(param);
            ctor.setAccessible(true);
            return ctor;
        } catch (NoSuchMethodException ex) {
            return null;
        }
    }

    @Override
    public void close() {
        try {
            database.close();
        } catch (Exception ex) {
            log.warn("Greška pri zatvaranju baze", ex);
        }
    }
}

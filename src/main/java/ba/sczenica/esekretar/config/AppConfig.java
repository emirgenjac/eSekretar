package ba.sczenica.esekretar.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Properties;

/**
 * Učitava lokalni {@code config.properties} (van Gita).
 * Redoslijed: {@code ./config.properties}, {@code ./config/config.properties},
 * pa classpath {@code config.example.properties} kao fallback za razvoj.
 */
public final class AppConfig {

    private final Properties properties;

    private AppConfig(Properties properties) {
        this.properties = properties;
    }

    public static AppConfig load() throws IOException {
        Properties props = new Properties();

        Path cwd = Path.of("config.properties");
        Path nested = Path.of("config", "config.properties");

        if (Files.isRegularFile(cwd)) {
            try (Reader reader = Files.newBufferedReader(cwd)) {
                props.load(reader);
            }
        } else if (Files.isRegularFile(nested)) {
            try (Reader reader = Files.newBufferedReader(nested)) {
                props.load(reader);
            }
        } else {
            try (InputStream in = AppConfig.class.getClassLoader()
                    .getResourceAsStream("config.example.properties")) {
                if (in == null) {
                    throw new IOException(
                            "Nema config.properties. Kopiraj config.example.properties → config.properties.");
                }
                props.load(in);
            }
        }

        require(props, "db.url");
        require(props, "db.user");
        return new AppConfig(props);
    }

    private static void require(Properties props, String key) throws IOException {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IOException("Nedostaje obavezno svojstvo: " + key);
        }
    }

    public String dbUrl() {
        return property("db.url");
    }

    public String dbUser() {
        return property("db.user");
    }

    public String dbPassword() {
        return properties.getProperty("db.password", "");
    }

    public int poolSize() {
        String raw = properties.getProperty("db.pool.size", "5");
        return Integer.parseInt(raw.trim());
    }

    public boolean flywayEnabled() {
        return Boolean.parseBoolean(properties.getProperty("flyway.enabled", "true"));
    }

    /** Razvoj: upiši demo studente i prijave (M-01) ako je tabela student prazna. Produkcija: false. */
    public boolean demoPodaci() {
        return Boolean.parseBoolean(properties.getProperty("demo.podaci", "false").trim());
    }

    /**
     * Ekran prijave. Podrazumijevano isključeno dok ostali moduli nisu gotovi:
     * aplikacija se otvara ravno na glavni prozor. Uključi sa {@code prijava.ukljucena=true}.
     */
    public boolean prijavaUkljucena() {
        return Boolean.parseBoolean(properties.getProperty("prijava.ukljucena", "false").trim());
    }

    /**
     * Razvojni Docker MySQL. Uključeno samo za lokalni port 3307, tako da
     * produkcijski URL ne pokrene kontejner čak i ako je zastavica ostala.
     */
    public boolean provisionDocker() {
        if (!"docker".equalsIgnoreCase(properties.getProperty("db.provision", "").trim())) {
            return false;
        }
        String url = dbUrl();
        return url.contains("//localhost:3307/") || url.contains("//127.0.0.1:3307/");
    }

    public String property(String key) {
        return Objects.requireNonNull(properties.getProperty(key), key);
    }
}

package ba.sczenica.esekretar.service;

import java.net.URI;
import java.util.Objects;

/**
 * Podaci za spajanje mysqldump/mysql alata na bazu.
 * Pune se iz config.properties (E-01); lozinka nikad ne ide u komandnu liniju.
 */
public record PodaciKonekcije(String host, int port, String baza, String korisnik, String lozinka) {

    public PodaciKonekcije {
        Objects.requireNonNull(host, "host");
        Objects.requireNonNull(baza, "baza");
        Objects.requireNonNull(korisnik, "korisnik");
        lozinka = lozinka == null ? "" : lozinka;
        if (baza.isBlank()) {
            throw new IllegalArgumentException("Naziv baze nije postavljen");
        }
    }

    /**
     * Pravi podatke iz JDBC URL-a, npr. {@code jdbc:mysql://localhost:3306/esekretar?useSSL=false}.
     * Ako port nije naveden, koristi se 3306.
     */
    public static PodaciKonekcije izJdbcUrl(String jdbcUrl, String korisnik, String lozinka) {
        Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        if (!jdbcUrl.startsWith("jdbc:mysql://")) {
            throw new IllegalArgumentException("Očekivan jdbc:mysql:// URL: " + jdbcUrl);
        }
        URI uri = URI.create(jdbcUrl.substring("jdbc:".length()));
        String host = uri.getHost() == null ? "localhost" : uri.getHost();
        int port = uri.getPort() == -1 ? 3306 : uri.getPort();
        String putanja = uri.getPath() == null ? "" : uri.getPath();
        String baza = putanja.startsWith("/") ? putanja.substring(1) : putanja;
        return new PodaciKonekcije(host, port, baza, korisnik, lozinka);
    }

    @Override
    public String toString() {
        return "PodaciKonekcije[host=" + host + ", port=" + port + ", baza=" + baza
                + ", korisnik=" + korisnik + ", lozinka=***]";
    }
}

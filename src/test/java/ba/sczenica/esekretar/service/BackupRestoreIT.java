package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.impl.BackupZapisDaoImpl;
import ba.sczenica.esekretar.model.BackupFajl;
import ba.sczenica.esekretar.model.VrstaBackupa;
import ba.sczenica.esekretar.util.SistemskiProcessRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * FR-19 prihvatanje: "restore vraća poznati dataset", na pravom MySQL-u.
 * Preskače se ako nisu zadani system properties (dok tim ne odluči kako se rade IT testovi):
 * {@code -Desekretar.it.db.url=jdbc:mysql://localhost:3306/esekretar_it -Desekretar.it.db.user=...
 * -Desekretar.it.db.password=... -Desekretar.it.mysqldump=/usr/bin/mysqldump}.
 * Baza iz URL-a mora postojati i biti testna, jer je test briše i u nju postavlja V1 šemu.
 */
class BackupRestoreIT {

    private static final byte[] FOTO = {(byte) 0xFF, (byte) 0xD8, 0x00, 0x27, 0x5C, 0x0A, (byte) 0xFF, (byte) 0xD9};

    @TempDir Path tmp;
    private String url;
    private String korisnik;
    private String lozinka;
    private BackupService servis;

    @BeforeEach
    void pripremi() throws Exception {
        url = System.getProperty("esekretar.it.db.url");
        String mysqldump = System.getProperty("esekretar.it.mysqldump");
        assumeTrue(url != null && mysqldump != null, "IT za backup nije konfigurisan");
        korisnik = System.getProperty("esekretar.it.db.user", "root");
        lozinka = System.getProperty("esekretar.it.db.password", "");

        try (Connection c = konekcija(); Statement s = c.createStatement()) {
            List<String> tabele = new ArrayList<>();
            try (ResultSet rs = s.executeQuery("SHOW FULL TABLES")) {
                while (rs.next()) {
                    tabele.add((rs.getString(2).equals("VIEW") ? "VIEW " : "TABLE ") + "`" + rs.getString(1) + "`");
                }
            }
            s.execute("SET FOREIGN_KEY_CHECKS = 0");
            for (String t : tabele) {
                s.execute("DROP " + t.replaceFirst(" ", " IF EXISTS "));
            }
            s.execute("SET FOREIGN_KEY_CHECKS = 1");
            for (String sql : skripta("/db/migration/V1__init.sql")) {
                s.execute(sql);
            }
            s.execute("CREATE TABLE it_student (id BIGINT PRIMARY KEY, ime VARCHAR(100) NOT NULL, foto MEDIUMBLOB)"
                    + " DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_hr_0900_ai_ci");
        }
        upisi(1, "Šemsa Čolaković", FOTO);
        upisi(2, "Đorđe Žižić", null);

        TestPomocnici.Postavke postavke = new TestPomocnici.Postavke(tmp);
        postavke.mysqldump = Path.of(mysqldump);
        servis = new BackupService(postavke, PodaciKonekcije.izJdbcUrl(url, korisnik, lozinka),
                new SistemskiProcessRunner(), new BackupZapisDaoImpl(dataSource()), () -> null,
                Clock.systemDefaultZone());
    }

    @Test
    void restoreVracaPoznatiDataset() throws Exception {
        BackupFajl backup = servis.napraviBackup(VrstaBackupa.RUCNI);

        try (Connection c = konekcija(); Statement s = c.createStatement()) {
            s.executeUpdate("DELETE FROM it_student WHERE id = 1");
            s.executeUpdate("UPDATE it_student SET ime = 'promijenjeno' WHERE id = 2");
        }
        upisi(3, "Novi nakon backupa", null);

        BackupFajl sigurnosni = servis.vratiBackup(backup, "VRATI");

        try (Connection c = konekcija(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT id, ime, foto FROM it_student ORDER BY id")) {
            assertTrue(rs.next());
            assertEquals(1, rs.getLong(1));
            assertEquals("Šemsa Čolaković", rs.getString(2));
            assertArrayEquals(FOTO, rs.getBytes(3), "fotografija mora biti ista bajt po bajt (NFR-08)");
            assertTrue(rs.next());
            assertEquals("Đorđe Žižić", rs.getString(2));
            assertFalse(rs.next(), "red dodan nakon backupa mora nestati");
        }
        assertEquals(VrstaBackupa.PRIJE_VRACANJA, sigurnosni.vrsta());
        assertEquals(2, servis.listaBackupa().size(), "originalni + sigurnosni");

        try (Connection c = konekcija(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT tip, uspjesno FROM backup_zapis ORDER BY id")) {
            // Restore vraća historiju iz trenutka backupa (prazna), pa ostaje samo upis o vraćanju.
            assertTrue(rs.next());
            assertEquals("RESTORE", rs.getString(1));
            assertTrue(rs.getBoolean(2));
            assertFalse(rs.next());
        }
    }

    private static List<String> skripta(String resurs) throws Exception {
        try (InputStream in = BackupRestoreIT.class.getResourceAsStream(resurs)) {
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            List<String> naredbe = new ArrayList<>();
            for (String dio : sql.split(";\\s*\\n")) {
                if (!dio.strip().isEmpty() && !dio.strip().lines().allMatch(l -> l.strip().startsWith("--") || l.isBlank())) {
                    naredbe.add(dio);
                }
            }
            return naredbe;
        }
    }

    private DataSource dataSource() {
        return new DataSource() {
            @Override public Connection getConnection() throws java.sql.SQLException {
                return DriverManager.getConnection(url, korisnik, lozinka);
            }
            @Override public Connection getConnection(String u, String p) throws java.sql.SQLException {
                return DriverManager.getConnection(url, u, p);
            }
            @Override public PrintWriter getLogWriter() { return null; }
            @Override public void setLogWriter(PrintWriter out) { }
            @Override public void setLoginTimeout(int seconds) { }
            @Override public int getLoginTimeout() { return 0; }
            @Override public Logger getParentLogger() { return Logger.getGlobal(); }
            @Override public <T> T unwrap(Class<T> iface) { throw new UnsupportedOperationException(); }
            @Override public boolean isWrapperFor(Class<?> iface) { return false; }
        };
    }

    private void upisi(long id, String ime, byte[] foto) throws Exception {
        try (Connection c = konekcija();
             PreparedStatement ps = c.prepareStatement("INSERT INTO it_student (id, ime, foto) VALUES (?, ?, ?)")) {
            ps.setLong(1, id);
            ps.setString(2, ime);
            ps.setBytes(3, foto);
            ps.executeUpdate();
        }
    }

    private Connection konekcija() throws Exception {
        return DriverManager.getConnection(url, korisnik, lozinka);
    }
}

package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.BackupZapisDao;
import ba.sczenica.esekretar.model.TipBackupZapisa;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Objects;

public class BackupZapisDaoImpl implements BackupZapisDao {

    private static final int MAKS_PUTANJA = 500;
    private static final int MAKS_PORUKA = 1000;
    private static final String INSERT = "INSERT INTO backup_zapis "
            + "(tip, putanja, velicina_bajta, uspjesno, poruka, korisnik_id) VALUES (?, ?, ?, ?, ?, ?)";

    private final DataSource dataSource;

    public BackupZapisDaoImpl(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    @Override
    public void zapisi(TipBackupZapisa tip, String putanja, Long velicinaBajta, boolean uspjesno,
                       String poruka, Long korisnikId) throws SQLException {
        try (Connection c = dataSource.getConnection();
             PreparedStatement ps = c.prepareStatement(INSERT)) {
            ps.setString(1, tip.name());
            ps.setString(2, skrati(putanja, MAKS_PUTANJA));
            if (velicinaBajta == null) {
                ps.setNull(3, Types.BIGINT);
            } else {
                ps.setLong(3, velicinaBajta);
            }
            ps.setBoolean(4, uspjesno);
            ps.setString(5, skrati(poruka, MAKS_PORUKA));
            if (korisnikId == null) {
                ps.setNull(6, Types.BIGINT);
            } else {
                ps.setLong(6, korisnikId);
            }
            ps.executeUpdate();
        }
    }

    private static String skrati(String s, int maks) {
        return s == null || s.length() <= maks ? s : s.substring(0, maks);
    }
}

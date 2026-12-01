package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.TipBackupZapisa;

import java.sql.SQLException;

/** Historija backupa i vraćanja u tabeli {@code backup_zapis} (FR-19). */
public interface BackupZapisDao {

    void zapisi(TipBackupZapisa tip, String putanja, Long velicinaBajta, boolean uspjesno,
                String poruka, Long korisnikId) throws SQLException;
}

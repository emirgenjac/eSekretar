package ba.sczenica.esekretar.model;

/** Vrijednosti kolone {@code backup_zapis.tip} (V1__init.sql). */
public enum TipBackupZapisa {
    RUCNI,
    AUTOMATSKI,
    RESTORE;

    /** Sigurnosni backup prije vraćanja i backup prije uvoza bilježe se kao ručni, s napomenom u poruci. */
    public static TipBackupZapisa za(VrstaBackupa vrsta) {
        return vrsta == VrstaBackupa.AUTOMATSKI ? AUTOMATSKI : RUCNI;
    }
}

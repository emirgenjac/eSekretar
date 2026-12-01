package ba.sczenica.esekretar.service;

import java.nio.file.Path;

/**
 * Postavke koje koristi backup (ekran Postavke, D-04 / FR-20).
 * Implementacija dolazi iz PostavkeService (E-04), iz tabele {@code postavka}
 * (ključevi iz V2__seed.sql navedeni su uz svaku metodu). Vrijednosti se čitaju
 * pri svakom pozivu, da promjena u Postavkama odmah utiče na backup.
 */
public interface BackupPostavke {

    /** Putanja do mysqldump, npr. {@code C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe}, ili samo {@code mysqldump} ako je na PATH-u. Ključ {@code backup.mysqldump_putanja}. */
    Path mysqldumpPutanja();

    /** Folder u koji se spremaju backupi. Ključ {@code backup.folder}. */
    Path backupFolder();

    /** Interval automatskog backupa u danima (npr. 7). Ključ {@code backup.interval_dana}. */
    int intervalDana();

    /** Nakon koliko dana bez backupa se šalje notifikacija (FR-18, npr. 7). Ključ {@code notifikacija.backup_dana}. */
    int upozorenjeNakonDana();
}

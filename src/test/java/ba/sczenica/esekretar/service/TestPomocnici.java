package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.BackupZapisDao;
import ba.sczenica.esekretar.model.TipBackupZapisa;
import ba.sczenica.esekretar.util.ProcessRunner;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lažne implementacije za unit testove backupa. */
final class TestPomocnici {

    private TestPomocnici() {
    }

    static final String ISPRAVAN_DUMP = "-- MySQL dump 10.13  Distrib 8.0.40\n"
            + "CREATE TABLE soba (id BIGINT);\n"
            + "-- Dump completed on 2026-11-29 10:00:00\n";

    /** Sat koji test može pomjerati. */
    static final class PomicniSat extends Clock {
        private Instant sada;

        PomicniSat(LocalDateTime pocetak) {
            this.sada = pocetak.toInstant(ZoneOffset.UTC);
        }

        void pomjeri(Duration d) {
            sada = sada.plus(d);
        }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return sada; }
    }

    static final class Postavke implements BackupPostavke {
        Path folder;
        Path mysqldump = Path.of("C:/MySQL/bin/mysqldump.exe");
        int interval = 7;
        int upozorenje = 7;

        Postavke(Path folder) {
            this.folder = folder;
        }

        @Override public Path mysqldumpPutanja() {
            if (mysqldump == null) {
                throw new IllegalStateException("Putanja do mysqldump nije postavljena u Postavkama.");
            }
            return mysqldump;
        }
        @Override public Path backupFolder() {
            if (folder == null) {
                throw new IllegalStateException("Folder backupa nije postavljen u Postavkama.");
            }
            return folder;
        }
        @Override public int intervalDana() { return interval; }
        @Override public int upozorenjeNakonDana() { return upozorenje; }
    }

    /** Bilježi pozive; mysqldump piše {@link #dump} u izlaz, mysql vraća {@link #kodMysql}. */
    static final class LazniProcesi implements ProcessRunner {
        final List<List<String>> komande = new ArrayList<>();
        final List<Path> ulazi = new ArrayList<>();
        final List<String> sadrzajOpcija = new ArrayList<>();
        String dump = ISPRAVAN_DUMP;
        int kodDump = 0;
        List<Integer> kodoviMysql = new ArrayList<>();
        Runnable tokomPokretanja = () -> { };

        @Override
        public Rezultat pokreni(List<String> komanda, Path ulaz, Path izlaz, Duration timeout) throws java.io.IOException {
            komande.add(komanda);
            ulazi.add(ulaz);
            Path opcije = Path.of(komanda.get(1).substring("--defaults-extra-file=".length()));
            sadrzajOpcija.add(Files.readString(opcije));
            tokomPokretanja.run();
            if (komanda.get(0).contains("mysqldump")) {
                if (kodDump == 0) {
                    Files.writeString(izlaz, dump, StandardCharsets.UTF_8);
                }
                return new Rezultat(kodDump, kodDump == 0 ? "" : "Access denied");
            }
            int kod = kodoviMysql.isEmpty() ? 0 : kodoviMysql.remove(0);
            return new Rezultat(kod, kod == 0 ? "" : "ERROR 1064");
        }
    }

    static final class Notifikacije implements NotifikacijaObjava {
        final Map<String, String> aktivne = new LinkedHashMap<>();

        int brojObjava;

        @Override public void objavi(String kljuc, String naslov, String poruka) {
            aktivne.put(kljuc, poruka);
            brojObjava++;
        }
        @Override public void ukloni(String kljuc) { aktivne.remove(kljuc); }
    }

    record Zapis(TipBackupZapisa tip, String putanja, Long velicina, boolean uspjesno, String poruka, Long korisnik) { }

    static final class Zapisi implements BackupZapisDao {
        final List<Zapis> lista = new ArrayList<>();
        boolean padni;

        @Override
        public void zapisi(TipBackupZapisa tip, String putanja, Long velicina, boolean uspjesno,
                           String poruka, Long korisnikId) throws java.sql.SQLException {
            if (padni) {
                throw new java.sql.SQLException("baza nedostupna");
            }
            lista.add(new Zapis(tip, putanja, velicina, uspjesno, poruka, korisnikId));
        }
    }

    static BackupService servis(BackupPostavke postavke, ProcessRunner procesi, Clock sat) {
        return new BackupService(postavke, konekcija(), procesi, new Zapisi(), () -> 5L, sat);
    }

    static PodaciKonekcije konekcija() {
        return new PodaciKonekcije("localhost", 3306, "esekretar", "esekretar", "tajna\"lozinka");
    }
}

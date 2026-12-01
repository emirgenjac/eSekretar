package ba.sczenica.esekretar.service;

/** Greška pri backupu ili restore-u, s porukom za korisnika. */
public class BackupException extends Exception {

    private static final long serialVersionUID = 1L;

    public BackupException(String poruka) {
        super(poruka);
    }

    public BackupException(String poruka, Throwable uzrok) {
        super(poruka, uzrok);
    }
}

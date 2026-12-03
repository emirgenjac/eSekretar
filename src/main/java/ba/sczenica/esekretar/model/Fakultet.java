package ba.sczenica.esekretar.model;

/** Prijedlog naziva fakulteta za ComboBox (tabela fakultet). Prijava čuva naziv kao tekst. */
public class Fakultet {
    private Long id;
    private String naziv;
    private boolean aktivan;
    private int redoslijed;

    @Override
    public String toString() {
        return naziv;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNaziv() {
        return naziv;
    }

    public void setNaziv(String naziv) {
        this.naziv = naziv;
    }

    public boolean isAktivan() {
        return aktivan;
    }

    public void setAktivan(boolean aktivan) {
        this.aktivan = aktivan;
    }

    public int getRedoslijed() {
        return redoslijed;
    }

    public void setRedoslijed(int redoslijed) {
        this.redoslijed = redoslijed;
    }
}

package ba.sczenica.esekretar.model;

/** Kanton iz šifarnika (tabela kanton). */
public class Kanton {
    private Long id;
    private String sifra;
    private String naziv;
    private int redoslijed;

    @Override
    public String toString() {
        return sifra + " · " + naziv;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSifra() {
        return sifra;
    }

    public void setSifra(String sifra) {
        this.sifra = sifra;
    }

    public String getNaziv() {
        return naziv;
    }

    public void setNaziv(String naziv) {
        this.naziv = naziv;
    }

    public int getRedoslijed() {
        return redoslijed;
    }

    public void setRedoslijed(int redoslijed) {
        this.redoslijed = redoslijed;
    }
}

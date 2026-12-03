package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Uplata za jedan mjesec jedne prijave (tabela uplata, FR-12). Nema rata: jedan mjesec = jedna uplata. */
public class Uplata {

    private Long id;
    private Long prijavaId;
    private int mjesec;
    private BigDecimal iznos;
    private LocalDate datumUplate;
    private String brojPriznanice;
    private String napomena;
    private Long korisnikId;
    private LocalDateTime kreirano;
    private LocalDateTime izmijenjeno;

    public Uplata() {
    }

    public Uplata(Long prijavaId, int mjesec, BigDecimal iznos, LocalDate datumUplate) {
        this.prijavaId = prijavaId;
        this.mjesec = mjesec;
        this.iznos = iznos;
        this.datumUplate = datumUplate;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getPrijavaId() {
        return prijavaId;
    }

    public void setPrijavaId(Long prijavaId) {
        this.prijavaId = prijavaId;
    }

    public int getMjesec() {
        return mjesec;
    }

    public void setMjesec(int mjesec) {
        this.mjesec = mjesec;
    }

    public BigDecimal getIznos() {
        return iznos;
    }

    public void setIznos(BigDecimal iznos) {
        this.iznos = iznos;
    }

    public LocalDate getDatumUplate() {
        return datumUplate;
    }

    public void setDatumUplate(LocalDate datumUplate) {
        this.datumUplate = datumUplate;
    }

    public String getBrojPriznanice() {
        return brojPriznanice;
    }

    public void setBrojPriznanice(String brojPriznanice) {
        this.brojPriznanice = brojPriznanice;
    }

    public String getNapomena() {
        return napomena;
    }

    public void setNapomena(String napomena) {
        this.napomena = napomena;
    }

    public Long getKorisnikId() {
        return korisnikId;
    }

    public void setKorisnikId(Long korisnikId) {
        this.korisnikId = korisnikId;
    }

    public LocalDateTime getKreirano() {
        return kreirano;
    }

    public void setKreirano(LocalDateTime kreirano) {
        this.kreirano = kreirano;
    }

    public LocalDateTime getIzmijenjeno() {
        return izmijenjeno;
    }

    public void setIzmijenjeno(LocalDateTime izmijenjeno) {
        this.izmijenjeno = izmijenjeno;
    }
}

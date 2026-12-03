package ba.sczenica.esekretar.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Jedno zaduženje sobe (tabela smjestaj, FR-09). Aktivno dok je datumRazduzenja null.
 * Premještaj zatvori stari red (razlog PREMJESTAJ) i otvori novi, pa historija ostaje.
 */
public class Smjestaj {
    private Long id;
    private Long prijavaId;
    private Long sobaId;
    private LocalDate datumZaduzenja;
    private LocalDate datumRazduzenja;
    private RazlogRazduzenja razlogRazduzenja;
    private String napomena;
    private Long korisnikId;
    private LocalDateTime kreirano;
    private LocalDateTime izmijenjeno;

    public Smjestaj() {
    }

    public Smjestaj(Long prijavaId, Long sobaId, LocalDate datumZaduzenja, String napomena, Long korisnikId) {
        this.prijavaId = prijavaId;
        this.sobaId = sobaId;
        this.datumZaduzenja = datumZaduzenja;
        this.napomena = napomena;
        this.korisnikId = korisnikId;
    }

    public boolean isAktivan() {
        return datumRazduzenja == null;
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

    public Long getSobaId() {
        return sobaId;
    }

    public void setSobaId(Long sobaId) {
        this.sobaId = sobaId;
    }

    public LocalDate getDatumZaduzenja() {
        return datumZaduzenja;
    }

    public void setDatumZaduzenja(LocalDate datumZaduzenja) {
        this.datumZaduzenja = datumZaduzenja;
    }

    public LocalDate getDatumRazduzenja() {
        return datumRazduzenja;
    }

    public void setDatumRazduzenja(LocalDate datumRazduzenja) {
        this.datumRazduzenja = datumRazduzenja;
    }

    public RazlogRazduzenja getRazlogRazduzenja() {
        return razlogRazduzenja;
    }

    public void setRazlogRazduzenja(RazlogRazduzenja razlogRazduzenja) {
        this.razlogRazduzenja = razlogRazduzenja;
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

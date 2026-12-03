package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Mjesečna cijena smještaja za jednu akademsku godinu (tabela cijena_smjestaja, FR-04). */
public class CijenaSmjestaja {
    private Long id;
    private Long akademskaGodinaId;
    private BigDecimal iznos;
    private String brojOdluke;
    private LocalDate datumOdluke;
    private String napomena;
    private Long korisnikId;
    private LocalDateTime kreirano;
    private LocalDateTime izmijenjeno;
    /** Samo za prikaz historije (JOIN na akademska_godina), ne čuva se. */
    private String nazivGodine;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getAkademskaGodinaId() {
        return akademskaGodinaId;
    }

    public void setAkademskaGodinaId(Long akademskaGodinaId) {
        this.akademskaGodinaId = akademskaGodinaId;
    }

    public BigDecimal getIznos() {
        return iznos;
    }

    public void setIznos(BigDecimal iznos) {
        this.iznos = iznos;
    }

    public String getBrojOdluke() {
        return brojOdluke;
    }

    public void setBrojOdluke(String brojOdluke) {
        this.brojOdluke = brojOdluke;
    }

    public LocalDate getDatumOdluke() {
        return datumOdluke;
    }

    public void setDatumOdluke(LocalDate datumOdluke) {
        this.datumOdluke = datumOdluke;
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

    public String getNazivGodine() {
        return nazivGodine;
    }

    public void setNazivGodine(String nazivGodine) {
        this.nazivGodine = nazivGodine;
    }
}

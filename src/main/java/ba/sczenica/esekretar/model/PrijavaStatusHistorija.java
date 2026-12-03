package ba.sczenica.esekretar.model;

import java.time.LocalDateTime;

/** Jedna promjena statusa prijave (tabela prijava_status_historija). */
public class PrijavaStatusHistorija {
    private Long id;
    private Long prijavaId;
    private StatusPrijave stariStatus;
    private StatusPrijave noviStatus;
    private String napomena;
    private Long korisnikId;
    private LocalDateTime kreirano;

    public PrijavaStatusHistorija() {
    }

    public PrijavaStatusHistorija(Long prijavaId, StatusPrijave stariStatus, StatusPrijave noviStatus,
                                  String napomena, Long korisnikId) {
        this.prijavaId = prijavaId;
        this.stariStatus = stariStatus;
        this.noviStatus = noviStatus;
        this.napomena = napomena;
        this.korisnikId = korisnikId;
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

    public StatusPrijave getStariStatus() {
        return stariStatus;
    }

    public void setStariStatus(StatusPrijave stariStatus) {
        this.stariStatus = stariStatus;
    }

    public StatusPrijave getNoviStatus() {
        return noviStatus;
    }

    public void setNoviStatus(StatusPrijave noviStatus) {
        this.noviStatus = noviStatus;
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
}

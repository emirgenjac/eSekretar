package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Prijava studenta za jednu akademsku godinu (tabela prijava, FR-06). */
public class Prijava {
    private Long id;
    private Long studentId;
    private Long akademskaGodinaId;
    private StatusPrijave status = StatusPrijave.PRIJAVLJEN;
    private String fakultet;
    private String godinaStudijaCiklus;
    private Integer trajanjeStudija;
    private Integer godinaUpisa;
    private LocalDate datumPrijave;
    private String brojUgovora;
    private String brojKartice;
    private boolean ljekarskoUvjerenje;
    private boolean fakultetskoUvjerenje;
    private BigDecimal bodovi;
    private boolean primljenNaknadno;
    private String razlogOdbijanja;
    private Long prethodnaPrijavaId;
    private String napomena;
    private LocalDateTime kreirano;
    private LocalDateTime izmijenjeno;
    /** Samo za prikaz (JOIN na akademska_godina), ne čuva se. */
    private String nazivGodine;

    /** Oba uvjerenja su dostavljena (u Excelu "DA" / "DA"). */
    public boolean imaSvaUvjerenja() {
        return ljekarskoUvjerenje && fakultetskoUvjerenje;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public Long getAkademskaGodinaId() {
        return akademskaGodinaId;
    }

    public void setAkademskaGodinaId(Long akademskaGodinaId) {
        this.akademskaGodinaId = akademskaGodinaId;
    }

    public StatusPrijave getStatus() {
        return status;
    }

    public void setStatus(StatusPrijave status) {
        this.status = status;
    }

    public String getFakultet() {
        return fakultet;
    }

    public void setFakultet(String fakultet) {
        this.fakultet = fakultet;
    }

    public String getGodinaStudijaCiklus() {
        return godinaStudijaCiklus;
    }

    public void setGodinaStudijaCiklus(String godinaStudijaCiklus) {
        this.godinaStudijaCiklus = godinaStudijaCiklus;
    }

    public Integer getTrajanjeStudija() {
        return trajanjeStudija;
    }

    public void setTrajanjeStudija(Integer trajanjeStudija) {
        this.trajanjeStudija = trajanjeStudija;
    }

    public Integer getGodinaUpisa() {
        return godinaUpisa;
    }

    public void setGodinaUpisa(Integer godinaUpisa) {
        this.godinaUpisa = godinaUpisa;
    }

    public LocalDate getDatumPrijave() {
        return datumPrijave;
    }

    public void setDatumPrijave(LocalDate datumPrijave) {
        this.datumPrijave = datumPrijave;
    }

    public String getBrojUgovora() {
        return brojUgovora;
    }

    public void setBrojUgovora(String brojUgovora) {
        this.brojUgovora = brojUgovora;
    }

    public String getBrojKartice() {
        return brojKartice;
    }

    public void setBrojKartice(String brojKartice) {
        this.brojKartice = brojKartice;
    }

    public boolean isLjekarskoUvjerenje() {
        return ljekarskoUvjerenje;
    }

    public void setLjekarskoUvjerenje(boolean ljekarskoUvjerenje) {
        this.ljekarskoUvjerenje = ljekarskoUvjerenje;
    }

    public boolean isFakultetskoUvjerenje() {
        return fakultetskoUvjerenje;
    }

    public void setFakultetskoUvjerenje(boolean fakultetskoUvjerenje) {
        this.fakultetskoUvjerenje = fakultetskoUvjerenje;
    }

    public BigDecimal getBodovi() {
        return bodovi;
    }

    public void setBodovi(BigDecimal bodovi) {
        this.bodovi = bodovi;
    }

    public boolean isPrimljenNaknadno() {
        return primljenNaknadno;
    }

    public void setPrimljenNaknadno(boolean primljenNaknadno) {
        this.primljenNaknadno = primljenNaknadno;
    }

    public String getRazlogOdbijanja() {
        return razlogOdbijanja;
    }

    public void setRazlogOdbijanja(String razlogOdbijanja) {
        this.razlogOdbijanja = razlogOdbijanja;
    }

    public Long getPrethodnaPrijavaId() {
        return prethodnaPrijavaId;
    }

    public void setPrethodnaPrijavaId(Long prethodnaPrijavaId) {
        this.prethodnaPrijavaId = prethodnaPrijavaId;
    }

    public String getNapomena() {
        return napomena;
    }

    public void setNapomena(String napomena) {
        this.napomena = napomena;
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

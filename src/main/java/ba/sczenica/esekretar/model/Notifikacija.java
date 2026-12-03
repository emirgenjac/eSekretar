package ba.sczenica.esekretar.model;

import java.time.LocalDateTime;

/** Red zvonceta (tabela notifikacija, FR-18). */
public class Notifikacija {

    private Long id;
    private String tip;
    private String naslov;
    private String poruka;
    private String referencaTip;
    private Long referencaId;
    private boolean procitana;
    private LocalDateTime kreirano;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTip() {
        return tip;
    }

    public void setTip(String tip) {
        this.tip = tip;
    }

    public String getNaslov() {
        return naslov;
    }

    public void setNaslov(String naslov) {
        this.naslov = naslov;
    }

    public String getPoruka() {
        return poruka;
    }

    public void setPoruka(String poruka) {
        this.poruka = poruka;
    }

    public String getReferencaTip() {
        return referencaTip;
    }

    public void setReferencaTip(String referencaTip) {
        this.referencaTip = referencaTip;
    }

    public Long getReferencaId() {
        return referencaId;
    }

    public void setReferencaId(Long referencaId) {
        this.referencaId = referencaId;
    }

    public boolean isProcita() {
        return procitana;
    }

    public void setProcita(boolean procitana) {
        this.procitana = procitana;
    }

    public LocalDateTime getKreirano() {
        return kreirano;
    }

    public void setKreirano(LocalDateTime kreirano) {
        this.kreirano = kreirano;
    }
}

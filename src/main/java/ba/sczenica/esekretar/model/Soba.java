package ba.sczenica.esekretar.model;

import java.time.LocalDateTime;
import java.util.Objects;

/** Soba u domu (tabela soba, FR-07). */
public class Soba {
    private Long id;
    private String broj;
    private int sprat;
    private int kapacitet;
    private TipSobe tip;
    private StatusSobe status = StatusSobe.AKTIVNA;
    private String napomena;
    private LocalDateTime kreirano;
    private LocalDateTime izmijenjeno;

    public Soba() {
    }

    public Soba(Long id, String broj, int sprat, int kapacitet, TipSobe tip, StatusSobe status, String napomena) {
        this.id = id;
        this.broj = broj;
        this.sprat = sprat;
        this.kapacitet = kapacitet;
        this.tip = tip;
        this.status = status;
        this.napomena = napomena;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getBroj() { return broj; }
    public void setBroj(String broj) { this.broj = broj; }
    public int getSprat() { return sprat; }
    public void setSprat(int sprat) { this.sprat = sprat; }
    public int getKapacitet() { return kapacitet; }
    public void setKapacitet(int kapacitet) { this.kapacitet = kapacitet; }
    public TipSobe getTip() { return tip; }
    public void setTip(TipSobe tip) { this.tip = tip; }
    public StatusSobe getStatus() { return status; }
    public void setStatus(StatusSobe status) { this.status = status; }
    public String getNapomena() { return napomena; }
    public void setNapomena(String napomena) { this.napomena = napomena; }
    public LocalDateTime getKreirano() { return kreirano; }
    public void setKreirano(LocalDateTime kreirano) { this.kreirano = kreirano; }
    public LocalDateTime getIzmijenjeno() { return izmijenjeno; }
    public void setIzmijenjeno(LocalDateTime izmijenjeno) { this.izmijenjeno = izmijenjeno; }

    /** Naziv sprata za prikaz: 0 = prizemlje, -1 = suteren, inače "N. sprat". */
    public static String nazivSprata(int sprat) {
        return switch (sprat) {
            case 0 -> "prizemlje";
            case -1 -> "suteren";
            default -> sprat + ". sprat";
        };
    }

    public Soba kopija() {
        Soba s = new Soba(id, broj, sprat, kapacitet, tip, status, napomena);
        s.kreirano = kreirano;
        s.izmijenjeno = izmijenjeno;
        return s;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Soba s && id != null && id.equals(s.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Soba " + broj;
    }
}

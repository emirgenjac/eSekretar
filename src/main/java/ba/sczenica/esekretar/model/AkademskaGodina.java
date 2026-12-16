package ba.sczenica.esekretar.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Akademska godina (tabela akademska_godina, FR-04). */
public class AkademskaGodina {
    private Long id;
    private String naziv;
    private LocalDate datumOd;
    private LocalDate datumDo;
    private boolean aktivna;
    private LocalDateTime kreirano;

    public AkademskaGodina() {
    }

    public AkademskaGodina(String naziv, LocalDate datumOd, LocalDate datumDo) {
        this.naziv = naziv;
        this.datumOd = datumOd;
        this.datumDo = datumDo;
    }

    /**
     * Naziv po pravilu "2026/2027". AG počinje od avgusta, pa datum od januara do jula
     * pripada AG koja je počela prethodne godine (10.01.2031. je u AG 2030/2031).
     */
    public static String nazivZa(LocalDate datumOd) {
        int godina = datumOd.getMonthValue() >= 8 ? datumOd.getYear() : datumOd.getYear() - 1;
        return godina + "/" + (godina + 1);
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

    public LocalDate getDatumOd() {
        return datumOd;
    }

    public void setDatumOd(LocalDate datumOd) {
        this.datumOd = datumOd;
    }

    public LocalDate getDatumDo() {
        return datumDo;
    }

    public void setDatumDo(LocalDate datumDo) {
        this.datumDo = datumDo;
    }

    public boolean isAktivna() {
        return aktivna;
    }

    public void setAktivna(boolean aktivna) {
        this.aktivna = aktivna;
    }

    public LocalDateTime getKreirano() {
        return kreirano;
    }

    public void setKreirano(LocalDateTime kreirano) {
        this.kreirano = kreirano;
    }

    @Override
    public String toString() {
        return naziv;
    }
}

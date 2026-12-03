package ba.sczenica.esekretar.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Student (tabela student, FR-05). Strani polja koristi M-02 (FR-11). */
public class Student {
    private Long id;
    private String ime;
    private String prezime;
    private String imeRoditelja;
    private String jmbg;
    private String brojLicne;
    private Spol spol;
    private String adresa;
    private String opcina;
    private Long kantonId;
    private String telefon;
    private String email;
    private boolean strani;
    private String drzava;
    private String brojPasosa;
    private String programRazmjene;
    private LocalDate boravakOd;
    private LocalDate boravakDo;
    private String napomena;
    private LocalDateTime kreirano;
    private LocalDateTime izmijenjeno;
    private List<TelefonRoditelja> telefoniRoditelja = new ArrayList<>();

    /** Excel prikaz: "Prezime (Ime roditelja) Ime". */
    public String getPunoIme() {
        return punoIme(prezime, imeRoditelja, ime);
    }

    public static String punoIme(String prezime, String imeRoditelja, String ime) {
        StringBuilder sb = new StringBuilder(prezime == null ? "" : prezime);
        if (imeRoditelja != null && !imeRoditelja.isBlank()) {
            sb.append(" (").append(imeRoditelja).append(')');
        }
        if (ime != null) {
            sb.append(' ').append(ime);
        }
        return sb.toString().strip();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getIme() {
        return ime;
    }

    public void setIme(String ime) {
        this.ime = ime;
    }

    public String getPrezime() {
        return prezime;
    }

    public void setPrezime(String prezime) {
        this.prezime = prezime;
    }

    public String getImeRoditelja() {
        return imeRoditelja;
    }

    public void setImeRoditelja(String imeRoditelja) {
        this.imeRoditelja = imeRoditelja;
    }

    public String getJmbg() {
        return jmbg;
    }

    public void setJmbg(String jmbg) {
        this.jmbg = jmbg;
    }

    public String getBrojLicne() {
        return brojLicne;
    }

    public void setBrojLicne(String brojLicne) {
        this.brojLicne = brojLicne;
    }

    public Spol getSpol() {
        return spol;
    }

    public void setSpol(Spol spol) {
        this.spol = spol;
    }

    public String getAdresa() {
        return adresa;
    }

    public void setAdresa(String adresa) {
        this.adresa = adresa;
    }

    public String getOpcina() {
        return opcina;
    }

    public void setOpcina(String opcina) {
        this.opcina = opcina;
    }

    public Long getKantonId() {
        return kantonId;
    }

    public void setKantonId(Long kantonId) {
        this.kantonId = kantonId;
    }

    public String getTelefon() {
        return telefon;
    }

    public void setTelefon(String telefon) {
        this.telefon = telefon;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isStrani() {
        return strani;
    }

    public void setStrani(boolean strani) {
        this.strani = strani;
    }

    public String getDrzava() {
        return drzava;
    }

    public void setDrzava(String drzava) {
        this.drzava = drzava;
    }

    public String getBrojPasosa() {
        return brojPasosa;
    }

    public void setBrojPasosa(String brojPasosa) {
        this.brojPasosa = brojPasosa;
    }

    public String getProgramRazmjene() {
        return programRazmjene;
    }

    public void setProgramRazmjene(String programRazmjene) {
        this.programRazmjene = programRazmjene;
    }

    public LocalDate getBoravakOd() {
        return boravakOd;
    }

    public void setBoravakOd(LocalDate boravakOd) {
        this.boravakOd = boravakOd;
    }

    public LocalDate getBoravakDo() {
        return boravakDo;
    }

    public void setBoravakDo(LocalDate boravakDo) {
        this.boravakDo = boravakDo;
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

    public List<TelefonRoditelja> getTelefoniRoditelja() {
        return telefoniRoditelja;
    }

    public void setTelefoniRoditelja(List<TelefonRoditelja> telefoniRoditelja) {
        this.telefoniRoditelja = telefoniRoditelja;
    }
}

package ba.sczenica.esekretar.model;

import java.time.LocalDateTime;

/** Nalog za prijavu (tabela korisnik, FR-01). Lozinka je samo BCrypt hash. */
public class Korisnik {

    private Long id;
    private String email;
    private String prikaznoIme;
    private String lozinkaHash;
    private boolean aktivan = true;
    private boolean moraPromijenitiLozinku;
    private LocalDateTime privremenaLozinkaDo;
    private int neuspjesnePrijave;
    private LocalDateTime zakljucanDo;
    private Tema tema = Tema.SVIJETLA;
    private LocalDateTime posljednjaPrijava;
    private LocalDateTime kreirano;
    private LocalDateTime izmijenjeno;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPrikaznoIme() {
        return prikaznoIme;
    }

    public void setPrikaznoIme(String prikaznoIme) {
        this.prikaznoIme = prikaznoIme;
    }

    public String getLozinkaHash() {
        return lozinkaHash;
    }

    public void setLozinkaHash(String lozinkaHash) {
        this.lozinkaHash = lozinkaHash;
    }

    public boolean isAktivan() {
        return aktivan;
    }

    public void setAktivan(boolean aktivan) {
        this.aktivan = aktivan;
    }

    public boolean isMoraPromijenitiLozinku() {
        return moraPromijenitiLozinku;
    }

    public void setMoraPromijenitiLozinku(boolean moraPromijenitiLozinku) {
        this.moraPromijenitiLozinku = moraPromijenitiLozinku;
    }

    public LocalDateTime getPrivremenaLozinkaDo() {
        return privremenaLozinkaDo;
    }

    public void setPrivremenaLozinkaDo(LocalDateTime privremenaLozinkaDo) {
        this.privremenaLozinkaDo = privremenaLozinkaDo;
    }

    public int getNeuspjesnePrijave() {
        return neuspjesnePrijave;
    }

    public void setNeuspjesnePrijave(int neuspjesnePrijave) {
        this.neuspjesnePrijave = neuspjesnePrijave;
    }

    public LocalDateTime getZakljucanDo() {
        return zakljucanDo;
    }

    public void setZakljucanDo(LocalDateTime zakljucanDo) {
        this.zakljucanDo = zakljucanDo;
    }

    public Tema getTema() {
        return tema;
    }

    public void setTema(Tema tema) {
        this.tema = tema;
    }

    public LocalDateTime getPosljednjaPrijava() {
        return posljednjaPrijava;
    }

    public void setPosljednjaPrijava(LocalDateTime posljednjaPrijava) {
        this.posljednjaPrijava = posljednjaPrijava;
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

    @Override
    public String toString() {
        return prikaznoIme == null ? email : prikaznoIme;
    }
}

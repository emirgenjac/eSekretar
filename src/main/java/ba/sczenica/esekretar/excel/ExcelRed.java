package ba.sczenica.esekretar.excel;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Jedan red iz Excela sekretarice, sa sheetom i greškama validacije. */
public final class ExcelRed {

    private final int brojReda;
    private final boolean razduzeniSheet;
    private final List<String> greske = new ArrayList<>();

    private String prezime;
    private String imeRoditelja;
    private String ime;
    private List<String> telefoniRoditelja = List.of();
    private String kanton;
    private String opcina;
    private String adresa;
    private String spol;
    private String email;
    private String telefon;
    private String brojUgovora;
    private String fakultet;
    private String godinaStudija;
    private Integer trajanjeStudija;
    private Integer godinaUpisa;
    private String jmbg;
    private String brojLicne;
    private LocalDate datumPrijave;
    private String soba;
    private LocalDate datumZaduzenja;
    private LocalDate datumRazduzenja;
    private String brojKartice;
    private boolean ljekarsko;
    private boolean fakultetsko;
    private boolean strani;
    private String drzava;
    private String brojPasosa;
    private final Map<Integer, BigDecimal> uplate = new LinkedHashMap<>();
    private final Set<Integer> pogresneUplate = new HashSet<>();

    public ExcelRed(int brojReda, boolean razduzeniSheet) {
        this.brojReda = brojReda;
        this.razduzeniSheet = razduzeniSheet;
    }

    public void greska(String poruka) {
        greske.add(poruka);
    }

    public boolean ispravan() {
        return greske.isEmpty();
    }

    public String status() {
        return ispravan() ? "OK" : "Greška: " + String.join("; ", greske);
    }

    public int brojReda() {
        return brojReda;
    }

    public boolean razduzeniSheet() {
        return razduzeniSheet;
    }

    public List<String> greske() {
        return List.copyOf(greske);
    }

    public String prezime() {
        return prezime;
    }

    public void prezime(String v) {
        this.prezime = v;
    }

    public String imeRoditelja() {
        return imeRoditelja;
    }

    public void imeRoditelja(String v) {
        this.imeRoditelja = v;
    }

    public String ime() {
        return ime;
    }

    public void ime(String v) {
        this.ime = v;
    }

    public List<String> telefoniRoditelja() {
        return telefoniRoditelja;
    }

    public void telefoniRoditelja(List<String> v) {
        this.telefoniRoditelja = List.copyOf(v);
    }

    public String kanton() {
        return kanton;
    }

    public void kanton(String v) {
        this.kanton = v;
    }

    public String opcina() {
        return opcina;
    }

    public void opcina(String v) {
        this.opcina = v;
    }

    public String adresa() {
        return adresa;
    }

    public void adresa(String v) {
        this.adresa = v;
    }

    public String spol() {
        return spol;
    }

    public void spol(String v) {
        this.spol = v;
    }

    public String email() {
        return email;
    }

    public void email(String v) {
        this.email = v;
    }

    public String telefon() {
        return telefon;
    }

    public void telefon(String v) {
        this.telefon = v;
    }

    public String brojUgovora() {
        return brojUgovora;
    }

    public void brojUgovora(String v) {
        this.brojUgovora = v;
    }

    public String fakultet() {
        return fakultet;
    }

    public void fakultet(String v) {
        this.fakultet = v;
    }

    public String godinaStudija() {
        return godinaStudija;
    }

    public void godinaStudija(String v) {
        this.godinaStudija = v;
    }

    public Integer trajanjeStudija() {
        return trajanjeStudija;
    }

    public void trajanjeStudija(Integer v) {
        this.trajanjeStudija = v;
    }

    public Integer godinaUpisa() {
        return godinaUpisa;
    }

    public void godinaUpisa(Integer v) {
        this.godinaUpisa = v;
    }

    public String jmbg() {
        return jmbg;
    }

    public void jmbg(String v) {
        this.jmbg = v;
    }

    public String brojLicne() {
        return brojLicne;
    }

    public void brojLicne(String v) {
        this.brojLicne = v;
    }

    public LocalDate datumPrijave() {
        return datumPrijave;
    }

    public void datumPrijave(LocalDate v) {
        this.datumPrijave = v;
    }

    public String soba() {
        return soba;
    }

    public void soba(String v) {
        this.soba = v;
    }

    public LocalDate datumZaduzenja() {
        return datumZaduzenja;
    }

    public void datumZaduzenja(LocalDate v) {
        this.datumZaduzenja = v;
    }

    public LocalDate datumRazduzenja() {
        return datumRazduzenja;
    }

    public void datumRazduzenja(LocalDate v) {
        this.datumRazduzenja = v;
    }

    public String brojKartice() {
        return brojKartice;
    }

    public void brojKartice(String v) {
        this.brojKartice = v;
    }

    public boolean ljekarsko() {
        return ljekarsko;
    }

    public void ljekarsko(boolean v) {
        this.ljekarsko = v;
    }

    public boolean fakultetsko() {
        return fakultetsko;
    }

    public void fakultetsko(boolean v) {
        this.fakultetsko = v;
    }

    public boolean strani() {
        return strani;
    }

    public void strani(boolean v) {
        this.strani = v;
    }

    public String drzava() {
        return drzava;
    }

    public void drzava(String v) {
        this.drzava = v;
    }

    public String brojPasosa() {
        return brojPasosa;
    }

    public void brojPasosa(String v) {
        this.brojPasosa = v;
    }

    public Map<Integer, BigDecimal> uplate() {
        return uplate;
    }

    /** Uplata se vidi u pregledu, ali se pri uvozu preskače. */
    public void pogresnaUplata(int mjesec, String poruka) {
        pogresneUplate.add(mjesec);
        greska(poruka);
    }

    public boolean jePogresnaUplata(int mjesec) {
        return pogresneUplate.contains(mjesec);
    }
}

package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Jedan red liste studenata (D05-01): student i, ako postoji, njegova prijava u izabranoj AG.
 * Kolone i redoslijed prate Excel sekretarice (SRS §8.2). Fotografija se ne učitava, samo da li postoji.
 * Prijava polja su null kad student nema prijavu u toj AG. {@code boravakDo} ima samo strani student.
 */
public record StudentPregledRed(
        Long studentId,
        Long prijavaId,
        String ime,
        String prezime,
        String imeRoditelja,
        String telefoniRoditelja,
        Long kantonId,
        String kantonSifra,
        String opcina,
        String adresa,
        Spol spol,
        String email,
        String telefon,
        String jmbg,
        String brojLicne,
        boolean strani,
        String brojPasosa,
        String drzava,
        LocalDate boravakDo,
        boolean imaFotografiju,
        StatusPrijave status,
        StanjeSmjestaja stanjeSmjestaja,
        String brojUgovora,
        String fakultet,
        String godinaStudijaCiklus,
        Integer trajanjeStudija,
        Integer godinaUpisa,
        LocalDate datumPrijave,
        String brojKartice,
        boolean ljekarskoUvjerenje,
        boolean fakultetskoUvjerenje,
        String soba,
        LocalDate datumZaduzenja,
        BigDecimal dug) {

    public String punoIme() {
        return Student.punoIme(prezime, imeRoditelja, ime);
    }

    public boolean imaPrijavu() {
        return prijavaId != null;
    }

    /** Prijava postoji, a bar jedno uvjerenje nije dostavljeno. */
    public boolean nedostajuUvjerenja() {
        return imaPrijavu() && !(ljekarskoUvjerenje && fakultetskoUvjerenje);
    }
}

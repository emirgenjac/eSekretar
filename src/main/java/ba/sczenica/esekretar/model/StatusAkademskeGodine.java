package ba.sczenica.esekretar.model;

import java.time.LocalDate;

/**
 * Status AG za prikaz i pravila izmjene cijene. Ne čuva se u bazi, nego se računa
 * u odnosu na aktivnu AG: ranije su zatvorene, kasnije su u pripremi.
 */
public enum StatusAkademskeGodine {
    ZATVORENA("zatvorena"),
    AKTIVNA("aktivna"),
    U_PRIPREMI("u pripremi");

    private final String opis;

    StatusAkademskeGodine(String opis) {
        this.opis = opis;
    }

    public String getOpis() {
        return opis;
    }

    /**
     * @param godina  AG čiji se status traži
     * @param aktivna trenutno aktivna AG ili null ako je nema
     * @param danas   današnji datum (koristi se samo kad nema aktivne AG)
     */
    public static StatusAkademskeGodine odredi(AkademskaGodina godina, AkademskaGodina aktivna, LocalDate danas) {
        if (godina.isAktivna()) {
            return AKTIVNA;
        }
        if (aktivna != null) {
            return godina.getDatumOd().isAfter(aktivna.getDatumOd()) ? U_PRIPREMI : ZATVORENA;
        }
        return godina.getDatumDo().isBefore(danas) ? ZATVORENA : U_PRIPREMI;
    }

    @Override
    public String toString() {
        return opis;
    }
}

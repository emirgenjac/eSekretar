package ba.sczenica.esekretar.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Sve što ide na PDF karticu studenta (Z-04, FR-23). Pravi je KarticaStudentaService, a crta
 * KarticaStudentaPdf.
 *
 * @param kanton        naziv kantona, ili null
 * @param fotografija   JPEG iz baze, ili null ako je nema
 * @param nazivGodine   aktivna AG, ili null ako je nema
 * @param prijava       prijava u toj AG, ili null; tada su i smještaj, uplate i historija prazni
 * @param uplate        kartica uplata, ili null ako student nije bio u domu (ili AG nema cijenu)
 */
public record KarticaStudenta(
        String ustanova,
        String adresaUstanove,
        LocalDate datum,
        Student student,
        String kanton,
        byte[] fotografija,
        String nazivGodine,
        Prijava prijava,
        List<RedSmjestaja> smjestaj,
        KarticaUplata uplate,
        List<PrijavaStatusHistorija> historija) {

    public KarticaStudenta {
        smjestaj = List.copyOf(smjestaj);
        historija = List.copyOf(historija);
    }

    /**
     * Jedan red tabele smještaja na kartici.
     *
     * @param razlog razlog razduženja (npr. "premještaj"), ili null dok je u sobi
     */
    public record RedSmjestaja(String soba, LocalDate od, LocalDate doDana, String razlog) {
    }
}

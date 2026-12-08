package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javafx.application.Platform;
import javafx.scene.control.ComboBox;

/**
 * Izbor aktivne akademske godine u headeru (N-01, FR-04, mockup 02-glavni-prozor). Promjena ide kroz
 * {@link AkademskaGodinaService#postaviAktivnu(Long)} uz istu potvrdu kao na ekranu "Akad. godine";
 * ako korisnik odustane ili AG nema cijenu, izbor se vraća na dotadašnju aktivnu AG.
 */
public class IzborAktivneGodine {

    private final AkademskaGodinaService godinaService;
    private final Predicate<String> potvrda;
    private final Consumer<String> greska;
    private final Runnable onPromijenjena;

    private ComboBox<AkademskaGodina> izbor;
    /** Dok se lista puni iz koda, promjena vrijednosti nije izbor korisnika. */
    private boolean punim;

    /**
     * @param potvrda        pita korisnika (tekst pitanja), true = potvrđeno
     * @param greska         prikazuje poruku poslovnog pravila
     * @param onPromijenjena poziva se poslije uspješne promjene (header, ponovno učitavanje ekrana)
     */
    public IzborAktivneGodine(AkademskaGodinaService godinaService, Predicate<String> potvrda,
                              Consumer<String> greska, Runnable onPromijenjena) {
        this.godinaService = Objects.requireNonNull(godinaService);
        this.potvrda = Objects.requireNonNull(potvrda);
        this.greska = Objects.requireNonNull(greska);
        this.onPromijenjena = Objects.requireNonNull(onPromijenjena);
    }

    /** Veže ComboBox iz headera; lista se osvježi i pri svakom otvaranju (nova AG s ekrana godina). */
    public void povezi(ComboBox<AkademskaGodina> comboBox) {
        this.izbor = Objects.requireNonNull(comboBox);
        izbor.setPromptText("Nema aktivne AG");
        izbor.setOnShowing(e -> osvjezi());
        izbor.valueProperty().addListener((obs, stara, nova) -> {
            if (punim || nova == null || nova.isAktivna()) {
                return;
            }
            // Dijalog tek kad ComboBox zatvori listu; inače se lista poslije dijaloga ponovo otvori.
            Platform.runLater(() -> {
                if (!postavi(nova)) {
                    izaberi(stara);
                }
            });
        });
        osvjezi();
    }

    /** Ponovo učita AG iz baze (najnovija prva) i izabere aktivnu. */
    public void osvjezi() {
        if (izbor == null) {
            return;
        }
        List<AkademskaGodina> godine = poredak(godinaService.getSve());
        punim = true;
        try {
            izbor.getItems().setAll(godine);
            izbor.setValue(godine.stream().filter(AkademskaGodina::isAktivna).findFirst().orElse(null));
        } finally {
            punim = false;
        }
    }

    /**
     * Postavi izabranu AG kao aktivnu. Vraća true ako je promijenjena; false ako je već aktivna,
     * ako korisnik odustane ili servis odbije (npr. AG bez cijene).
     */
    boolean postavi(AkademskaGodina godina) {
        if (godina == null || godina.isAktivna()) {
            return false;
        }
        if (!potvrda.test(pitanje(godina))) {
            return false;
        }
        try {
            godinaService.postaviAktivnu(godina.getId());
        } catch (PoslovnoPraviloException e) {
            greska.accept(e.getMessage());
            return false;
        }
        onPromijenjena.run();
        return true;
    }

    private void izaberi(AkademskaGodina godina) {
        punim = true;
        try {
            izbor.setValue(godina);
        } finally {
            punim = false;
        }
    }

    static String pitanje(AkademskaGodina godina) {
        return "Postaviti AG " + godina.getNaziv() + " kao aktivnu? Svi ekrani će raditi s ovom godinom.";
    }

    /** Servis vraća najstariju prvu; u headeru je najnovija na vrhu (mockup 02). */
    static List<AkademskaGodina> poredak(List<AkademskaGodina> godine) {
        List<AkademskaGodina> l = new ArrayList<>(godine);
        l.sort((a, b) -> b.getDatumOd().compareTo(a.getDatumOd()));
        return l;
    }
}

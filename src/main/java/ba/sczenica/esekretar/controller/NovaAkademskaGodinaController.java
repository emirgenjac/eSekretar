package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.AkademskaGodina;
import java.math.BigDecimal;
import java.time.LocalDate;
import javafx.fxml.FXML;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/** Forma dijaloga "Nova akademska godina". Servis poziva AkademskeGodineController. */
public class NovaAkademskaGodinaController {

    @FXML
    private Label lblNaziv;
    @FXML
    private DatePicker dpOd;
    @FXML
    private DatePicker dpDo;
    @FXML
    private TextField txtIznos;
    @FXML
    private TextField txtBrojOdluke;
    @FXML
    private DatePicker dpDatumOdluke;
    @FXML
    private Label lblGreske;

    @FXML
    private void initialize() {
        UnosFormat.postaviDatum(dpOd);
        UnosFormat.postaviDatum(dpDo);
        UnosFormat.postaviDatum(dpDatumOdluke);
        dpOd.valueProperty().addListener((obs, stari, novi) -> {
            lblNaziv.setText(novi == null ? "" : AkademskaGodina.nazivZa(novi));
            if (novi != null && stari != null && dpDo.getValue() != null) {
                dpDo.setValue(dpDo.getValue().plusYears(novi.getYear() - stari.getYear()));
            }
        });
    }

    /** Popunjava formu prijedlogom iz servisa. */
    public void postavi(AkademskaGodina prijedlog, BigDecimal predlozenaCijena) {
        dpOd.setValue(prijedlog.getDatumOd());
        dpDo.setValue(prijedlog.getDatumDo());
        lblNaziv.setText(prijedlog.getNaziv());
        txtIznos.setText(predlozenaCijena == null ? "" : UnosFormat.iznos(predlozenaCijena));
    }

    public AkademskaGodina getGodina() {
        return new AkademskaGodina(null,
                UnosFormat.datumIliGreska(dpOd, "Datum početka nije ispravan (npr. 01.10.2027.)."),
                UnosFormat.datumIliGreska(dpDo, "Datum završetka nije ispravan (npr. 31.07.2028.)."));
    }

    /** @throws ba.sczenica.esekretar.service.ValidacijaException ako tekst nije broj */
    public BigDecimal getIznos() {
        return UnosFormat.parseIznos(txtIznos.getText());
    }

    public String getBrojOdluke() {
        return txtBrojOdluke.getText();
    }

    public LocalDate getDatumOdluke() {
        return UnosFormat.datumIliGreska(dpDatumOdluke, "Datum odluke nije ispravan (npr. 15.09.2026.).");
    }

    public void prikaziGresku(String poruka) {
        lblGreske.setText(poruka);
        lblGreske.setManaged(true);
        lblGreske.setVisible(true);
    }
}

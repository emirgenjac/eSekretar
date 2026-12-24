package ba.sczenica.esekretar.controller;

import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.collections.ListChangeListener;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import java.util.Comparator;
import java.util.Objects;
import java.util.function.Function;

/**
 * Ćelija koja proširi svoju kolonu tako da se tekst vidi cijeli, bez "…" (npr. iznos "165,00").
 * Širina se mjeri u {@link #layoutChildren()}, kad je CSS već primijenjen, pa vrijedi za stvarni
 * font i padding (i podebljan tekst, i skaliranje ekrana na Windowsu). Kolona se samo širi.
 * <p>
 * Uz {@link #pripremi(TableView)} i {@link #tekstZaSirinu(TableColumn, Function)} kolona odmah dobije
 * širinu za najduži tekst u svim redovima (npr. zbirni red na dnu), a ne tek kad se taj red pojavi.
 */
class CelijaPunogTeksta<S, T> extends TableCell<S, T> {

    private static final String TEKST_ZA_SIRINU = "celija-punog-teksta.funkcija";
    private static final String NAJDUZI_TEKST = "celija-punog-teksta.najduzi";
    private static final String UKLAPANJE = "celija-punog-teksta.uklapanje";

    /** Rezerva za zaokruživanje, da JavaFX ne odsiječe zadnji piksel. */
    private static final double REZERVA = 4;

    /** Mjesto za vertikalni scroll bar tabele. */
    private static final double SCROLL_BAR = 16;

    /** Tekst po kojem se računa širina kolone za svaki red (isti kao u ćeliji). */
    static <S> void tekstZaSirinu(TableColumn<S, ?> kolona, Function<S, String> tekst) {
        kolona.getProperties().put(TEKST_ZA_SIRINU, tekst);
    }

    /**
     * Poslije svake promjene redova kolone dobiju širinu za najduži tekst. Kad zbir najmanjih širina
     * ne stane u tabelu, tabela dobije horizontalni scroll umjesto da zadnje kolone (npr. DUG) nestanu
     * desno. Kad stane, kolone se opet šire do pune širine tabele.
     */
    static <S> void pripremi(TableView<S> tabela) {
        tabela.getItems().addListener((ListChangeListener<S>) promjena -> zapamtiNajduzeTekstove(tabela));
        InvalidationListener provjeri = o -> {
            double potrebno = tabela.getColumns().stream().mapToDouble(TableColumn::getMinWidth).sum();
            double dostupno = tabela.getWidth() - tabela.snappedLeftInset() - tabela.snappedRightInset()
                    - SCROLL_BAR;
            boolean stane = tabela.getWidth() <= 0 || potrebno <= dostupno;
            if (stane && tabela.getColumnResizePolicy() == TableView.UNCONSTRAINED_RESIZE_POLICY) {
                tabela.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
            } else if (!stane && tabela.getColumnResizePolicy() != TableView.UNCONSTRAINED_RESIZE_POLICY) {
                tabela.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
            }
            uklopiKolone(tabela);
        };
        tabela.widthProperty().addListener(provjeri);
        tabela.getColumns().addListener((ListChangeListener<TableColumn<S, ?>>) promjena -> {
            while (promjena.next()) {
                promjena.getAddedSubList().forEach(k -> k.minWidthProperty().addListener(provjeri));
            }
            provjeri.invalidated(null);
        });
    }

    /**
     * Kolona koja se proširi dok se ćelije crtaju ne smanji ostale, pa zadnja kolona ode ispod vertikalnog
     * scroll bara. Zato se poslije crtanja kolone još jednom uklope u vidljivu širinu tabele.
     */
    private static <S> void uklopiKolone(TableView<S> tabela) {
        if (tabela.getProperties().putIfAbsent(UKLAPANJE, true) != null) {
            return;
        }
        Platform.runLater(() -> {
            tabela.getProperties().remove(UKLAPANJE);
            if (tabela.getColumnResizePolicy() != TableView.UNCONSTRAINED_RESIZE_POLICY) {
                tabela.getColumnResizePolicy().call(new TableView.ResizeFeatures<>(tabela, null, 0.0));
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static <S> void zapamtiNajduzeTekstove(TableView<S> tabela) {
        for (TableColumn<S, ?> kolona : tabela.getColumns()) {
            if (kolona.getProperties().get(TEKST_ZA_SIRINU) instanceof Function<?, ?> funkcija) {
                Function<S, String> tekst = (Function<S, String>) funkcija;
                tabela.getItems().stream()
                        .map(tekst)
                        .filter(Objects::nonNull)
                        .max(Comparator.comparingInt(String::length))
                        .ifPresent(najduzi -> kolona.getProperties().put(NAJDUZI_TEKST, najduzi));
            }
        }
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        TableColumn<S, T> kolona = getTableColumn();
        if (kolona == null) {
            return;
        }
        Font font = getFont();
        Font podebljan = Font.font(font.getFamily(), FontWeight.BOLD, font.getSize());
        double potrebno = 0;
        if (!isEmpty() && getText() != null) {
            potrebno = sirina(getText(), font);
        }
        if (kolona.getProperties().get(NAJDUZI_TEKST) instanceof String najduzi) {
            // podebljan, jer je najduži tekst obično u zbirnom redu
            potrebno = Math.max(potrebno, sirina(najduzi, podebljan));
        }
        potrebno = Math.max(potrebno, sirina(kolona.getText(), podebljan));
        potrebno = Math.ceil(potrebno + snappedLeftInset() + snappedRightInset() + REZERVA);
        if (potrebno > kolona.getMinWidth()) {
            kolona.setMinWidth(potrebno);
        }
    }

    private static double sirina(String tekst, Font font) {
        if (tekst == null || tekst.isEmpty()) {
            return 0;
        }
        Text t = new Text(tekst);
        t.setFont(font);
        return t.getLayoutBounds().getWidth();
    }
}

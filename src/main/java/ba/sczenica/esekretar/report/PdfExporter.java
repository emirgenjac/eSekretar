package ba.sczenica.esekretar.report;

import com.itextpdf.io.font.PdfEncodings;
import com.itextpdf.kernel.colors.Color;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.geom.Rectangle;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfPage;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.canvas.PdfCanvas;
import com.itextpdf.layout.Canvas;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.AreaBreak;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Div;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.AreaBreakType;
import com.itextpdf.layout.properties.OverflowWrapPropertyValue;
import com.itextpdf.layout.properties.Property;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.VerticalAlignment;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Pravi PDF (iText) po formatu D-07 §7: A4 položeno, ugrađen font s našim slovima (Liberation Sans),
 * zaglavlje ustanove samo na prvoj strani, zaglavlje tabele na svakoj strani, red se ne dijeli na dvije
 * strane, blok "Ukupno + potpisi" se ne dijeli i ne ostaje sam na strani, a u podnožju "Strana X od Y".
 */
public class PdfExporter implements Exporter {

    static final String FONT = "/fonts/LiberationSans-Regular.ttf";
    static final String FONT_BOLD = "/fonts/LiberationSans-Bold.ttf";
    /** Koliko posljednjih redova tabele ide s potpisima na novu stranu (D-07 §7). */
    static final int REDOVA_UZ_POTPISE = 3;

    private static final float MM = 72f / 25.4f;
    private static final float VELICINA_TABELE = 8.5f;
    /** Lijevi + desni padding (3 + 3) i ivice ćelije, uz malu rezervu. */
    private static final float RUB_CELIJE = 8f;
    /** Najšira kolona u podijeljenom custom upitu, da dugačak tekst ne pojede cijelu stranicu. */
    private static final float MAX_KOLONA = 150f;
    private static final Color SIVA_ZAGLAVLJE = new DeviceRgb(0xE7, 0xE6, 0xE6);
    private static final Color SIVA_ISTAKNUT = new DeviceRgb(0xF2, 0xF2, 0xF2);
    private static final Color SIVA_IVICA = new DeviceRgb(0x80, 0x80, 0x80);
    private static final Color SIVA_TEKST = new DeviceRgb(0x55, 0x55, 0x55);

    private static byte[] fontRegular;
    private static byte[] fontBold;

    @Override
    public void izvezi(TableData podaci, OutputStream izlaz) throws IOException {
        Rezultat prvi = sloziStrane(podaci, false);
        Rezultat konacni = prvi.krajNaNovojStrani && podaci.redovi().size() > REDOVA_UZ_POTPISE
                ? sloziStrane(podaci, true) : prvi;
        izlaz.write(podnozje(konacni.pdf, podaci));
    }

    private record Rezultat(byte[] pdf, boolean krajNaNovojStrani) {
    }

    /**
     * Slaže dokument bez podnožja. Ako {@code prelomPrijeKraja}, posljednja tri reda tabele idu na novu
     * stranu zajedno s blokom potpisa (tabela se tu nastavlja s ponovljenim zaglavljem).
     */
    private Rezultat sloziStrane(TableData p, boolean prelomPrijeKraja) throws IOException {
        ByteArrayOutputStream bajtovi = new ByteArrayOutputStream();
        boolean krajPomjeren;
        try (PdfDocument pdf = new PdfDocument(new PdfWriter(bajtovi))) {
            pdf.getDocumentInfo().setTitle(p.naslovDokumenta());
            pdf.getDocumentInfo().setAuthor("eSekretar");
            pdf.getDocumentInfo().setCreator("eSekretar");
            PdfFont font = font(regular());
            PdfFont bold = font(boldBajtovi());
            PageSize velicina = p.polozeno() ? PageSize.A4.rotate() : PageSize.A4;
            Document doc = new Document(pdf, velicina);
            doc.setMargins(12 * MM, 12 * MM, 15 * MM, 12 * MM);
            doc.setFont(font);

            doc.add(zaglavlje(p, bold));
            doc.add(new Paragraph(p.naslov()).setFont(bold).setFontSize(13)
                    .setTextAlignment(TextAlignment.CENTER).setMarginTop(10).setMarginBottom(2));
            if (p.podnaslov() != null) {
                doc.add(new Paragraph(p.podnaslov()).setFontSize(10).setTextAlignment(TextAlignment.CENTER)
                        .setMarginTop(0).setMarginBottom(8));
            }

            List<TableData.Red> redovi = p.redovi();
            float sirinaStrane = velicina.getWidth() - doc.getLeftMargin() - doc.getRightMargin();
            if (p.dijeliKolone()) {
                dodajDijelove(doc, p, redovi, sirinaStrane, font, bold);
            } else {
                float[] sirine = sirineKolona(p, sirinaStrane, font, bold);
                if (prelomPrijeKraja) {
                    int granica = redovi.size() - REDOVA_UZ_POTPISE;
                    doc.add(tabela(p, redovi.subList(0, granica), sirine, bold));
                    doc.add(new AreaBreak(AreaBreakType.NEXT_PAGE));
                    doc.add(tabela(p, redovi.subList(granica, redovi.size()), sirine, bold));
                } else {
                    doc.add(tabela(p, redovi, sirine, bold));
                }
            }
            int stranaTabele = doc.getRenderer().getCurrentArea().getPageNumber();
            doc.add(kraj(p, bold));
            krajPomjeren = doc.getRenderer().getCurrentArea().getPageNumber() > stranaTabele;
            doc.close();
        }
        return new Rezultat(bajtovi.toByteArray(), krajPomjeren);
    }

    private static Table zaglavlje(TableData p, PdfFont bold) {
        Table t = new Table(UnitValue.createPercentArray(new float[] {65, 35})).useAllAvailableWidth();
        Cell lijevo = new Cell().setBorder(Border.NO_BORDER).setPadding(0);
        if (p.ustanova() != null) {
            lijevo.add(new Paragraph(p.ustanova()).setFont(bold).setFontSize(11).setMargin(0));
        }
        if (p.adresaUstanove() != null) {
            lijevo.add(new Paragraph(p.adresaUstanove()).setFontSize(10).setMargin(0));
        }
        Cell desno = new Cell().setBorder(Border.NO_BORDER).setPadding(0).setTextAlignment(TextAlignment.RIGHT);
        if (p.sluzbeni()) {
            desno.add(new Paragraph("Broj: ________________________").setFontSize(10).setMargin(0));
        }
        desno.add(new Paragraph("Datum: " + Formatiranje.datum(p.datum())).setFontSize(10).setMargin(0)
                .setMarginTop(4));
        t.addCell(lijevo);
        t.addCell(desno);
        return t;
    }

    private static Table tabela(TableData p, List<TableData.Red> redovi, float[] sirine, PdfFont bold) {
        List<Kolona> kolone = p.kolone();
        Table t = new Table(UnitValue.createPointArray(sirine)).setFixedLayout();
        for (Kolona k : kolone) {
            t.addHeaderCell(new Cell().add(new Paragraph(k.naslov()).setMargin(0))
                    .setFont(bold).setFontSize(VELICINA_TABELE).setBackgroundColor(SIVA_ZAGLAVLJE)
                    .setTextAlignment(TextAlignment.CENTER).setVerticalAlignment(VerticalAlignment.MIDDLE)
                    .setBorder(new SolidBorder(SIVA_IVICA, 0.5f)).setPadding(3));
        }
        for (TableData.Red red : redovi) {
            for (int i = 0; i < kolone.size(); i++) {
                Kolona k = kolone.get(i);
                Cell c = new Cell()
                        .add(new Paragraph(Formatiranje.tekst(red.celija(i), k.tip())).setMargin(0))
                        .setFontSize(VELICINA_TABELE)
                        .setTextAlignment(poravnanje(k.poravnanje()))
                        .setVerticalAlignment(VerticalAlignment.MIDDLE)
                        .setBorder(new SolidBorder(SIVA_IVICA, 0.5f))
                        .setPaddingTop(3).setPaddingBottom(3).setPaddingLeft(3).setPaddingRight(3);
                c.setKeepTogether(true);
                if (red.istaknut()) {
                    c.setFont(bold).setBackgroundColor(SIVA_ISTAKNUT);
                }
                t.addCell(c);
            }
        }
        return t;
    }

    /**
     * Custom upit: kolone koje ne stanu u širinu stranice idu u sljedeći dio.
     * Prva kolona se ponavlja u svakom dijelu da se red prepozna.
     */
    private static void dodajDijelove(Document doc, TableData p, List<TableData.Red> redovi,
                                      float sirinaStrane, PdfFont font, PdfFont bold) {
        float[] prirodne = prirodneSirine(p, sirinaStrane, font, bold);
        List<List<Integer>> dijelovi = dijeloviKolona(prirodne, sirinaStrane);
        for (int dio = 0; dio < dijelovi.size(); dio++) {
            if (dio > 0) {
                doc.add(new AreaBreak(AreaBreakType.NEXT_PAGE));
            }
            if (dijelovi.size() > 1) {
                doc.add(new Paragraph("Dio " + (dio + 1) + " od " + dijelovi.size())
                        .setFont(bold).setFontSize(10).setTextAlignment(TextAlignment.CENTER)
                        .setMarginTop(0).setMarginBottom(6));
            }
            List<Integer> indeksi = dijelovi.get(dio);
            float[] sirine = new float[indeksi.size()];
            float zbir = 0;
            for (int i = 0; i < indeksi.size(); i++) {
                sirine[i] = prirodne[indeksi.get(i)];
                zbir += sirine[i];
            }
            if (zbir > 0 && zbir < sirinaStrane) {
                float faktor = sirinaStrane / zbir;
                for (int i = 0; i < sirine.length; i++) {
                    sirine[i] *= faktor;
                }
            }
            doc.add(tabela(p, redovi, sirine, bold, indeksi, true));
        }
    }

    /** Širina po najdužem tekstu, ograničena da duga kolona ne izađe iz stranice. */
    static float[] prirodneSirine(TableData p, float stranica, PdfFont font, PdfFont bold) {
        List<Kolona> kolone = p.kolone();
        float[] sirine = new float[kolone.size()];
        float granica = Math.min(MAX_KOLONA, stranica);
        for (int i = 0; i < kolone.size(); i++) {
            Kolona k = kolone.get(i);
            float sirina = bold.getWidth(k.naslov(), VELICINA_TABELE);
            for (TableData.Red red : p.redovi()) {
                PdfFont f = red.istaknut() ? bold : font;
                sirina = Math.max(sirina, f.getWidth(Formatiranje.tekst(red.celija(i), k.tip()), VELICINA_TABELE));
            }
            sirine[i] = Math.min(sirina + RUB_CELIJE, granica);
        }
        return sirine;
    }

    /**
     * Grupe indeksa kolona čiji zbir širina staje u stranicu.
     * Svaka grupa poslije prve počinje kolonom 0.
     */
    static List<List<Integer>> dijeloviKolona(float[] sirine, float stranica) {
        List<List<Integer>> dijelovi = new ArrayList<>();
        int i = 0;
        while (i < sirine.length) {
            List<Integer> dio = new ArrayList<>();
            float zbir = 0;
            boolean kljuc = i > 0 && sirine[0] + sirine[i] <= stranica;
            if (kljuc) {
                dio.add(0);
                zbir = sirine[0];
            }
            while (i < sirine.length && (dio.isEmpty() || zbir + sirine[i] <= stranica)) {
                dio.add(i);
                zbir += sirine[i];
                i++;
            }
            dijelovi.add(dio);
        }
        return dijelovi;
    }

    private static Table tabela(TableData p, List<TableData.Red> redovi, float[] sirine, PdfFont bold,
                                List<Integer> indeksi, boolean prelomiTekst) {
        List<Kolona> kolone = p.kolone();
        Table t = new Table(UnitValue.createPointArray(sirine)).setFixedLayout();
        for (int indeks : indeksi) {
            Paragraph naslov = new Paragraph(kolone.get(indeks).naslov()).setMargin(0);
            if (prelomiTekst) {
                naslov.setProperty(Property.OVERFLOW_WRAP, OverflowWrapPropertyValue.ANYWHERE);
            }
            t.addHeaderCell(new Cell().add(naslov)
                    .setFont(bold).setFontSize(VELICINA_TABELE).setBackgroundColor(SIVA_ZAGLAVLJE)
                    .setTextAlignment(TextAlignment.CENTER).setVerticalAlignment(VerticalAlignment.MIDDLE)
                    .setBorder(new SolidBorder(SIVA_IVICA, 0.5f)).setPadding(3));
        }
        for (TableData.Red red : redovi) {
            for (int indeks : indeksi) {
                Kolona k = kolone.get(indeks);
                Paragraph tekst = new Paragraph(Formatiranje.tekst(red.celija(indeks), k.tip())).setMargin(0);
                if (prelomiTekst) {
                    tekst.setProperty(Property.OVERFLOW_WRAP, OverflowWrapPropertyValue.ANYWHERE);
                }
                Cell c = new Cell()
                        .add(tekst)
                        .setFontSize(VELICINA_TABELE)
                        .setTextAlignment(poravnanje(k.poravnanje()))
                        .setVerticalAlignment(VerticalAlignment.MIDDLE)
                        .setBorder(new SolidBorder(SIVA_IVICA, 0.5f))
                        .setPaddingTop(3).setPaddingBottom(3).setPaddingLeft(3).setPaddingRight(3);
                c.setKeepTogether(true);
                if (red.istaknut()) {
                    c.setFont(bold).setBackgroundColor(SIVA_ISTAKNUT);
                }
                t.addCell(c);
            }
        }
        return t;
    }

    /**
     * Širine kolona u tačkama. Kolona bez preloma dobije onoliko koliko treba njen najduži tekst (D-07 §7:
     * samo fakultet se smije prelomiti), a ostatak širine se dijeli kolonama s prelomom po njihovoj širini.
     * Ako sve ne stane, širine su srazmjerne {@link Kolona#sirina()}.
     */
    static float[] sirineKolona(TableData p, float ukupno, PdfFont font, PdfFont bold) {
        List<Kolona> kolone = p.kolone();
        int n = kolone.size();
        float[] min = new float[n];
        float zbirFiksnih = 0;
        double zbirRelativnihPrelom = 0;
        for (int i = 0; i < n; i++) {
            Kolona k = kolone.get(i);
            float najduzaRijec = 0;
            for (String rijec : k.naslov().split("\\s+")) {
                najduzaRijec = Math.max(najduzaRijec, bold.getWidth(rijec, VELICINA_TABELE));
            }
            float sirina = najduzaRijec;
            if (!k.prelom()) {
                for (TableData.Red red : p.redovi()) {
                    PdfFont f = red.istaknut() ? bold : font;
                    sirina = Math.max(sirina, f.getWidth(Formatiranje.tekst(red.celija(i), k.tip()), VELICINA_TABELE));
                }
                zbirFiksnih += sirina + RUB_CELIJE;
            } else {
                zbirRelativnihPrelom += k.sirina();
            }
            min[i] = sirina + RUB_CELIJE;
        }
        float[] sirine = new float[n];
        float ostatak = ukupno - zbirFiksnih;
        boolean stane = zbirRelativnihPrelom > 0 ? ostatak > 0 : ostatak >= 0;
        if (stane) {
            for (int i = 0; i < n; i++) {
                Kolona k = kolone.get(i);
                if (k.prelom()) {
                    sirine[i] = (float) (ostatak * k.sirina() / zbirRelativnihPrelom);
                } else {
                    // Bez kolona s prelomom višak ide svima srazmjerno.
                    sirine[i] = zbirRelativnihPrelom > 0 ? min[i] : min[i] + ostatak * min[i] / zbirFiksnih;
                }
            }
            boolean prelomDovoljan = true;
            for (int i = 0; i < n; i++) {
                if (kolone.get(i).prelom() && sirine[i] < min[i]) {
                    prelomDovoljan = false;
                }
            }
            if (prelomDovoljan) {
                return sirine;
            }
        }
        double zbir = kolone.stream().mapToDouble(Kolona::sirina).sum();
        for (int i = 0; i < n; i++) {
            sirine[i] = (float) (ukupno * kolone.get(i).sirina() / zbir);
        }
        return sirine;
    }

    /** "Ukupno", mjesto i datum, potpisi: jedan blok koji se ne dijeli. */
    private static Div kraj(TableData p, PdfFont bold) {
        Div d = new Div().setKeepTogether(true).setMarginTop(8);
        if (p.ukupno() != null) {
            d.add(new Paragraph(p.ukupno()).setFont(bold).setFontSize(10).setMargin(0));
        }
        if (!p.sluzbeni()) {
            return d;
        }
        d.add(new Paragraph(p.mjestoIDatum()).setFontSize(10).setMargin(0));
        Table potpisi = new Table(UnitValue.createPercentArray(new float[] {28, 44, 28})).useAllAvailableWidth()
                .setMarginTop(18);
        potpisi.addCell(bezIvice("Sačinio/la:", TextAlignment.LEFT));
        potpisi.addCell(bezIvice("", TextAlignment.CENTER));
        potpisi.addCell(bezIvice("Direktor:", TextAlignment.LEFT));
        potpisi.addCell(bezIvice("", TextAlignment.LEFT).setHeight(26)
                .setBorderBottom(new SolidBorder(SIVA_TEKST, 0.6f)));
        potpisi.addCell(bezIvice("M.P.", TextAlignment.CENTER).setVerticalAlignment(VerticalAlignment.BOTTOM));
        potpisi.addCell(bezIvice("", TextAlignment.LEFT).setBorderBottom(new SolidBorder(SIVA_TEKST, 0.6f)));
        potpisi.addCell(bezIvice("(sekretar)", TextAlignment.LEFT).setFontSize(8).setFontColor(SIVA_TEKST));
        potpisi.addCell(bezIvice("", TextAlignment.LEFT));
        potpisi.addCell(bezIvice("", TextAlignment.LEFT));
        d.add(potpisi);
        return d;
    }

    private static Cell bezIvice(String tekst, TextAlignment a) {
        return new Cell().add(new Paragraph(tekst).setMargin(0)).setBorder(Border.NO_BORDER)
                .setFontSize(10).setTextAlignment(a).setPadding(1);
    }

    /** Drugi prolaz: kad je poznat broj strana, upisuje podnožje na svaku stranu. */
    private static byte[] podnozje(byte[] pdfBajtovi, TableData p) throws IOException {
        ByteArrayOutputStream izlaz = new ByteArrayOutputStream();
        try (PdfDocument pdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(pdfBajtovi)),
                new PdfWriter(izlaz))) {
            PdfFont font = font(regular());
            int ukupno = pdf.getNumberOfPages();
            for (int i = 1; i <= ukupno; i++) {
                PdfPage strana = pdf.getPage(i);
                Rectangle r = strana.getPageSize();
                float y = 8 * MM;
                try (Canvas c = new Canvas(new PdfCanvas(strana), r)) {
                    c.setFont(font).setFontSize(7).setFontColor(SIVA_TEKST);
                    c.showTextAligned(p.podnozje(), 12 * MM, y, TextAlignment.LEFT);
                    c.showTextAligned("Strana " + i + " od " + ukupno, r.getWidth() - 12 * MM, y,
                            TextAlignment.RIGHT);
                }
            }
        }
        return izlaz.toByteArray();
    }

    private static TextAlignment poravnanje(Poravnanje p) {
        return switch (p) {
            case LIJEVO -> TextAlignment.LEFT;
            case CENTAR -> TextAlignment.CENTER;
            case DESNO -> TextAlignment.RIGHT;
        };
    }

    static PdfFont font(byte[] bajtovi) throws IOException {
        return PdfFontFactory.createFont(bajtovi, PdfEncodings.IDENTITY_H,
                PdfFontFactory.EmbeddingStrategy.FORCE_EMBEDDED);
    }

    static synchronized byte[] regular() {
        if (fontRegular == null) {
            fontRegular = ucitaj(FONT);
        }
        return fontRegular;
    }

    static synchronized byte[] boldBajtovi() {
        if (fontBold == null) {
            fontBold = ucitaj(FONT_BOLD);
        }
        return fontBold;
    }

    private static byte[] ucitaj(String putanja) {
        try (InputStream in = PdfExporter.class.getResourceAsStream(putanja)) {
            if (in == null) {
                throw new IllegalStateException("Nema fonta u resursima: " + putanja);
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

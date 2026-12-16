package ba.sczenica.esekretar.report;

import ba.sczenica.esekretar.model.KarticaStudenta;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.MjesecUplate;
import ba.sczenica.esekretar.model.Mjeseci;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.Color;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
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
import com.itextpdf.layout.borders.DashedBorder;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Div;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.HorizontalAlignment;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.VerticalAlignment;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * PDF kartica studenta (Z-04, FR-23): A4 uspravno, isti font i zaglavlje ustanove kao izvještaji (D-07),
 * fotografija gore desno, pa lični podaci, prijava za aktivnu AG, smještaj, uplate i historija statusa.
 * Sekcija bez podataka ima jednu rečenicu umjesto prazne tabele. U podnožju je ime studenta i "Strana X od Y".
 */
public class KarticaStudentaPdf {

    private static final float MM = 72f / 25.4f;
    private static final float TEKST = 9f;
    private static final float TABELA = 8.5f;
    private static final String NEMA = "—";
    private static final DateTimeFormatter VRIJEME = DateTimeFormatter.ofPattern("dd.MM.yyyy. HH:mm");
    private static final Color SIVA_ZAGLAVLJE = new DeviceRgb(0xE7, 0xE6, 0xE6);
    private static final Color SIVA_IVICA = new DeviceRgb(0x80, 0x80, 0x80);
    private static final Color SIVA_LINIJA = new DeviceRgb(0xBF, 0xBF, 0xBF);
    private static final Color SIVA_TEKST = new DeviceRgb(0x55, 0x55, 0x55);

    public void izvezi(KarticaStudenta k, OutputStream izlaz) throws IOException {
        izlaz.write(podnozje(slozi(k), k));
    }

    private byte[] slozi(KarticaStudenta k) throws IOException {
        ByteArrayOutputStream bajtovi = new ByteArrayOutputStream();
        try (PdfDocument pdf = new PdfDocument(new PdfWriter(bajtovi))) {
            Student s = k.student();
            pdf.getDocumentInfo().setTitle("Kartica studenta: " + s.getPunoIme());
            pdf.getDocumentInfo().setAuthor("eSekretar");
            pdf.getDocumentInfo().setCreator("eSekretar");
            PdfFont font = PdfExporter.font(PdfExporter.regular());
            PdfFont bold = PdfExporter.font(PdfExporter.boldBajtovi());
            Document doc = new Document(pdf, PageSize.A4);
            doc.setMargins(15 * MM, 15 * MM, 18 * MM, 15 * MM);
            doc.setFont(font).setFontSize(TEKST);

            doc.add(zaglavlje(k, bold));
            doc.add(new Paragraph("KARTICA STUDENTA").setFont(bold).setFontSize(14)
                    .setTextAlignment(TextAlignment.CENTER).setMarginTop(10).setMarginBottom(0));
            doc.add(new Paragraph(k.nazivGodine() == null ? "Nema aktivne akademske godine"
                    : "Akademska godina " + k.nazivGodine())
                    .setTextAlignment(TextAlignment.CENTER).setFontColor(SIVA_TEKST).setMarginTop(0).setMarginBottom(8));

            doc.add(licniPodaci(k, bold));
            if (s.isStrani()) {
                doc.add(naslov("Strani student", bold));
                doc.add(dvijeKolone(
                        List.of(par("Država", s.getDrzava()), par("Broj pasoša", s.getBrojPasosa())),
                        List.of(par("Program razmjene", s.getProgramRazmjene()), par("Boravak", period(s))), bold));
            }
            prijava(doc, k, bold);
            if (k.prijava() != null) {
                smjestaj(doc, k, bold);
                uplate(doc, k, bold);
                historija(doc, k, bold);
            }
            if (s.getNapomena() != null && !s.getNapomena().isBlank()) {
                doc.add(naslov("Napomena", bold));
                doc.add(new Paragraph(s.getNapomena()).setMargin(0));
            }
            doc.close();
        }
        return bajtovi.toByteArray();
    }

    // --- sekcije ---

    private static Table zaglavlje(KarticaStudenta k, PdfFont bold) {
        Table t = new Table(UnitValue.createPercentArray(new float[] {65, 35})).useAllAvailableWidth();
        Cell lijevo = new Cell().setBorder(Border.NO_BORDER).setPadding(0);
        if (k.ustanova() != null) {
            lijevo.add(new Paragraph(k.ustanova()).setFont(bold).setFontSize(11).setMargin(0));
        }
        if (k.adresaUstanove() != null && !k.adresaUstanove().isBlank()) {
            lijevo.add(new Paragraph(k.adresaUstanove()).setFontSize(10).setMargin(0));
        }
        Cell desno = new Cell().setBorder(Border.NO_BORDER).setPadding(0).setTextAlignment(TextAlignment.RIGHT)
                .add(new Paragraph("Datum: " + Formatiranje.datum(k.datum())).setFontSize(10).setMargin(0));
        t.addCell(lijevo);
        t.addCell(desno);
        return t;
    }

    /** Lični podaci lijevo, fotografija desno (35 × 47 mm, kao fotografija za ličnu kartu). */
    private static Table licniPodaci(KarticaStudenta k, PdfFont bold) {
        Student s = k.student();
        List<String[]> redovi = new ArrayList<>();
        redovi.add(par("Prezime (ime roditelja) ime", s.getPunoIme()));
        redovi.add(par("Spol", s.getSpol() == null ? null : s.getSpol() == Spol.M ? "muški" : "ženski"));
        if (!s.isStrani() || s.getJmbg() != null) {
            redovi.add(par("JMBG", s.getJmbg()));
        }
        redovi.add(par("Broj lične karte", s.getBrojLicne()));
        redovi.add(par("Adresa", s.getAdresa()));
        redovi.add(par("Općina", s.getOpcina()));
        redovi.add(par("Kanton", k.kanton()));
        redovi.add(par("Telefon", s.getTelefon()));
        redovi.add(par("E-mail", s.getEmail()));
        redovi.add(par("Telefoni roditelja", telefoni(s.getTelefoniRoditelja())));

        Table t = new Table(UnitValue.createPercentArray(new float[] {72, 28})).useAllAvailableWidth();
        Cell lijevo = new Cell().setBorder(Border.NO_BORDER).setPadding(0).setPaddingRight(10);
        lijevo.add(naslov("Lični podaci", bold).setMarginTop(0));
        lijevo.add(parovi(redovi, bold, 40));
        Cell desno = new Cell().setBorder(Border.NO_BORDER).setPadding(0).setVerticalAlignment(VerticalAlignment.TOP);
        desno.add(fotografija(k.fotografija()));
        t.addCell(lijevo);
        t.addCell(desno);
        return t;
    }

    private static Div fotografija(byte[] slika) {
        float sirina = 35 * MM;
        float visina = 47 * MM;
        Div okvir = new Div().setWidth(sirina).setHeight(visina).setHorizontalAlignment(HorizontalAlignment.RIGHT)
                .setMarginTop(4);
        if (slika == null) {
            return okvir.setBorder(new DashedBorder(SIVA_IVICA, 0.6f))
                    .add(new Paragraph("bez fotografije").setFontSize(8).setFontColor(SIVA_TEKST)
                            .setTextAlignment(TextAlignment.CENTER).setMarginTop(visina / 2 - 6));
        }
        Image img = new Image(ImageDataFactory.create(slika)).scaleToFit(sirina, visina)
                .setHorizontalAlignment(HorizontalAlignment.CENTER);
        return okvir.setBorder(new SolidBorder(SIVA_LINIJA, 0.5f)).add(img);
    }

    private static void prijava(Document doc, KarticaStudenta k, PdfFont bold) {
        doc.add(naslov(k.nazivGodine() == null ? "Prijava" : "Prijava za AG " + k.nazivGodine(), bold));
        Prijava p = k.prijava();
        if (k.nazivGodine() == null) {
            doc.add(napomena("Nije postavljena aktivna akademska godina."));
            return;
        }
        if (p == null) {
            doc.add(napomena("Student nema prijavu za ovu akademsku godinu."));
            return;
        }
        List<String[]> lijevo = new ArrayList<>();
        lijevo.add(par("Status", p.getStatus() == null ? null : p.getStatus().getOpis()
                + (p.isPrimljenNaknadno() ? " (naknadno, sa liste čekanja)" : "")));
        lijevo.add(par("Fakultet", p.getFakultet()));
        lijevo.add(par("Godina / ciklus", p.getGodinaStudijaCiklus()));
        lijevo.add(par("Trajanje studija", p.getTrajanjeStudija() == null ? null : p.getTrajanjeStudija() + " god."));
        lijevo.add(par("Godina upisa", p.getGodinaUpisa() == null ? null : String.valueOf(p.getGodinaUpisa())));
        List<String[]> desno = new ArrayList<>();
        desno.add(par("Datum prijave", Formatiranje.datum(p.getDatumPrijave())));
        desno.add(par("Broj ugovora", p.getBrojUgovora()));
        desno.add(par("Broj kartice", p.getBrojKartice()));
        desno.add(par("Ljekarsko uvjerenje", p.isLjekarskoUvjerenje() ? "DA" : "NE"));
        desno.add(par("Fakultetsko uvjerenje", p.isFakultetskoUvjerenje() ? "DA" : "NE"));
        if (p.getBodovi() != null) {
            desno.add(par("Bodovi", Formatiranje.iznos(p.getBodovi())));
        }
        doc.add(dvijeKolone(lijevo, desno, bold));
        List<String[]> ispod = new ArrayList<>();
        if (p.getRazlogOdbijanja() != null && !p.getRazlogOdbijanja().isBlank()) {
            ispod.add(par("Razlog odbijanja", p.getRazlogOdbijanja()));
        }
        if (p.getNapomena() != null && !p.getNapomena().isBlank()) {
            ispod.add(par("Napomena", p.getNapomena()));
        }
        if (!ispod.isEmpty()) {
            doc.add(parovi(ispod, bold, 20));
        }
    }

    private static void smjestaj(Document doc, KarticaStudenta k, PdfFont bold) {
        doc.add(naslov("Smještaj", bold));
        if (k.smjestaj().isEmpty()) {
            doc.add(napomena("Student nije bio zadužen u sobu u ovoj akademskoj godini."));
            return;
        }
        Table t = tabela(new float[] {15, 20, 20, 45}, bold, "Soba", "Zadužen", "Razdužen", "Razlog razduženja");
        for (KarticaStudenta.RedSmjestaja r : k.smjestaj()) {
            t.addCell(celija(r.soba(), TextAlignment.CENTER));
            t.addCell(celija(Formatiranje.datum(r.od()), TextAlignment.CENTER));
            t.addCell(celija(r.doDana() == null ? "u sobi" : Formatiranje.datum(r.doDana()), TextAlignment.CENTER));
            t.addCell(celija(r.razlog(), TextAlignment.LEFT));
        }
        doc.add(t);
    }

    private static void uplate(Document doc, KarticaStudenta k, PdfFont bold) {
        doc.add(naslov("Uplate", bold));
        KarticaUplata u = k.uplate();
        if (u == null) {
            doc.add(napomena(k.smjestaj().isEmpty() ? "Nema uplata jer student nije bio u domu."
                    : "Uplate nisu obračunate (akademska godina nema cijenu smještaja)."));
            return;
        }
        doc.add(new Paragraph("Cijena smještaja: " + Formatiranje.iznos(u.cijena()) + " KM mjesečno")
                .setMargin(0).setMarginBottom(3));
        Table t = tabela(new float[] {14, 18, 18, 18, 32}, bold, "Mjesec", "Obaveza (KM)", "Uplaćeno (KM)",
                "Datum uplate", "Priznanica");
        for (MjesecUplate m : u.mjeseci()) {
            if (!m.imaObavezu() && m.uplata() == null) {
                continue;
            }
            t.addCell(celija(Mjeseci.rimski(m.mjesec()), TextAlignment.LEFT));
            t.addCell(celija(m.imaObavezu() ? Formatiranje.iznos(m.obaveza()) : "", TextAlignment.RIGHT));
            // Isti tekst kao kolona "Uplaćeno" na tabu Uplate.
            String uplaceno = switch (m.stanje()) {
                case PLACENO -> Formatiranje.iznos(m.uplaceno());
                case ZA_POVRAT -> Formatiranje.iznos(m.uplaceno()) + " (za povrat)";
                case NEPLACENO -> "0,00 (neplaćeno)";
                case NIJE_DOSPJELO -> "nije dospjelo";
                default -> m.uplata() == null ? "" : Formatiranje.iznos(m.uplaceno());
            };
            t.addCell(celija(uplaceno, TextAlignment.RIGHT));
            t.addCell(celija(m.uplata() == null ? "" : Formatiranje.datum(m.uplata().getDatumUplate()),
                    TextAlignment.CENTER));
            t.addCell(celija(m.uplata() == null ? "" : m.uplata().getBrojPriznanice(), TextAlignment.LEFT));
        }
        doc.add(t);
        String dug = "Dug na " + Formatiranje.datum(u.stanjeNa()) + ": " + Formatiranje.iznos(u.dug().max(BigDecimal.ZERO))
                + " KM" + (u.neplaceniMjeseci().isEmpty() ? "" : " (neplaćeno: " + Mjeseci.lista(u.neplaceniMjeseci()) + ")");
        if (u.imaZaPovrat()) {
            dug += ", za povrat " + Formatiranje.iznos(u.zaPovrat()) + " KM (" + Mjeseci.lista(u.mjeseciZaPovrat())
                    + ", uplata poslije razduženja)";
        } else if (u.dug().signum() < 0) {
            dug += ", uplaćeno unaprijed " + Formatiranje.iznos(u.dug().negate()) + " KM";
        }
        doc.add(new Paragraph(dug).setFont(bold).setMargin(0).setMarginTop(3));
    }

    private static void historija(Document doc, KarticaStudenta k, PdfFont bold) {
        if (k.historija().isEmpty()) {
            return;
        }
        doc.add(naslov("Historija statusa", bold));
        Table t = tabela(new float[] {22, 33, 45}, bold, "Datum", "Promjena", "Napomena");
        for (PrijavaStatusHistorija h : k.historija()) {
            String promjena = (h.getStariStatus() == null ? "" : h.getStariStatus().getOpis() + " → ")
                    + h.getNoviStatus().getOpis();
            t.addCell(celija(h.getKreirano() == null ? "" : h.getKreirano().format(VRIJEME), TextAlignment.CENTER));
            t.addCell(celija(promjena, TextAlignment.LEFT));
            t.addCell(celija(h.getNapomena(), TextAlignment.LEFT));
        }
        doc.add(t);
    }

    // --- dijelovi ---

    private static Paragraph naslov(String tekst, PdfFont bold) {
        // keepWithNext: naslov ne ostaje sam na dnu strane bez svoje tabele.
        return new Paragraph(tekst.toUpperCase()).setFont(bold).setFontSize(10).setMarginTop(8).setMarginBottom(3)
                .setPaddingBottom(1).setBorderBottom(new SolidBorder(SIVA_LINIJA, 0.6f)).setKeepWithNext(true);
    }

    private static Paragraph napomena(String tekst) {
        return new Paragraph(tekst).setFontColor(SIVA_TEKST).setMargin(0);
    }

    private static String[] par(String oznaka, String vrijednost) {
        return new String[] {oznaka, vrijednost == null || vrijednost.isBlank() ? NEMA : vrijednost};
    }

    /**
     * Oznaka: vrijednost, bez ivica; red se ne dijeli na dvije strane.
     *
     * @param oznaka širina kolone s oznakama u procentima
     */
    private static Table parovi(List<String[]> redovi, PdfFont bold, float oznaka) {
        Table t = new Table(UnitValue.createPercentArray(new float[] {oznaka, 100 - oznaka})).useAllAvailableWidth();
        for (String[] r : redovi) {
            t.addCell(new Cell().add(new Paragraph(r[0]).setMargin(0)).setBorder(Border.NO_BORDER)
                    .setFontColor(SIVA_TEKST).setPadding(1).setKeepTogether(true));
            t.addCell(new Cell().add(new Paragraph(r[1]).setMargin(0)).setBorder(Border.NO_BORDER)
                    .setFont(bold).setPadding(1).setKeepTogether(true));
        }
        return t;
    }

    /** Dva stupca parova jedan pored drugog, da kratki podaci ne troše pola strane. */
    private static Table dvijeKolone(List<String[]> lijevo, List<String[]> desno, PdfFont bold) {
        Table t = new Table(UnitValue.createPercentArray(new float[] {50, 50})).useAllAvailableWidth();
        t.addCell(new Cell().setBorder(Border.NO_BORDER).setPadding(0).setPaddingRight(8)
                .add(parovi(lijevo, bold, 40)));
        t.addCell(new Cell().setBorder(Border.NO_BORDER).setPadding(0).setPaddingLeft(8)
                .add(parovi(desno, bold, 45)));
        return t;
    }

    private static Table tabela(float[] sirine, PdfFont bold, String... zaglavlje) {
        Table t = new Table(UnitValue.createPercentArray(sirine)).useAllAvailableWidth();
        for (String z : zaglavlje) {
            t.addHeaderCell(new Cell().add(new Paragraph(z).setMargin(0)).setFont(bold).setFontSize(TABELA)
                    .setBackgroundColor(SIVA_ZAGLAVLJE).setTextAlignment(TextAlignment.CENTER)
                    .setBorder(new SolidBorder(SIVA_IVICA, 0.5f)).setPadding(3));
        }
        return t;
    }

    private static Cell celija(String tekst, TextAlignment poravnanje) {
        return new Cell().add(new Paragraph(tekst == null ? "" : tekst).setMargin(0)).setFontSize(TABELA)
                .setTextAlignment(poravnanje).setBorder(new SolidBorder(SIVA_IVICA, 0.5f)).setPadding(2)
                .setPaddingLeft(3).setPaddingRight(3).setKeepTogether(true);
    }

    private static String telefoni(List<TelefonRoditelja> telefoni) {
        if (telefoni == null || telefoni.isEmpty()) {
            return null;
        }
        return telefoni.stream()
                .map(t -> t.getOpis() == null || t.getOpis().isBlank() ? t.getBroj() : t.getOpis() + ": " + t.getBroj())
                .collect(Collectors.joining(", "));
    }

    private static String period(Student s) {
        if (s.getBoravakOd() == null && s.getBoravakDo() == null) {
            return null;
        }
        return (s.getBoravakOd() == null ? "?" : Formatiranje.datum(s.getBoravakOd())) + " – "
                + (s.getBoravakDo() == null ? "?" : Formatiranje.datum(s.getBoravakDo()));
    }

    /** Drugi prolaz: kad je poznat broj strana, upisuje podnožje na svaku stranu. */
    private static byte[] podnozje(byte[] pdfBajtovi, KarticaStudenta k) throws IOException {
        ByteArrayOutputStream izlaz = new ByteArrayOutputStream();
        try (PdfDocument pdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(pdfBajtovi)),
                new PdfWriter(izlaz))) {
            PdfFont font = PdfExporter.font(PdfExporter.regular());
            int ukupno = pdf.getNumberOfPages();
            String lijevo = "eSekretar · Kartica studenta: " + k.student().getPunoIme();
            for (int i = 1; i <= ukupno; i++) {
                PdfPage strana = pdf.getPage(i);
                Rectangle r = strana.getPageSize();
                try (Canvas c = new Canvas(new PdfCanvas(strana), r)) {
                    c.setFont(font).setFontSize(7).setFontColor(SIVA_TEKST);
                    c.showTextAligned(lijevo, 15 * MM, 9 * MM, TextAlignment.LEFT);
                    c.showTextAligned("Strana " + i + " od " + ukupno, r.getWidth() - 15 * MM, 9 * MM,
                            TextAlignment.RIGHT);
                }
            }
        }
        return izlaz.toByteArray();
    }
}

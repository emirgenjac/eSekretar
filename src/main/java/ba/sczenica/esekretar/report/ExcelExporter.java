package ba.sczenica.esekretar.report;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.PageMargin;
import org.apache.poi.ss.usermodel.PrintSetup;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Pravi .xlsx (Apache POI) po formatu D-07 §8: ustanova u redovima 1-2, naslov u redu 4, podnaslov u 5,
 * zaglavlje kolona u redu 7, podaci od reda 8, pa "Ukupno", mjesto i datum i potpisi. Šifre (JMBG, ugovor)
 * su tekst ({@code @}), brojevi su brojevi, nema formula. Zamrznuto zaglavlje, filter i podešen ispis.
 */
public class ExcelExporter implements Exporter {

    /** Red zaglavlja kolona (0-based); u Excelu je to red 7. */
    static final int RED_ZAGLAVLJA = 6;
    private static final String FONT = "Arial";
    private static final byte[] SIVA_ZAGLAVLJE = {(byte) 0xE7, (byte) 0xE6, (byte) 0xE6};
    private static final byte[] SIVA_ISTAKNUT = {(byte) 0xF2, (byte) 0xF2, (byte) 0xF2};
    private static final byte[] SIVA_IVICA = {(byte) 0x80, (byte) 0x80, (byte) 0x80};

    @Override
    public void izvezi(TableData podaci, OutputStream izlaz) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            new Pisac(wb, podaci).pisi();
            wb.getProperties().getCoreProperties().setCreator("eSekretar");
            wb.getProperties().getCoreProperties().setTitle(podaci.naslovDokumenta());
            wb.write(izlaz);
        }
    }

    private static final class Pisac {
        private final XSSFWorkbook wb;
        private final TableData p;
        private final XSSFSheet sheet;
        private final int n;
        private final Map<String, CellStyle> cache = new HashMap<>();

        Pisac(XSSFWorkbook wb, TableData p) {
            this.wb = wb;
            this.p = p;
            this.sheet = wb.createSheet(p.nazivSheeta());
            this.n = p.kolone().size();
        }

        void pisi() {
            for (int i = 0; i < n; i++) {
                sheet.setColumnWidth(i, (int) Math.round(p.kolone().get(i).sirina() * 256));
            }
            zaglavljeUstanove();
            naslov();
            int zadnjiRed = tabela();
            kraj(zadnjiRed);
            ispis();
        }

        private void zaglavljeUstanove() {
            Row r1 = red(0);
            Row r2 = red(1);
            if (p.ustanova() != null) {
                tekst(r1, 0, p.ustanova(), stil("ustanova", 11, true, null, false));
            }
            if (p.adresaUstanove() != null) {
                tekst(r2, 0, p.adresaUstanove(), stil("adresa", 10, false, null, false));
            }
            CellStyle desno = stil("desno10", 10, false, HorizontalAlignment.RIGHT, false);
            CellStyle obicno = stil("obicno10", 10, false, null, false);
            if (p.sluzbeni()) {
                tekst(r1, n - 2, "Broj:", desno);
            }
            tekst(r2, n - 2, "Datum:", desno);
            tekst(r2, n - 1, Formatiranje.datum(p.datum()), obicno);
        }

        private void naslov() {
            Row r4 = red(3);
            tekst(r4, 0, p.naslov(), stil("naslov", 13, true, HorizontalAlignment.CENTER, false));
            sheet.addMergedRegion(new CellRangeAddress(3, 3, 0, n - 1));
            if (p.podnaslov() != null) {
                Row r5 = red(4);
                tekst(r5, 0, p.podnaslov(), stil("podnaslov", 10, false, HorizontalAlignment.CENTER, false));
                sheet.addMergedRegion(new CellRangeAddress(4, 4, 0, n - 1));
            }
        }

        /** Zaglavlje i podaci; vraća indeks posljednjeg reda tabele. */
        private int tabela() {
            Row zaglavlje = red(RED_ZAGLAVLJA);
            zaglavlje.setHeightInPoints(30);
            XSSFCellStyle sz = celijaStil(true, HorizontalAlignment.CENTER, "General", SIVA_ZAGLAVLJE);
            sz.setWrapText(true);
            for (int i = 0; i < n; i++) {
                tekst(zaglavlje, i, p.kolone().get(i).naslov(), sz);
            }
            int r = RED_ZAGLAVLJA;
            for (TableData.Red red : p.redovi()) {
                Row row = red(++r);
                for (int i = 0; i < n; i++) {
                    celija(row, i, p.kolone().get(i), red.celija(i), red.istaknut());
                }
            }
            sheet.createFreezePane(0, RED_ZAGLAVLJA + 1);
            sheet.setAutoFilter(new CellRangeAddress(RED_ZAGLAVLJA, Math.max(r, RED_ZAGLAVLJA), 0, n - 1));
            return r;
        }

        private void celija(Row row, int i, Kolona k, Object v, boolean istaknut) {
            Cell c = row.createCell(i);
            boolean decimalni = k.tip() == TipKolone.IZNOS
                    || (k.tip() == TipKolone.BROJ && (v instanceof BigDecimal || v instanceof Double));
            String format = switch (k.tip()) {
                case SIFRA -> "@";
                case BROJ -> decimalni ? "#,##0.00" : "0";
                case IZNOS -> "#,##0.00";
                case DATUM -> "dd.mm.yyyy.";
                case TEKST -> "General";
            };
            c.setCellStyle(podatakStil(k, format, istaknut));
            if (v == null) {
                return;
            }
            boolean brojcana = k.tip() == TipKolone.BROJ || k.tip() == TipKolone.IZNOS;
            if (brojcana && v instanceof Number broj) {
                c.setCellValue(broj instanceof BigDecimal b ? b.doubleValue() : broj.doubleValue());
            } else if (k.tip() == TipKolone.DATUM && v instanceof LocalDate d) {
                c.setCellValue(d);
            } else {
                c.setCellValue(Formatiranje.tekst(v, k.tip()));
            }
        }

        /** Ukupno, mjesto i datum, potpisi (D-07 §3, §8). */
        private void kraj(int zadnjiRed) {
            int r = zadnjiRed + 2;
            if (p.ukupno() != null) {
                tekst(red(r), 0, p.ukupno(), stil("ukupno", 10, true, null, false));
            }
            if (!p.sluzbeni()) {
                return;
            }
            CellStyle obicno = stil("obicno10", 10, false, null, false);
            tekst(red(r + 2), 0, p.mjestoIDatum(), obicno);
            int potpisi = r + 4;
            int lijevo = 1;
            int sredina = Math.max(lijevo + 1, n / 2 - 1);
            int desno = Math.max(sredina + 1, n - 3);
            Row rp = red(potpisi);
            tekst(rp, lijevo, "Sačinio/la:", obicno);
            tekst(rp, sredina, "M.P.", stil("centar10", 10, false, HorizontalAlignment.CENTER, false));
            tekst(rp, desno, "Direktor:", obicno);
            Row linija = red(potpisi + 2);
            CellStyle crta = stil("crta", 10, false, null, true);
            for (int i : new int[] {lijevo, lijevo + 1, desno, Math.min(desno + 1, n - 1)}) {
                linija.createCell(i).setCellStyle(crta);
            }
            CellStyle sitno = stil("sitno", 9, false, null, false);
            tekst(red(potpisi + 3), lijevo, "(sekretar)", sitno);
        }

        private void ispis() {
            PrintSetup ps = sheet.getPrintSetup();
            ps.setPaperSize(PrintSetup.A4_PAPERSIZE);
            ps.setLandscape(p.polozeno());
            sheet.setFitToPage(true);
            ps.setFitWidth((short) 1);
            ps.setFitHeight((short) 0);
            sheet.setRepeatingRows(new CellRangeAddress(RED_ZAGLAVLJA, RED_ZAGLAVLJA, -1, -1));
            sheet.getFooter().setLeft("&8 " + p.podnozje());
            sheet.getFooter().setRight("&8 Strana &P od &N");
            sheet.setMargin(PageMargin.LEFT, 0.47);
            sheet.setMargin(PageMargin.RIGHT, 0.47);
            sheet.setMargin(PageMargin.TOP, 0.47);
            sheet.setMargin(PageMargin.BOTTOM, 0.6);
            sheet.setHorizontallyCenter(true);
        }

        // --- pomoćno ---

        private Row red(int i) {
            Row r = sheet.getRow(i);
            return r != null ? r : sheet.createRow(i);
        }

        private static void tekst(Row r, int kolona, String tekst, CellStyle stil) {
            Cell c = r.createCell(kolona);
            c.setCellValue(tekst);
            c.setCellStyle(stil);
        }

        private XSSFFont font(double velicina, boolean bold) {
            XSSFFont f = wb.createFont();
            f.setFontName(FONT);
            f.setFontHeight(velicina);
            f.setBold(bold);
            return f;
        }

        private CellStyle stil(String kljuc, double velicina, boolean bold, HorizontalAlignment h, boolean crta) {
            return cache.computeIfAbsent(kljuc, k -> {
                XSSFCellStyle s = wb.createCellStyle();
                s.setFont(font(velicina, bold));
                if (h != null) {
                    s.setAlignment(h);
                }
                if (crta) {
                    s.setBorderBottom(BorderStyle.THIN);
                }
                return s;
            });
        }

        private CellStyle podatakStil(Kolona k, String format, boolean istaknut) {
            String kljuc = "pod|" + k.poravnanje() + "|" + format + "|" + istaknut + "|" + k.prelom();
            return cache.computeIfAbsent(kljuc, x -> {
                XSSFCellStyle s = celijaStil(istaknut, horizontalno(k.poravnanje()), format,
                        istaknut ? SIVA_ISTAKNUT : null);
                s.setWrapText(k.prelom());
                return s;
            });
        }

        private XSSFCellStyle celijaStil(boolean bold, HorizontalAlignment h, String format, byte[] pozadina) {
            XSSFCellStyle s = wb.createCellStyle();
            s.setFont(font(9, bold));
            s.setAlignment(h);
            s.setVerticalAlignment(VerticalAlignment.CENTER);
            s.setDataFormat(wb.createDataFormat().getFormat(format));
            XSSFColor siva = new XSSFColor(SIVA_IVICA, null);
            s.setBorderTop(BorderStyle.THIN);
            s.setBorderBottom(BorderStyle.THIN);
            s.setBorderLeft(BorderStyle.THIN);
            s.setBorderRight(BorderStyle.THIN);
            s.setTopBorderColor(siva);
            s.setBottomBorderColor(siva);
            s.setLeftBorderColor(siva);
            s.setRightBorderColor(siva);
            if (pozadina != null) {
                s.setFillForegroundColor(new XSSFColor(pozadina, null));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            return s;
        }

        private static HorizontalAlignment horizontalno(Poravnanje p) {
            return switch (p) {
                case LIJEVO -> HorizontalAlignment.LEFT;
                case CENTAR -> HorizontalAlignment.CENTER;
                case DESNO -> HorizontalAlignment.RIGHT;
            };
        }
    }
}

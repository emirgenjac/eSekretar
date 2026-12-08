package ba.sczenica.esekretar.excel;

import ba.sczenica.esekretar.model.Student;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/** Piše .xlsx u istom rasporedu kolona koji {@link ExcelCitaoc} čita. */
public final class ExcelPisac {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("d.M.uuuu.");

    private ExcelPisac() {
    }

    public static void zapisi(Path odrediste, List<ExcelRed> aktivni, List<ExcelRed> razduzeni) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            sheet(wb.createSheet(ExcelKolone.SHEET_AKTIVNI), aktivni);
            sheet(wb.createSheet(ExcelKolone.SHEET_RAZDUZENI), razduzeni);
            Path parent = odrediste.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (OutputStream out = Files.newOutputStream(odrediste)) {
                wb.write(out);
            }
        }
    }

    public static void greske(Path odrediste, List<ExcelRed> redovi) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("greske");
            Row zaglavlje = sheet.createRow(0);
            zaglavlje.createCell(0).setCellValue("Red");
            zaglavlje.createCell(1).setCellValue("Sheet");
            zaglavlje.createCell(2).setCellValue("Ime");
            zaglavlje.createCell(3).setCellValue("JMBG");
            zaglavlje.createCell(4).setCellValue("Greška");
            int r = 1;
            for (ExcelRed red : redovi) {
                if (red.ispravan()) {
                    continue;
                }
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(red.brojReda());
                row.createCell(1).setCellValue(red.razduzeniSheet() ? ExcelKolone.SHEET_RAZDUZENI : ExcelKolone.SHEET_AKTIVNI);
                row.createCell(2).setCellValue(Student.punoIme(red.prezime(), red.imeRoditelja(), red.ime()));
                row.createCell(3).setCellValue(red.jmbg() == null ? "" : red.jmbg());
                row.createCell(4).setCellValue(String.join("; ", red.greske()));
            }
            try (OutputStream out = Files.newOutputStream(odrediste)) {
                wb.write(out);
            }
        }
    }

    private static void sheet(Sheet sheet, List<ExcelRed> redovi) {
        Row zaglavlje = sheet.createRow(0);
        for (int i = 0; i < ExcelKolone.ZAGLAVLJE.length; i++) {
            zaglavlje.createCell(i).setCellValue(ExcelKolone.ZAGLAVLJE[i]);
        }
        int r = 1;
        for (ExcelRed red : redovi) {
            Row row = sheet.createRow(r);
            int c = 0;
            row.createCell(c++).setCellValue(r);
            row.createCell(c++).setCellValue(Student.punoIme(red.prezime(), red.imeRoditelja(), red.ime()));
            row.createCell(c++).setCellValue(String.join(", ", red.telefoniRoditelja()));
            tekst(row, c++, red.kanton());
            tekst(row, c++, red.opcina());
            tekst(row, c++, red.adresa());
            tekst(row, c++, red.spol());
            tekst(row, c++, red.email());
            tekst(row, c++, red.telefon());
            tekst(row, c++, red.brojUgovora());
            tekst(row, c++, red.fakultet());
            tekst(row, c++, red.godinaStudija());
            broj(row, c++, red.trajanjeStudija());
            broj(row, c++, red.godinaUpisa());
            tekst(row, c++, red.jmbg());
            tekst(row, c++, red.brojLicne());
            datum(row, c++, red.datumPrijave());
            tekst(row, c++, red.soba());
            datum(row, c++, red.datumZaduzenja());
            tekst(row, c++, red.brojKartice());
            row.createCell(c++).setCellValue(red.ljekarsko() ? "DA" : "");
            row.createCell(c++).setCellValue(red.fakultetsko() ? "DA" : "");
            for (int mjesec : ExcelKolone.MJESECI) {
                BigDecimal iznos = red.uplate().get(mjesec);
                if (iznos == null) {
                    c++;
                } else {
                    row.createCell(c++).setCellValue(iznos.toPlainString().replace('.', ','));
                }
            }
            r++;
        }
    }

    private static void tekst(Row row, int c, String v) {
        if (v != null) {
            row.createCell(c).setCellValue(v);
        }
    }

    private static void broj(Row row, int c, Integer v) {
        if (v != null) {
            row.createCell(c).setCellValue(v);
        }
    }

    private static void datum(Row row, int c, LocalDate v) {
        if (v != null) {
            row.createCell(c).setCellValue(v.format(DATUM));
        }
    }
}

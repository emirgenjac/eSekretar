package ba.sczenica.esekretar.excel;

import ba.sczenica.esekretar.service.ValidacijaException;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/** Čita .xlsx sa sheetovima aktivni i razduzeni (SRS §8.2). */
public final class ExcelCitaoc {

    private static final Pattern IME = Pattern.compile("^(.+?)(?:\\s+\\((.+)\\))?\\s+(\\S+)$");
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("d.M.uuuu[.]");
    private static final DataFormatter TEKST = new DataFormatter(Locale.forLanguageTag("bs"));

    private ExcelCitaoc() {
    }

    public static List<ExcelRed> procitaj(Path fajl) {
        try (InputStream in = Files.newInputStream(fajl); Workbook wb = new XSSFWorkbook(in)) {
            List<ExcelRed> redovi = new ArrayList<>();
            int nadjeni = 0;
            for (int i = 0; i < wb.getNumberOfSheets(); i++) {
                Sheet sheet = wb.getSheetAt(i);
                String ime = sheet.getSheetName().strip().toLowerCase(Locale.ROOT);
                if (!ime.equals(ExcelKolone.SHEET_AKTIVNI) && !ime.equals(ExcelKolone.SHEET_RAZDUZENI)) {
                    continue;
                }
                nadjeni++;
                redovi.addAll(sheet(sheet, ime.equals(ExcelKolone.SHEET_RAZDUZENI)));
            }
            if (nadjeni == 0) {
                throw new ValidacijaException("Fajl nema sheet „aktivni“ ni „razduzeni“.");
            }
            return redovi;
        } catch (IOException e) {
            throw new ValidacijaException("Excel se ne može pročitati: " + e.getMessage());
        }
    }

    private static List<ExcelRed> sheet(Sheet sheet, boolean razduzeni) {
        Row zaglavlje = sheet.getRow(0);
        if (zaglavlje == null) {
            throw new ValidacijaException("Sheet „" + sheet.getSheetName() + "“ nema zaglavlje.");
        }
        Map<String, Integer> kolone = new HashMap<>();
        for (Cell celija : zaglavlje) {
            String naziv = TEKST.formatCellValue(celija).strip();
            if (!naziv.isEmpty()) {
                kolone.put(naziv.toLowerCase(Locale.ROOT), celija.getColumnIndex());
            }
        }
        if (!kolone.containsKey(ExcelKolone.IME.toLowerCase(Locale.ROOT))) {
            throw new ValidacijaException("Sheet „" + sheet.getSheetName() + "“ nema kolonu „" + ExcelKolone.IME + "“.");
        }
        List<ExcelRed> redovi = new ArrayList<>();
        for (int r = 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null || prazan(row, kolone)) {
                continue;
            }
            redovi.add(red(row, kolone, razduzeni));
        }
        return redovi;
    }

    private static boolean prazan(Row row, Map<String, Integer> kolone) {
        Integer ime = kolone.get(ExcelKolone.IME.toLowerCase(Locale.ROOT));
        Integer jmbg = kolone.get(ExcelKolone.JMBG.toLowerCase(Locale.ROOT));
        return tekst(row, ime).isBlank() && tekst(row, jmbg).isBlank();
    }

    private static ExcelRed red(Row row, Map<String, Integer> kolone, boolean razduzeni) {
        ExcelRed red = new ExcelRed(row.getRowNum() + 1, razduzeni);
        ime(red, tekst(row, kolone, ExcelKolone.IME));
        red.telefoniRoditelja(telefoni(tekst(row, kolone, ExcelKolone.TELEFONI)));
        red.kanton(prazno(tekst(row, kolone, ExcelKolone.KANTON)));
        red.opcina(prazno(tekst(row, kolone, ExcelKolone.OPCINA)));
        red.adresa(prazno(tekst(row, kolone, ExcelKolone.ADRESA)));
        red.spol(prazno(tekst(row, kolone, ExcelKolone.SPOL)));
        red.email(prazno(tekst(row, kolone, ExcelKolone.EMAIL)));
        red.telefon(prazno(tekst(row, kolone, ExcelKolone.TELEFON)));
        red.brojUgovora(prazno(tekst(row, kolone, ExcelKolone.UGOVOR)));
        red.fakultet(prazno(tekst(row, kolone, ExcelKolone.FAKULTET)));
        red.godinaStudija(prazno(tekst(row, kolone, ExcelKolone.GODINA)));
        red.trajanjeStudija(broj(red, tekst(row, kolone, ExcelKolone.TRAJANJE), ExcelKolone.TRAJANJE));
        red.godinaUpisa(broj(red, tekst(row, kolone, ExcelKolone.UPIS), ExcelKolone.UPIS));
        red.jmbg(prazno(tekst(row, kolone, ExcelKolone.JMBG)));
        red.brojLicne(prazno(tekst(row, kolone, ExcelKolone.LICNA)));
        red.datumPrijave(datum(red, row, kolone, ExcelKolone.PRIJAVA));
        red.soba(prazno(tekst(row, kolone, ExcelKolone.SOBA)));
        red.datumZaduzenja(datum(red, row, kolone, ExcelKolone.ZADUZENJE));
        red.brojKartice(prazno(tekst(row, kolone, ExcelKolone.KARTICA)));
        red.ljekarsko(da(tekst(row, kolone, ExcelKolone.LJEKARSKO)));
        red.fakultetsko(da(tekst(row, kolone, ExcelKolone.FAKULTETSKO)));
        for (int mjesec : ExcelKolone.MJESECI) {
            BigDecimal iznos = iznos(red, tekst(row, kolone, Integer.toString(mjesec)), mjesec);
            if (iznos != null) {
                red.uplate().put(mjesec, iznos);
            }
        }
        return red;
    }

    public static void ime(ExcelRed red, String puno) {
        if (puno == null || puno.isBlank()) {
            red.greska("nema ime i prezime");
            return;
        }
        Matcher m = IME.matcher(puno.strip());
        if (!m.matches()) {
            red.greska("ime nije u obliku „Prezime (ime roditelja) Ime“");
            return;
        }
        red.prezime(m.group(1).strip());
        red.imeRoditelja(m.group(2) == null ? null : m.group(2).strip());
        red.ime(m.group(3).strip());
    }

    private static List<String> telefoni(String tekst) {
        if (tekst.isBlank()) {
            return List.of();
        }
        List<String> brojevi = new ArrayList<>();
        for (String dio : tekst.split("[,;]")) {
            if (!dio.isBlank()) {
                brojevi.add(dio.strip());
            }
        }
        return brojevi;
    }

    private static Integer broj(ExcelRed red, String tekst, String kolona) {
        if (tekst.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(tekst.replace(".", "").strip());
        } catch (NumberFormatException e) {
            red.greska(kolona + " nije broj");
            return null;
        }
    }

    private static LocalDate datum(ExcelRed red, Row row, Map<String, Integer> kolone, String naziv) {
        Integer indeks = kolone.get(naziv.toLowerCase(Locale.ROOT));
        if (indeks == null) {
            return null;
        }
        Cell celija = row.getCell(indeks);
        if (celija == null) {
            return null;
        }
        if (celija.getCellType() == org.apache.poi.ss.usermodel.CellType.NUMERIC && DateUtil.isCellDateFormatted(celija)) {
            return celija.getLocalDateTimeCellValue().toLocalDate();
        }
        String tekst = TEKST.formatCellValue(celija).strip();
        if (tekst.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(tekst, DATUM);
        } catch (DateTimeParseException e) {
            red.greska(naziv + " nije datum");
            return null;
        }
    }

    private static BigDecimal iznos(ExcelRed red, String tekst, int mjesec) {
        if (tekst.isBlank()) {
            return null;
        }
        String cisto = tekst.toLowerCase(Locale.ROOT).replace("km", "").replace(" ", "").strip();
        if (cisto.contains(",")) {
            cisto = cisto.replace(".", "").replace(',', '.');
        }
        if (cisto.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(cisto);
        } catch (NumberFormatException e) {
            red.greska("uplata za mjesec " + mjesec + " nije iznos");
            return null;
        }
    }

    private static boolean da(String tekst) {
        String s = tekst.strip().toLowerCase(Locale.ROOT);
        return s.equals("da") || s.equals("true") || s.equals("1");
    }

    private static String tekst(Row row, Map<String, Integer> kolone, String naziv) {
        return tekst(row, kolone.get(naziv.toLowerCase(Locale.ROOT)));
    }

    private static String tekst(Row row, Integer indeks) {
        if (indeks == null) {
            return "";
        }
        Cell celija = row.getCell(indeks);
        return celija == null ? "" : TEKST.formatCellValue(celija).strip();
    }

    private static String prazno(String tekst) {
        return tekst.isBlank() ? null : tekst;
    }
}

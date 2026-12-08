package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.ExcelPregledDao;
import ba.sczenica.esekretar.excel.ExcelCitaoc;
import ba.sczenica.esekretar.excel.ExcelRed;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class JdbcExcelPregledDao extends JdbcBaseDao<ExcelRed> implements ExcelPregledDao {

    private static final String SQL = """
            SELECT puno_ime, telefoni_roditelja, kanton_sifra, opcina, adresa, spol, email, telefon,
                   broj_ugovora, fakultet, godina_studija_ciklus, trajanje_studija, godina_upisa,
                   jmbg, broj_licne, datum_prijave, soba, datum_zaduzenja, datum_razduzenja,
                   broj_kartice, ljekarsko_uvjerenje, fakultetsko_uvjerenje,
                   uplata_10, uplata_11, uplata_12, uplata_01, uplata_02, uplata_03, uplata_04,
                   uplata_05, uplata_06, uplata_07
            FROM v_student_pregled
            WHERE akademska_godina_id = ? AND %s
            ORDER BY prezime, ime, prijava_id
            """;

    public JdbcExcelPregledDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected ExcelRed mapRow(ResultSet rs) throws SQLException {
        ExcelRed red = new ExcelRed(0, rs.getDate("datum_razduzenja") != null);
        ExcelCitaoc.ime(red, rs.getString("puno_ime"));
        String telefoni = rs.getString("telefoni_roditelja");
        red.telefoniRoditelja(telefoni == null || telefoni.isBlank() ? List.of() : List.of(telefoni.split(", ")));
        red.kanton(rs.getString("kanton_sifra"));
        red.opcina(rs.getString("opcina"));
        red.adresa(rs.getString("adresa"));
        red.spol(rs.getString("spol"));
        red.email(rs.getString("email"));
        red.telefon(rs.getString("telefon"));
        red.brojUgovora(rs.getString("broj_ugovora"));
        red.fakultet(rs.getString("fakultet"));
        red.godinaStudija(rs.getString("godina_studija_ciklus"));
        int trajanje = rs.getInt("trajanje_studija");
        red.trajanjeStudija(rs.wasNull() ? null : trajanje);
        int upis = rs.getInt("godina_upisa");
        red.godinaUpisa(rs.wasNull() ? null : upis);
        red.jmbg(rs.getString("jmbg"));
        red.brojLicne(rs.getString("broj_licne"));
        red.datumPrijave(rs.getObject("datum_prijave", java.time.LocalDate.class));
        red.soba(rs.getString("soba"));
        red.datumZaduzenja(rs.getObject("datum_zaduzenja", java.time.LocalDate.class));
        red.datumRazduzenja(rs.getObject("datum_razduzenja", java.time.LocalDate.class));
        red.brojKartice(rs.getString("broj_kartice"));
        red.ljekarsko(rs.getBoolean("ljekarsko_uvjerenje"));
        red.fakultetsko(rs.getBoolean("fakultetsko_uvjerenje"));
        uplata(red, rs, 10, "uplata_10");
        uplata(red, rs, 11, "uplata_11");
        uplata(red, rs, 12, "uplata_12");
        uplata(red, rs, 1, "uplata_01");
        uplata(red, rs, 2, "uplata_02");
        uplata(red, rs, 3, "uplata_03");
        uplata(red, rs, 4, "uplata_04");
        uplata(red, rs, 5, "uplata_05");
        uplata(red, rs, 6, "uplata_06");
        uplata(red, rs, 7, "uplata_07");
        return red;
    }

    private static void uplata(ExcelRed red, ResultSet rs, int mjesec, String kolona) throws SQLException {
        BigDecimal iznos = rs.getBigDecimal(kolona);
        if (iznos != null) {
            red.uplate().put(mjesec, iznos);
        }
    }

    @Override
    public List<ExcelRed> aktivni(long godinaId) {
        return query(SQL.formatted("datum_razduzenja IS NULL"), godinaId);
    }

    @Override
    public List<ExcelRed> razduzeni(long godinaId) {
        return query(SQL.formatted("datum_razduzenja IS NOT NULL"), godinaId);
    }
}

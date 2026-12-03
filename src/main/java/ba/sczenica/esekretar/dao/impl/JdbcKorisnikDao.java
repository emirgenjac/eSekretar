package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.KorisnikDao;
import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.model.Tema;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

public class JdbcKorisnikDao extends JdbcBaseDao<Korisnik> implements KorisnikDao {

    private static final String KOLONE = """
            id, email, prikazno_ime, lozinka_hash, aktivan, mora_promijeniti_lozinku,
            privremena_lozinka_do, neuspjesne_prijave, zakljucan_do, tema,
            posljednja_prijava, kreirano, izmijenjeno
            """;

    public JdbcKorisnikDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected Korisnik mapRow(ResultSet rs) throws SQLException {
        Korisnik k = new Korisnik();
        k.setId(rs.getLong("id"));
        k.setEmail(rs.getString("email"));
        k.setPrikaznoIme(rs.getString("prikazno_ime"));
        k.setLozinkaHash(rs.getString("lozinka_hash"));
        k.setAktivan(rs.getBoolean("aktivan"));
        k.setMoraPromijenitiLozinku(rs.getBoolean("mora_promijeniti_lozinku"));
        k.setPrivremenaLozinkaDo(rs.getObject("privremena_lozinka_do", LocalDateTime.class));
        k.setNeuspjesnePrijave(rs.getInt("neuspjesne_prijave"));
        k.setZakljucanDo(rs.getObject("zakljucan_do", LocalDateTime.class));
        k.setTema(Tema.izBaze(rs.getString("tema")));
        k.setPosljednjaPrijava(rs.getObject("posljednja_prijava", LocalDateTime.class));
        k.setKreirano(rs.getObject("kreirano", LocalDateTime.class));
        k.setIzmijenjeno(rs.getObject("izmijenjeno", LocalDateTime.class));
        return k;
    }

    @Override
    public Optional<Korisnik> findById(Long id) {
        return queryOne("SELECT " + KOLONE + " FROM korisnik WHERE id = ?", id);
    }

    @Override
    public Optional<Korisnik> findByEmail(String email) {
        return queryOne("SELECT " + KOLONE + " FROM korisnik WHERE email = ?", email);
    }

    @Override
    public void updatePrijava(Korisnik k) {
        update("""
                UPDATE korisnik
                SET lozinka_hash = ?, mora_promijeniti_lozinku = ?, privremena_lozinka_do = ?,
                    neuspjesne_prijave = ?, zakljucan_do = ?, posljednja_prijava = ?
                WHERE id = ?
                """,
                k.getLozinkaHash(), k.isMoraPromijenitiLozinku(), k.getPrivremenaLozinkaDo(),
                k.getNeuspjesnePrijave(), k.getZakljucanDo(), k.getPosljednjaPrijava(), k.getId());
    }
}

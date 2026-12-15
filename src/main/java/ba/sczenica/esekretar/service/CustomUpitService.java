package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.CustomUpitDao;
import ba.sczenica.esekretar.dao.UpitSablonDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.UpitSablon;
import ba.sczenica.esekretar.query.DefinicijaUpita;
import ba.sczenica.esekretar.query.KolonaUpita;
import ba.sczenica.esekretar.query.QueryBuilder;
import ba.sczenica.esekretar.query.RezultatUpita;
import ba.sczenica.esekretar.query.UpitJson;
import ba.sczenica.esekretar.query.UpitSql;
import ba.sczenica.esekretar.report.TableData;
import ba.sczenica.esekretar.util.TransactionManager;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/** Pokretanje custom upita, šabloni i priprema izvoza (FR-16, ESK-25). */
public class CustomUpitService {

    private static final int MAX_NAZIV = 150;

    private final CustomUpitDao upitDao;
    private final UpitSablonDao sablonDao;
    private final TransactionManager tx;
    private final Supplier<Long> korisnikId;
    private final Audit audit;

    public CustomUpitService(CustomUpitDao upitDao, UpitSablonDao sablonDao, TransactionManager tx,
                             Supplier<Long> korisnikId, Audit audit) {
        this.upitDao = Objects.requireNonNull(upitDao, "upitDao");
        this.sablonDao = Objects.requireNonNull(sablonDao, "sablonDao");
        this.tx = Objects.requireNonNull(tx, "tx");
        this.korisnikId = Objects.requireNonNull(korisnikId, "korisnikId");
        this.audit = Objects.requireNonNull(audit, "audit");
    }

    public RezultatUpita pokreni(DefinicijaUpita definicija, long akademskaGodinaId) {
        UpitSql sql = QueryBuilder.sastavi(definicija, akademskaGodinaId);
        return new RezultatUpita(definicija.kolone(), upitDao.izvrsi(sql, definicija.kolone()));
    }

    public List<UpitSablon> sabloni() {
        return sablonDao.lista();
    }

    public DefinicijaUpita ucitaj(long id) {
        UpitSablon sablon = sablonDao.nadji(id)
                .orElseThrow(() -> new ValidacijaException("Šablon nije pronađen."));
        return UpitJson.procitaj(sablon.definicija());
    }

    /** Isti naziv mijenja postojeći šablon. Definicija se provjeri prije upisa. */
    public UpitSablon sacuvaj(String naziv, DefinicijaUpita definicija) {
        String ime = naziv(naziv);
        String json = UpitJson.zapisi(definicija);
        return tx.inTransaction(() -> {
            UpitSablon postojeci = sablonDao.nadjiPoNazivu(ime).orElse(null);
            if (postojeci != null) {
                sablonDao.azuriraj(postojeci.id(), json);
                audit.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.UPIT_SABLON, postojeci.id(), "Šablon " + ime);
                return sablonDao.nadji(postojeci.id()).orElseThrow();
            }
            long id = sablonDao.ubaci(ime, json, korisnikId.get());
            audit.zabiljezi(AkcijaAudita.DODAVANJE, PodrucjeAudita.UPIT_SABLON, id, "Šablon " + ime);
            return sablonDao.nadji(id).orElseThrow();
        });
    }

    public void obrisi(long id) {
        tx.inTransaction(() -> {
            UpitSablon sablon = sablonDao.nadji(id)
                    .orElseThrow(() -> new ValidacijaException("Šablon nije pronađen."));
            sablonDao.obrisi(id);
            audit.zabiljezi(AkcijaAudita.BRISANJE, PodrucjeAudita.UPIT_SABLON, id, "Šablon " + sablon.naziv());
        });
    }

    public TableData zaIzvoz(RezultatUpita rezultat, String ustanova, String adresa, String godina) {
        if (rezultat == null || rezultat.redovi().isEmpty() && rezultat.kolone().isEmpty()) {
            throw new ValidacijaException("Prvo pokrenite upit.");
        }
        if (rezultat.kolone().size() < 2) {
            throw new ValidacijaException("Za izvoz izaberite bar dvije kolone.");
        }
        LocalDate danas = LocalDate.now();
        TableData.Builder tabela = TableData.builder("Custom upit")
                .podnaslov(godina)
                .ustanova(ustanova, adresa)
                .datum(danas)
                .polozeno(true)
                .dijeliKolone()
                .nazivSheeta("Custom upit")
                .nazivFajla("Custom_upit_" + danas)
                .ukupno("Ukupno redova: " + rezultat.redovi().size());
        for (KolonaUpita kolona : rezultat.kolone()) {
            tabela.kolona(kolona.kolonaIzvjestaja());
        }
        for (List<Object> red : rezultat.redovi()) {
            List<Object> celije = new ArrayList<>();
            for (int i = 0; i < rezultat.kolone().size(); i++) {
                Object vrijednost = i < red.size() ? red.get(i) : null;
                celije.add(rezultat.kolone().get(i).celija(vrijednost));
            }
            tabela.red(celije);
        }
        return tabela.build();
    }

    private static String naziv(String naziv) {
        String ime = naziv == null ? "" : naziv.strip();
        if (ime.isEmpty()) {
            throw new ValidacijaException("Unesite naziv šablona.");
        }
        if (ime.length() > MAX_NAZIV) {
            throw new ValidacijaException("Naziv šablona je predugačak.");
        }
        return ime;
    }
}

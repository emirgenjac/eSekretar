package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.NotifikacijaDao;
import ba.sczenica.esekretar.model.Notifikacija;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Zvonce (FR-18). Isti tip se ne duplira dok je stara obavijest nepročitana.
 * Slušaoci dobiju novu obavijest, ili {@code null} kad se samo promijeni broj.
 */
public class NotifikacijaService implements NotifikacijaObjava {

    static final int LIMIT_LISTE = 30;

    private final NotifikacijaDao notifikacijaDao;
    private final List<Consumer<Notifikacija>> slusaci = new CopyOnWriteArrayList<>();

    public NotifikacijaService(NotifikacijaDao notifikacijaDao) {
        this.notifikacijaDao = Objects.requireNonNull(notifikacijaDao, "notifikacijaDao");
    }

    public void dodajSlusaca(Consumer<Notifikacija> slusac) {
        slusaci.add(Objects.requireNonNull(slusac, "slusac"));
    }

    /** Glavni prozor ima jednog slušaoca; nova prijava zamijeni starog. */
    public void postaviSlusaca(Consumer<Notifikacija> slusac) {
        slusaci.clear();
        dodajSlusaca(slusac);
    }

    public List<Notifikacija> lista() {
        return notifikacijaDao.lista(LIMIT_LISTE);
    }

    public int brojNeprocitanih() {
        return notifikacijaDao.brojNeprocitanih();
    }

    public void oznaciProcitano(Long id) {
        notifikacijaDao.oznaciProcitano(id);
        javi(null);
    }

    /** Trajno uklanja jednu obavijest iz zvonceta. Ne šalje toast. */
    public void obrisi(Long id) {
        notifikacijaDao.obrisi(id);
        javi(null);
    }

    @Override
    public void objavi(String kljuc, String naslov, String poruka) {
        Objects.requireNonNull(kljuc, "kljuc");
        Objects.requireNonNull(naslov, "naslov");
        Notifikacija postojeca = notifikacijaDao.aktivnaPoTipu(kljuc).orElse(null);
        if (postojeca != null) {
            postojeca.setNaslov(naslov);
            postojeca.setPoruka(poruka);
            notifikacijaDao.izmijeniTekst(postojeca.getId(), naslov, poruka);
            javi(postojeca);
            return;
        }
        Notifikacija nova = new Notifikacija();
        nova.setTip(kljuc);
        nova.setNaslov(naslov);
        nova.setPoruka(poruka);
        notifikacijaDao.insert(nova);
        javi(nova);
    }

    @Override
    public void ukloni(String kljuc) {
        notifikacijaDao.oznaciProcitanePoTipu(kljuc);
        javi(null);
    }

    private void javi(Notifikacija notifikacija) {
        for (Consumer<Notifikacija> slusac : slusaci) {
            slusac.accept(notifikacija);
        }
    }
}

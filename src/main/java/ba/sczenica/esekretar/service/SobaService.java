package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.SobaDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.SobaFilter;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.SobeSazetak;
import ba.sczenica.esekretar.model.StanarSobe;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.util.TransactionManager;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Sobe: CRUD i popunjenost (FR-07, FR-08).
 *
 * <p>Pravila:
 * <ul>
 *   <li>broj je obavezan i jedinstven, kapacitet 1–10, sprat -1–20 (CHECK u bazi);</li>
 *   <li>kapacitet se ne smije smanjiti ispod broja trenutnih stanara;</li>
 *   <li>tip (M/Ž) se ne mijenja dok u sobi ima stanara;</li>
 *   <li>zauzeta soba ne može postati NEAKTIVNA ni RENOVIRANJE;</li>
 *   <li>brisanje samo ako soba nikad nije imala smještaj, inače se stavlja van upotrebe.</li>
 * </ul>
 * Zauzeto = aktivna zaduženja (datum_razduzenja IS NULL), bez obzira na akademsku godinu.
 */
public class SobaService {

    public static final int MIN_KAPACITET = 1;
    public static final int MAX_KAPACITET = 10;
    public static final int MIN_SPRAT = -1;
    public static final int MAX_SPRAT = 20;
    private static final int MAX_BROJ = 10;
    private static final int MAX_NAPOMENA = 500;

    private final SobaDao sobaDao;
    private final TransactionManager tx;
    private final Audit audit;

    public SobaService(SobaDao sobaDao, TransactionManager tx) {
        this(sobaDao, tx, Audit.NISTA);
    }

    public SobaService(SobaDao sobaDao, TransactionManager tx, Audit audit) {
        this.sobaDao = sobaDao;
        this.tx = tx;
        this.audit = Objects.requireNonNull(audit);
    }

    public Long kreiraj(Soba s) {
        Soba nova = normalizuj(s);
        validiraj(nova);
        return tx.inTransaction(() -> {
            provjeriJedinstvenBroj(nova.getBroj(), null);
            Long id = sobaDao.insert(nova);
            audit.zabiljezi(AkcijaAudita.DODAVANJE, PodrucjeAudita.SOBA, id, "Dodana soba " + nova.getBroj()
                    + " (" + nova.getTip() + ", " + nova.getKapacitet() + " mjesta, sprat " + nova.getSprat() + ")");
            return id;
        });
    }

    public void izmijeni(Soba s) {
        if (s.getId() == null) {
            throw new IllegalArgumentException("Soba nema id.");
        }
        Soba izmjena = normalizuj(s);
        validiraj(izmjena);
        tx.inTransaction(() -> {
            Soba stara = sobaDao.zakljucajZaIzmjenu(izmjena.getId());
            provjeriJedinstvenBroj(izmjena.getBroj(), izmjena.getId());
            int stanara = sobaDao.findPopunjenost(izmjena.getId()).map(PopunjenostSobe::zauzeto).orElse(0);
            if (stanara > 0) {
                if (izmjena.getKapacitet() < stanara) {
                    throw new PoslovnoPraviloException("Soba " + stara.getBroj() + " ima " + stanara
                            + " stanara. Kapacitet ne može biti manji od " + stanara + ".");
                }
                if (izmjena.getTip() != stara.getTip()) {
                    throw new PoslovnoPraviloException("Tip sobe se ne može mijenjati dok u sobi ima stanara.");
                }
                if (!izmjena.getStatus().uUpotrebi()) {
                    throw new PoslovnoPraviloException("Soba " + stara.getBroj() + " ima stanare. Prije stavljanja "
                            + "van upotrebe treba ih razdužiti ili premjestiti.");
                }
            }
            sobaDao.update(izmjena);
            audit.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.SOBA, izmjena.getId(), new Izmjene()
                    .polje("broj", stara.getBroj(), izmjena.getBroj())
                    .polje("sprat", stara.getSprat(), izmjena.getSprat())
                    .polje("kapacitet", stara.getKapacitet(), izmjena.getKapacitet())
                    .polje("tip", stara.getTip(), izmjena.getTip())
                    .polje("status", stara.getStatus(), izmjena.getStatus())
                    .tekst("napomena", stara.getNapomena(), izmjena.getNapomena())
                    .opis("Izmijenjena soba " + izmjena.getBroj()));
        });
    }

    /**
     * Briše sobu koja nikad nije imala smještaj. Sobu sa historijom treba staviti van upotrebe
     * ({@link StatusSobe#NEAKTIVNA}) kroz {@link #izmijeni(Soba)}.
     */
    public void obrisi(Long sobaId) {
        tx.inTransaction(() -> {
            Soba s = sobaDao.zakljucajZaIzmjenu(sobaId);
            if (sobaDao.imaSmjestaj(sobaId)) {
                throw new PoslovnoPraviloException("Soba " + s.getBroj() + " ima historiju smještaja i ne može se "
                        + "obrisati. Umjesto toga postavite status \"van upotrebe\".");
            }
            sobaDao.delete(sobaId);
            audit.zabiljezi(AkcijaAudita.BRISANJE, PodrucjeAudita.SOBA, sobaId, "Obrisana soba " + s.getBroj());
        });
    }

    public Optional<Soba> getSoba(Long sobaId) {
        return sobaDao.findById(sobaId);
    }

    public boolean mozeSeObrisati(Long sobaId) {
        return !sobaDao.imaSmjestaj(sobaId);
    }

    public List<PopunjenostSobe> getPopunjenost() {
        return sobaDao.findPopunjenost();
    }

    public List<PopunjenostSobe> getPopunjenost(SobaFilter filter) {
        return sobaDao.findPopunjenost().stream().filter(filter::odgovara).toList();
    }

    public Optional<PopunjenostSobe> getPopunjenost(Long sobaId) {
        return sobaDao.findPopunjenost(sobaId);
    }

    /** Aktivne sobe datog tipa sa bar jednim slobodnim mjestom. Tip je stara kolona, zaduženje je ne koristi. */
    public List<PopunjenostSobe> getSlobodneSobe(TipSobe tip) {
        return getPopunjenost(new SobaFilter(null, Objects.requireNonNull(tip), true));
    }

    /** Sobe u upotrebi sa slobodnim mjestom koje student datog spola smije dijeliti. */
    public List<PopunjenostSobe> getSlobodneSobe(Spol spol) {
        Objects.requireNonNull(spol, "spol");
        return getPopunjenost().stream()
                .filter(PopunjenostSobe::imaSlobodnih)
                .filter(p -> p.prima(spol))
                .toList();
    }

    /** Sažetak: mjesta i zauzeto računaju samo sobe u upotrebi. */
    public SobeSazetak getSazetak(List<PopunjenostSobe> sobe) {
        int mjesta = 0;
        int zauzeto = 0;
        int slobodnoM = 0;
        int slobodnoZ = 0;
        for (PopunjenostSobe p : sobe) {
            if (!p.uUpotrebi()) {
                continue;
            }
            mjesta += p.soba().getKapacitet();
            zauzeto += Math.min(p.zauzeto(), p.soba().getKapacitet());
            if (p.spolStanara() == null || p.spolStanara() == Spol.M) {
                slobodnoM += p.slobodno();
            }
            if (p.spolStanara() == null || p.spolStanara() == Spol.Z) {
                slobodnoZ += p.slobodno();
            }
        }
        return new SobeSazetak(mjesta, zauzeto, slobodnoM, slobodnoZ);
    }

    public List<StanarSobe> getStanari(Long sobaId) {
        return sobaDao.findStanari(sobaId);
    }

    public List<StanarSobe> getHistorija(Long sobaId) {
        return sobaDao.findHistorija(sobaId);
    }

    /** Spratovi koji postoje u bazi, rastuće (za filter i grupe na pregledu). */
    public List<Integer> getSpratovi() {
        return sobaDao.findPopunjenost().stream().map(p -> p.soba().getSprat()).distinct().sorted().toList();
    }

    private static Soba normalizuj(Soba s) {
        Soba n = s.kopija();
        n.setBroj(s.getBroj() == null ? null : s.getBroj().strip());
        String napomena = s.getNapomena() == null ? null : s.getNapomena().strip();
        n.setNapomena(napomena == null || napomena.isEmpty() ? null : napomena);
        if (n.getStatus() == null) {
            n.setStatus(StatusSobe.AKTIVNA);
        }
        return n;
    }

    private static void validiraj(Soba s) {
        if (s.getBroj() == null || s.getBroj().isEmpty()) {
            throw new ValidacijaException("Broj sobe je obavezan.");
        }
        if (s.getBroj().length() > MAX_BROJ) {
            throw new ValidacijaException("Broj sobe može imati najviše " + MAX_BROJ + " znakova.");
        }
        if (s.getKapacitet() < MIN_KAPACITET || s.getKapacitet() > MAX_KAPACITET) {
            throw new ValidacijaException("Kapacitet mora biti od " + MIN_KAPACITET + " do " + MAX_KAPACITET + ".");
        }
        if (s.getSprat() < MIN_SPRAT || s.getSprat() > MAX_SPRAT) {
            throw new ValidacijaException("Sprat mora biti od " + MIN_SPRAT + " do " + MAX_SPRAT + ".");
        }
        if (s.getTip() == null) {
            throw new ValidacijaException("Tip sobe (muška/ženska) je obavezan.");
        }
        if (s.getNapomena() != null && s.getNapomena().length() > MAX_NAPOMENA) {
            throw new ValidacijaException("Napomena može imati najviše " + MAX_NAPOMENA + " znakova.");
        }
    }

    private void provjeriJedinstvenBroj(String broj, Long osimId) {
        sobaDao.findByBroj(broj)
                .filter(postojeca -> !postojeca.getId().equals(osimId))
                .ifPresent(postojeca -> {
                    throw new ValidacijaException("Soba s brojem " + broj + " već postoji.");
                });
    }
}

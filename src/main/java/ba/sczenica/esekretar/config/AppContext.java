package ba.sczenica.esekretar.config;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.CijenaSmjestajaDao;
import ba.sczenica.esekretar.dao.SmjestajDao;
import ba.sczenica.esekretar.dao.SobaDao;
import ba.sczenica.esekretar.dao.impl.BackupZapisDaoImpl;
import ba.sczenica.esekretar.dao.impl.JdbcAkademskaGodinaDao;
import ba.sczenica.esekretar.dao.impl.JdbcAuditDao;
import ba.sczenica.esekretar.dao.impl.JdbcCijenaSmjestajaDao;
import ba.sczenica.esekretar.dao.impl.JdbcExcelPregledDao;
import ba.sczenica.esekretar.dao.impl.JdbcCustomUpitDao;
import ba.sczenica.esekretar.dao.impl.JdbcUpitSablonDao;
import ba.sczenica.esekretar.dao.impl.JdbcFotografijaDao;
import ba.sczenica.esekretar.dao.impl.JdbcIzvjestajDao;
import ba.sczenica.esekretar.dao.impl.JdbcKorisnikDao;
import ba.sczenica.esekretar.dao.impl.JdbcListaCekanjaDao;
import ba.sczenica.esekretar.dao.impl.JdbcPrenosDao;
import ba.sczenica.esekretar.dao.impl.JdbcNotifikacijaDao;
import ba.sczenica.esekretar.dao.impl.JdbcPostavkeDao;
import ba.sczenica.esekretar.dao.impl.JdbcPrijavaDao;
import ba.sczenica.esekretar.dao.impl.JdbcPrijavaStatusHistorijaDao;
import ba.sczenica.esekretar.dao.impl.JdbcSifarnikDao;
import ba.sczenica.esekretar.dao.impl.JdbcSmjestajDao;
import ba.sczenica.esekretar.dao.impl.JdbcSobaDao;
import ba.sczenica.esekretar.dao.impl.JdbcStudentDao;
import ba.sczenica.esekretar.dao.impl.JdbcStudentPregledDao;
import ba.sczenica.esekretar.dao.impl.JdbcUplataDao;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.AuditService;
import ba.sczenica.esekretar.service.AuthService;
import ba.sczenica.esekretar.service.AutomatskiBackup;
import ba.sczenica.esekretar.service.BackupNotifikacijaPravilo;
import ba.sczenica.esekretar.service.BackupService;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.CustomUpitService;
import ba.sczenica.esekretar.service.DashboardService;
import ba.sczenica.esekretar.service.ExcelUvozService;
import ba.sczenica.esekretar.service.KarticaStudentaService;
import ba.sczenica.esekretar.service.IzvjestajService;
import ba.sczenica.esekretar.service.KorisnikService;
import ba.sczenica.esekretar.service.ListaCekanjaService;
import ba.sczenica.esekretar.service.PrenosService;
import ba.sczenica.esekretar.service.NotifikacijaPravilaStudenata;
import ba.sczenica.esekretar.service.NotifikacijaService;
import ba.sczenica.esekretar.service.PodaciKonekcije;
import ba.sczenica.esekretar.service.PostavkeService;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.Session;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.SobaService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.service.UplataService;
import ba.sczenica.esekretar.util.PasswordUtil;
import ba.sczenica.esekretar.util.SistemskiProcessRunner;
import ba.sczenica.esekretar.ui.SceneNavigator;
import ba.sczenica.esekretar.util.TransactionManager;
import javafx.util.Callback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.time.Clock;
import java.util.Objects;

/**
 * Ručni DI kontejner + FXML controller factory.
 * Kontroleri mogu imati konstruktor {@code (AppContext)} ili bez argumenata.
 * DAO-e i servise pravi lijeno i daje ih kontrolerima (UML D-03).
 */
public final class AppContext implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AppContext.class);

    private final AppConfig config;
    private final Database database;
    private final TransactionManager transactionManager;
    private SceneNavigator navigator;

    private AkademskaGodinaDao akademskaGodinaDao;
    private CijenaSmjestajaDao cijenaSmjestajaDao;
    private CijenaService cijenaService;
    private AkademskaGodinaService akademskaGodinaService;
    private StudentService studentService;
    private PrijavaService prijavaService;
    private SobaDao sobaDao;
    private SobaService sobaService;
    private SmjestajService smjestajService;
    private ListaCekanjaService listaCekanjaService;
    private PrenosService prenosService;
    private DashboardService dashboardService;
    private KarticaStudentaService karticaStudentaService;
    private NotifikacijaPravilaStudenata notifikacijaPravilaStudenata;
    private UplataService uplataService;
    private BackupService backupService;
    private AutomatskiBackup automatskiBackup;
    private IzvjestajService izvjestajService;
    private CustomUpitService customUpitService;
    private ExcelUvozService excelUvozService;
    private final Session session = new Session();
    private AuthService authService;
    private KorisnikService korisnikService;
    private PostavkeService postavkeService;
    private NotifikacijaService notifikacijaService;
    private AuditService auditService;

    public AppContext(AppConfig config, Database database) {
        this.config = Objects.requireNonNull(config, "config");
        this.database = Objects.requireNonNull(database, "database");
        this.transactionManager = new TransactionManager(database.dataSource());
    }

    public TransactionManager transactionManager() {
        return transactionManager;
    }

    // --- N-01 akademske godine i cijena ---

    public synchronized AkademskaGodinaDao akademskaGodinaDao() {
        if (akademskaGodinaDao == null) {
            akademskaGodinaDao = new JdbcAkademskaGodinaDao(transactionManager);
        }
        return akademskaGodinaDao;
    }

    public synchronized CijenaSmjestajaDao cijenaSmjestajaDao() {
        if (cijenaSmjestajaDao == null) {
            cijenaSmjestajaDao = new JdbcCijenaSmjestajaDao(transactionManager);
        }
        return cijenaSmjestajaDao;
    }

    public synchronized CijenaService cijenaService() {
        if (cijenaService == null) {
            cijenaService = new CijenaService(cijenaSmjestajaDao(), akademskaGodinaDao(), this::trenutniKorisnikId,
                    Clock.systemDefaultZone(), auditService());
        }
        return cijenaService;
    }

    public synchronized AkademskaGodinaService akademskaGodinaService() {
        if (akademskaGodinaService == null) {
            akademskaGodinaService = new AkademskaGodinaService(
                    akademskaGodinaDao(), cijenaSmjestajaDao(), cijenaService(), transactionManager,
                    Clock.systemDefaultZone(), auditService());
        }
        return akademskaGodinaService;
    }

    // --- M-01 studenti i prijave ---

    public synchronized StudentService studentService() {
        if (studentService == null) {
            studentService = new StudentService(new JdbcStudentDao(transactionManager),
                    new JdbcStudentPregledDao(transactionManager), new JdbcFotografijaDao(transactionManager),
                    new JdbcSifarnikDao(transactionManager), transactionManager, auditService());
        }
        return studentService;
    }

    public synchronized PrijavaService prijavaService() {
        if (prijavaService == null) {
            prijavaService = new PrijavaService(new JdbcPrijavaDao(transactionManager),
                    new JdbcPrijavaStatusHistorijaDao(transactionManager), transactionManager,
                    this::trenutniKorisnikId, auditService());
        }
        return prijavaService;
    }

    // --- N-02 sobe ---

    public synchronized SobaDao sobaDao() {
        if (sobaDao == null) {
            sobaDao = new JdbcSobaDao(transactionManager);
        }
        return sobaDao;
    }

    public synchronized SobaService sobaService() {
        if (sobaService == null) {
            sobaService = new SobaService(sobaDao(), transactionManager, auditService());
        }
        return sobaService;
    }

    // --- N-03 smještaj ---

    public synchronized SmjestajService smjestajService() {
        if (smjestajService == null) {
            SmjestajDao smjestajDao = new JdbcSmjestajDao(transactionManager);
            smjestajService = new SmjestajService(smjestajDao, sobaDao(), akademskaGodinaDao(), prijavaService(),
                    transactionManager, this::trenutniKorisnikId, auditService());
        }
        return smjestajService;
    }

    // --- M-03 lista čekanja ---

    public synchronized ListaCekanjaService listaCekanjaService() {
        if (listaCekanjaService == null) {
            listaCekanjaService = new ListaCekanjaService(new JdbcListaCekanjaDao(transactionManager),
                    prijavaService(), smjestajService(), sobaService(), transactionManager);
        }
        return listaCekanjaService;
    }

    // --- M-04 prenos u novu AG ---

    public synchronized PrenosService prenosService() {
        if (prenosService == null) {
            prenosService = new PrenosService(new JdbcPrenosDao(transactionManager), akademskaGodinaDao(),
                    prijavaService(), uplataService(), transactionManager);
        }
        return prenosService;
    }

    // --- M-05 dashboard i NOT pravila za studente ---

    public synchronized DashboardService dashboardService() {
        if (dashboardService == null) {
            dashboardService = new DashboardService(akademskaGodinaDao(), sobaService(), listaCekanjaService(),
                    uplataService(), studentService(), Clock.systemDefaultZone());
        }
        return dashboardService;
    }

    public synchronized KarticaStudentaService karticaStudentaService() {
        if (karticaStudentaService == null) {
            karticaStudentaService = new KarticaStudentaService(studentService(), prijavaService(), smjestajService(),
                    sobaService(), uplataService(), akademskaGodinaDao(), postavkeService(),
                    Clock.systemDefaultZone());
        }
        return karticaStudentaService;
    }

    /** Lista čekanja + slobodna mjesta, istek boravka, bez fotografije i uvjerenja (FR-18). */
    public synchronized NotifikacijaPravilaStudenata notifikacijaPravilaStudenata() {
        if (notifikacijaPravilaStudenata == null) {
            notifikacijaPravilaStudenata = new NotifikacijaPravilaStudenata(akademskaGodinaDao(),
                    listaCekanjaService(), studentService(), notifikacijaService(), Clock.systemDefaultZone());
        }
        return notifikacijaPravilaStudenata;
    }

    // --- N-04 uplate ---

    public synchronized UplataService uplataService() {
        if (uplataService == null) {
            uplataService = new UplataService(new JdbcUplataDao(transactionManager), akademskaGodinaDao(),
                    cijenaService(), prijavaService(), transactionManager, this::trenutniKorisnikId,
                    notifikacijaService(), Clock.systemDefaultZone(), auditService());
        }
        return uplataService;
    }

    // --- N-05 izvještaji ---

    public synchronized IzvjestajService izvjestajService() {
        if (izvjestajService == null) {
            izvjestajService = new IzvjestajService(new JdbcIzvjestajDao(transactionManager), akademskaGodinaDao(),
                    sobaService(), uplataService(), postavkeService(), Clock.systemDefaultZone());
        }
        return izvjestajService;
    }

    // --- E-05 custom upiti ---

    public synchronized CustomUpitService customUpitService() {
        if (customUpitService == null) {
            customUpitService = new CustomUpitService(new JdbcCustomUpitDao(transactionManager),
                    new JdbcUpitSablonDao(transactionManager), transactionManager, this::trenutniKorisnikId,
                    auditService());
        }
        return customUpitService;
    }

    // --- E-06 uvoz Excela i Pregled kao Excel ---

    public synchronized ExcelUvozService excelUvozService() {
        if (excelUvozService == null) {
            excelUvozService = new ExcelUvozService(studentService(), prijavaService(), smjestajService(),
                    uplataService(), sobaDao(), new JdbcExcelPregledDao(transactionManager),
                    akademskaGodinaService(), transactionManager, notifikacijaService());
        }
        return excelUvozService;
    }

    // --- N-06 backup (ekran u glavnom meniju) ---

    public synchronized BackupService backupService() {
        if (backupService == null) {
            backupService = new BackupService(postavkeService(),
                    PodaciKonekcije.izJdbcUrl(config.dbUrl(), config.dbUser(), config.dbPassword()),
                    new SistemskiProcessRunner(), new BackupZapisDaoImpl(database.dataSource()),
                    this::trenutniKorisnikId, Clock.systemDefaultZone(), auditService());
        }
        return backupService;
    }

    /** Provjera starosti backupa i automatski backup po intervalu iz Postavki (FR-19). Pokreće ga Main. */
    public synchronized AutomatskiBackup automatskiBackup() {
        if (automatskiBackup == null) {
            Clock sat = Clock.systemDefaultZone();
            automatskiBackup = new AutomatskiBackup(backupService(), postavkeService(),
                    new BackupNotifikacijaPravilo(backupService(), postavkeService(), notifikacijaService(), sat),
                    notifikacijaService(), sat);
        }
        return automatskiBackup;
    }

    public Session session() {
        return session;
    }

    public synchronized PostavkeService postavkeService() {
        if (postavkeService == null) {
            postavkeService = new PostavkeService(new JdbcPostavkeDao(transactionManager),
                    new JdbcKorisnikDao(transactionManager), session, auditService());
        }
        return postavkeService;
    }

    public synchronized NotifikacijaService notifikacijaService() {
        if (notifikacijaService == null) {
            notifikacijaService = new NotifikacijaService(new JdbcNotifikacijaDao(transactionManager));
        }
        return notifikacijaService;
    }

    public synchronized KorisnikService korisnikService() {
        if (korisnikService == null) {
            korisnikService = new KorisnikService(new JdbcKorisnikDao(transactionManager), new PasswordUtil(), session,
                    auditService(), transactionManager);
        }
        return korisnikService;
    }

    public synchronized AuthService authService() {
        if (authService == null) {
            authService = new AuthService(new JdbcKorisnikDao(transactionManager), akademskaGodinaDao(),
                    new PasswordUtil(), session, Clock.systemDefaultZone(), auditService());
        }
        return authService;
    }

    // --- Z-03 historija promjena (audit log) ---

    public synchronized AuditService auditService() {
        if (auditService == null) {
            auditService = new AuditService(new JdbcAuditDao(transactionManager), this::trenutniKorisnikId);
        }
        return auditService;
    }

    /** Id prijavljenog korisnika. Dok je prijava isključena, sesija je prazna i ovo je null. */
    private Long trenutniKorisnikId() {
        return session.korisnikId();
    }

    public AppConfig config() {
        return config;
    }

    public Database database() {
        return database;
    }

    public SceneNavigator navigator() {
        return navigator;
    }

    public void setNavigator(SceneNavigator navigator) {
        this.navigator = navigator;
    }

    public Callback<Class<?>, Object> controllerFactory() {
        return type -> {
            try {
                Constructor<?> withContext = findConstructor(type, AppContext.class);
                if (withContext != null) {
                    return withContext.newInstance(this);
                }
                Constructor<?> noArg = type.getDeclaredConstructor();
                noArg.setAccessible(true);
                return noArg.newInstance();
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Ne mogu kreirati kontroler: " + type.getName(), ex);
            }
        };
    }

    private static Constructor<?> findConstructor(Class<?> type, Class<?> param) {
        try {
            Constructor<?> ctor = type.getDeclaredConstructor(param);
            ctor.setAccessible(true);
            return ctor;
        } catch (NoSuchMethodException ex) {
            return null;
        }
    }

    @Override
    public void close() {
        synchronized (this) {
            if (automatskiBackup != null) {
                automatskiBackup.zaustavi();
            }
        }
        try {
            database.close();
        } catch (Exception ex) {
            log.warn("Greška pri zatvaranju baze", ex);
        }
    }
}

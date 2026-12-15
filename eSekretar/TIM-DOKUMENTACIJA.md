# eSekretar - ujedinjena dokumentacija za tim

**Namjena:** prirucnik za Emira, Emina i Adnana. Dijeli se u repou.  
Javna/KB verzija za YouTrack je odvojena. `AGENTS.md` ostaje van Gita.

Detaljni sitni taskovi (STU-01, INF-01...) ostaju u Cursor planu  
`esekretar_waterfall_plan_a35dc0f7.plan.md` (sekcija 6). YouTrack koristi skracene ID-eve (M-01, E-01...).

---

## 1. Projekat u jednoj stranici

**eSekretar** je Java desktop aplikacija za **JU Studentski centar Zenica** (Crkvice 50).  
**Primarni** sistem za evidenciju oko **220 studenata** godisnje (redovni prijem, lista cekanja, strani studenti).  
Excel se **ne ukida kao rezerva**: stari fajl ostaje arhiva; iz app-a se moze periodicki izvoziti "Pregled kao Excel" + DB backup ako nesto krene po zlu.  
Svakodnevni unos ide u aplikaciju (ne paralelno u Excel i app - to razdvaja podatke).

- **Tim:** Emir Genjac (voditelj), Emin Ahbabovic, Adnan Jasarevic
- **Rok:** 16.11.2026 - 31.12.2026
- **Metoda:** Waterfall sa kontrolom promjena (Change Request), **ne** Agile/Scrum proces
- **Stack:** Java 25, JavaFX + FXML, MySQL 8, Maven, BCrypt, iText, Apache POI, AtlantaFX, Flyway, HikariCP, JUnit 5, GitHub Actions, jpackage
- **Package:** `ba.sczenica.esekretar`
- **Repo (ocekivano):** `emirgenjac/eSekretar`
- **YouTrack projekat:** eSekretar, kljuc **ESK**

### Prava u aplikaciji (v1.0)

- **Jedan tip naloga — puni pristup** (nema ADMIN/SEKRETAR u Must).
- Prijavljeni korisnik: studenti, smjestaj, uplate, izvjestaji, uvoz Excel, backup, cijena, korisnici, postavke, ...
- Podjela uloga = buduci Change Request ako zatreba.

### Podjela rada (vertikalna)

- **Emir:** platforma (INF, CI, AUT, PST, NOT okvir, CQ, IMP, IZV-13) + vodjenje
- **Emin:** studenti (STU, STR, LC, PRE, PRT, DSH, NOT pravila)
- **Adnan:** smjestaj/finansije (AKG, SOB, SMJ, UPL, IZV, BKP, NOT pravila)

---

## 2. Metoda i faze

Faze idu redom. Ne otvaramo zatvorenu fazu; propust = **Change Request** u tekucoj fazi.

| Faza | Period | Izlaz / milestone |
| --- | --- | --- |
| F1 Analiza | 16.-19.11.2026 | SRS v1.0, M1 |
| F2 Dizajn | 20.-26.11.2026 | ER, UML, mockupi, M2 |
| F3 Implementacija | 27.11.-19.12.2026 | Must feature-i, v0.9.0 (M3) |
| F4 Testiranje | 20.-23.12.2026 | UAT, v1.0.0-rc1 (M4) |
| F5 Isporuka | 24.-28.12.2026 | v1.0.0 Release (M5) |
| F6 Odrzavanje | 29.-31.12.2026 | bugfix po potrebi, zatvaranje |

Unutar F3 (Due Date na taskovima):

- **I1** do 03.12. - kostur, cijena/godine, eksporteri
- **I2** do 10.12. - auth, studenti, sobe, smjestaj
- **I3** do 17.12. - uplate, izvjestaji, uvoz, dashboard...
- **Rezerva** do 19.12. - CR, freeze

**YouTrack Scrum board:** sprint = faza (F1...F6), **nije** Agile iteracija. To napisati u dokumentaciji predmeta.

### Change Request

1. Novi issue tipa Change Request  
2. Sta, zasto, ko trazi, pogodjeni FR  
3. Odluka voditelja  
4. Novi taskovi / stare u **Obsolete** (ne brisati)

---

## 3. Funkcionalni zahtjevi (FR)

### Must

- **FR-01** - Prijava i odjava (**e-mail** + lozinka); lozinke BCrypt
- **FR-02** - Prijavljeni korisnik = puni pristup (bez podjele uloga u v1.0)
- **FR-03** - Upravljanje nalozima (e-mail, prikazno ime); promjena vlastite lozinke
- **FR-04** - Akademske godine + cijena smjestaja (postavlja se prije AG; npr. 165 KM; historija po godinama)
- **FR-05** - Studenti: prezime, ime, **ime roditelja**, **adresa**, JMBG, licna, spol, telefon, e-mail, telefoni roditelja, kanton, opcina, foto (naknadno OK)
- **FR-06** - Po godini: fakultet (**ComboBox + free unos**), godina/ciklus, **trajanje studija**, **godina upisa**, datum prijave, ugovor, kartica, uvjerenja DA
- **FR-07** - Sobe (kapacitet, sprat, tip, status)
- **FR-08** - Pregled soba: popunjenost, slobodna mjesta, stanari
- **FR-09** - Zaduzenje, premjestanje, razduzenje sobe (datumi)
- **FR-10** - Lista cekanja: rang, primi, odbij, historija statusa
- **FR-11** - Strani studenti (drzava, pasos, razmjena, boravak)
- **FR-12** - Uplate kao Excel matrica (mjeseci 10..7 uklj. maj); **bez rata**; dug po cijeni AG; period 1.10-15.7
- **FR-13** - Prenos iz prethodne godine
- **FR-14** - Pretraga i filtriranje
- **FR-15** - Izvjestaji + ministarstvo + Pregled kao Excel; **oba** exporta: **PDF i .xlsx** (dugmad); sheet aktivni/razduzeni
- **FR-16** - Custom upiti; export rezultata u **PDF** i **.xlsx**; sabloni
- **FR-17** - Dashboard s grafikonima
- **FR-18** - Notifikacije
- **FR-19** - Backup i restore
- **FR-20** - Postavke i tema (svijetla/tamna)
- **FR-21** - Uvoz postojeceg Excel-a

### Should

Nema. FR-24 je premjesten u Could (15.12.2026).

### Could

- **FR-22** - Audit log
- **FR-23** - PDF kartica studenta
- **FR-24** - Zaboravljena lozinka: link na loginu; reset / privremena lozinka stize na **e-mail sekretarice** (SMTP u postavkama). Samo ako sekretarica to zatrazi u odrzavanju (F6). Nije dio v1.0.0.

---

## 4. Nefunkcionalni zahtjevi (NFR) - Must

- **NFR-01** - Java 25, JavaFX+FXML, MySQL, Maven, iText, Apache POI
- **NFR-02** - BCrypt, PreparedStatement, samo prijavljeni pristup, lozinka baze van Gita
- **NFR-03** - UI na bosanskom, validacija, jasne poruke
- **NFR-04** - Liste ~300 studenata < 1 s; duge operacije u pozadini
- **NFR-05** - Transakcije (prenos, smjestaj), backup
- **NFR-06** - Slojevi, DAO interfejsi, Flyway, testovi, CI
- **NFR-07** - Windows 10/11, jpackage s Javom
- **NFR-08** - Jedna baza (i fotografije), samo prijavljeni pristup

---

## 5. Excel sekretarice -> baza

Primjer reda (detaljno u `docs/SRS-v1.0.md` §8.2):
`66 | Genjac (Ime oca) Emir | tel. roditelja x2 | ZDK | Visoko | M | email | tel | ugovor | Politehnicki (dropdown) | III | JMBG | licna | 9.9.2026 | soba 19 | 5.10.2026 | kartica 2691 | DA/DA | 10: 165,00 KM | 11: 165,00 KM`

- `Prezime (Ime oca) Ime`, telefoni roditelja, e-mail, kanton, opcina, spol, JMBG, licna -> **student**
- Fakultet (**ComboBox + free**), godina/ciklus, trajanje studija, godina upisa, ugovor, datum prijave, kartica, uvjerenja -> **prijava**
- Soba, datum zaduzenja / razduzenje -> **smjestaj**
- Mjeseci **10..7** (npr. `165,00 KM`) -> **uplata**
- Sheet razduzeni -> filter / drugi sheet

**Fakulteti (seed):** FINP, Masinski, Filozofski, Ekonomski, Pravni, Medicinski, Politehnicki, Islamski pedagoski — vidi SRS §8.4.

**Ministarstvo:** SRS §8.5.

### Odgovori klijenta (A-02) - sazeto

Detaljno: `docs/SRS-v1.0.md` §11 (v1.3).

- Kartica = **broj** (npr. 2691)
- Datum prijave = predaja na **konkurs**
- Maj: bio previd -> **u matrici**
- Uvjerenja: **DA** kad dostavljena
- Kolone OK; dodatno sheet **razduzeni**
- Cijena: UO prije konkursa; u app postaviti **prije AG**; vrijedi od pocetka AG (150->165)
- **Nema rata**
- Period boravka **1.10-15.7**; placa od dolaska do odlaska
- App zamjenjuje unos; Excel = backup
- Samo sekretarica → **bez Must uloga**; jedan nalog, puni pristup
- Foto mandatorna, unos **naknadno** OK
- Ministarstvo + fakulteti OK; puni Excel ne treba (mock seed)
- Export izvjestaja: **PDF i .xlsx** (oba)

### Kljucne odluke modela

- Cijena po AG; dug po cijeni te AG
- Kanton = sifarnik; opcina = tekst; fakultet = predlosci + **free unos**
- Ime roditelja; adresa; trajanje studija; godina upisa (ministarstvo)
- Prenos: bez ugovora/uvjerenja; kartica se prenosi
- Aktivni / razduzeni; uplate bez rata; mjeseci 10..7 uklj. maj
- Excel rezerva + export `.xlsx` Must

---

## 6. Arhitektura (kratko)

```
View (FXML/CSS) -> Controller -> Service -> DAO interface -> DAO JDBC -> HikariCP -> MySQL
                                      \-> Report (Pdf/Excel/Importer/QueryBuilder)
Flyway migracije pri startu
```

- Kontroler **nikad** ne zove DAO direktno
- DI: rucni `AppContext` + controller factory. Kontroler ima konstruktor `(AppContext)`; `AppContext` lijeno pravi DAO-e i servise (`appContext.sobaService()` i sl.). Svaki modul dodaje svoje gettere u `AppContext`.
- Transakcije po UML-u D-03 (`docs/dijagrami/uml-dao.png`, NFR-05): `util/TransactionManager` drzi konekciju u ThreadLocal-u, pa unutar `tx.inTransaction(...)` svi DAO-i dijele istu konekciju i zajedno idu u commit ili rollback.
- DAO implementacije nasljeduju `dao/impl/JdbcBaseDao<T>` (`query`, `queryOne`, `queryMap`, `update`, `insertAndGetId`, samo PreparedStatement) i implementiraju interfejs iz `dao/` (po potrebi `CrudDao<T, ID>`). Emirov `dao/BaseDao` ostaje za jednostavne upite van transakcija.
- Servisi bacaju `service/ValidacijaException` (pogresan unos) ili `service/PoslovnoPraviloException` (prekrseno pravilo); kontroler poruku prikazuje kroz `ui/AlertUtil` (`info`, `warn`, `error`, `confirm`).
- Resursi: FXML u `src/main/resources/view/`, CSS u `src/main/resources/css/`.
- Maven u **root** Git repozitorija (ne u praznom podfolderu `eSekretar/eSekretar`)

### 6.1 ER dijagram se prati u svakom zadatku

**Ko pravi semu:** Adnan, task **D-02** (ER dijagram, relacijska sema, Flyway SQL, view, whitelist kolona).  
**Je li gotova:** da. Vec je u repou i primijenjena na razvojnu bazu. Niko drugi ne crta novu semu i ne pise `CREATE TABLE` pored ovoga.

| Sta | Fajl |
| --- | --- |
| ER (tekst + mermaid) | `docs/dizajn/ER-model.md` |
| ER dijagram domene | `docs/dijagrami/er-dijagram.png` |
| ER sistemskih tabela | `docs/dijagrami/er-dijagram-sistem.png` |
| Tabele | `src/main/resources/db/migration/V1__init.sql` |
| Seed (admin, kantoni, fakulteti, AG 2026/2027, 165 KM, sobe) | `src/main/resources/db/migration/V2__seed.sql` |
| View-ovi | `src/main/resources/db/migration/R__v_student_pregled.sql` |

**Pravilo, bez izuzetka:** sta god da radis (model, DAO, servis, FXML, upit, izvjestaj, uvoz), tabele, kolone, enumi, statusi i veze moraju biti oni iz ER-a. Ne dodaj kolonu, tabelu ili status "jer ekranu tako treba". Ako ER nesto ne pokriva, to je Change Request: izmjena dijagrama i Flyway migracije, dogovor Adnan + Emir. Nema lokalnog `ALTER` samo na jednom racunaru.

### 6.2 Razvojna baza (Docker) — bez licnog MySQL naloga

Tim ne koristi niciji `root` niti licnu lozinku. U repou je `docker-compose.yml`: MySQL 8.0 samo za razvoj.

| Stavka | Vrijednost |
| --- | --- |
| Host | `127.0.0.1` |
| Port | **3307** (lokalni MySQL na 3306 se ne dira) |
| Baza, korisnik, lozinka | `esekretar` / `esekretar` / `esekretar` |
| Podaci | Docker volume `esekretar-mysql` (ostaju izmedju pokretanja) |

Pokretanje, iz Git roota:

1. Docker Desktop je upaljen.
2. JDK 25.
3. `mvn javafx:run`, ili klasa `ba.sczenica.esekretar.Launcher` (ne `Main` direktno).
4. Ako nema `config.properties`, ucitava se `config.example.properties`. Aplikacija sama pokrene kontejner (`db.provision=docker`) i Flyway odradi V1, V2 i view.

Prvi start skida MySQL image (treba mreza). Poslije toga dovoljno je pokrenuti aplikaciju.

**Produkcija** je druga baza. Na instalaciji stoji `config.properties` (van Gita) s pravim serverom, korisnikom i lozinkom, a `db.provision` je prazan. Kontejner se ne pali ako URL nije `localhost:3307` ili `127.0.0.1:3307`. Lozinka `esekretar` vrijedi samo za ovaj razvojni kontejner.

---

## 7. YouTrack - kako radimo

### Polja

- Type: Epic, Task, Bug, Change Request
- State: Open -> In Progress -> Code Review -> Done (+ Obsolete)
- MoSCoW, Faza (F1...F6), Due Date, Assignee
- Tagovi: `FR-01`...`FR-23`, `NFR`, `milestone` (Shared ON, Remove on resolution OFF)

### Board

- Scrum board **eSekretar Waterfall**
- Kolone = State
- Swimlanes = Assignee
- Sprintovi povezani na polje **Faza**
- Kartica izlazi iz Open tek kad State = In Progress

### Gantt

- Samo epici **F1-F6**, bez svih 55 taskova
- Start: 16.11.2026; bez Estimation polja

### Epic vs skraceni task vs STU

| Nivo | Primjer | Gdje |
| --- | --- | --- |
| Faza (Epic) | F1, F3 | YouTrack |
| Skraceni task | M-01, E-01 | YouTrack (~55) |
| Sitni koraci | STU-01...STU-18 | Plan sekcija 6 (checklist) |

Mapiranje YouTrack -> plan:

- E-01 -> INF; E-02 -> CI; E-03 -> AUT; E-04 -> PST+NOT; E-05 -> CQ; E-06 -> IMP+IZV-13
- M-01 -> STU; M-02 -> STR+PRT; M-03 -> LC; M-04 -> PRE; M-05 -> DSH+NOT
- N-01 -> AKG; N-02 -> SOB; N-03 -> SMJ; N-04 -> UPL; N-05 -> IZV; N-06 -> BKP+NOT
- Z-01...Z-04 -> REZ/AUD/KRT

Lista skracenih taskova: `docs/youtrack/TASKOVI-SKRACENO.md` (u Git rootu).

### Zavisnosti F3 (depends on)

- E-03 depends on N-01
- M-01 depends on E-01
- N-02, N-03 depends on E-01
- N-03 depends on M-01
- M-03 depends on M-01 i N-03
- N-04 depends on M-01 i N-01
- E-06 depends on M-01, N-03, N-04
- M-05 depends on M-01
- N-05 depends on N-04

**Pravilo:** prije In Progress pogledaj Links. Ako `depends on` nije Done - cekas.

Radite **uparalelno** unutar sedmice; cekate samo na spojevima.

### Due Date F3

- 03.12.: E-01, N-01
- 10.12.: E-02, E-03, M-01, M-02, N-02, N-03
- 17.12.: E-04...E-06, M-03...M-05, N-04...N-06
- 19.12.: Z-01...Z-04

---

## 8. Git + YouTrack (obavezni workflow)

### Provjera YouTrack pristupa

1. Emir: Settings -> People -> sva trojica s pravom Update Issue
2. Svaki clan: vidi projekat, board, moze mijenjati State na issue-u

### Jedan feature = jedan ESK issue

```text
1. YouTrack: State = In Progress
2. git checkout main && git pull
3. git checkout -b feature/ESK-57-kratki-opis
4. Radi kod; commit PORUKA pocinje s ESK-ID:
   git commit -m "ESK-57 Dodan Maven pom.xml"
5. git push -u origin feature/ESK-57-kratki-opis
6. GitHub PR u main (review + zelen CI)
7. Merge
8. YouTrack: State = Done
```

| Sta | Format |
| --- | --- |
| Grana | `feature/ESK-<broj>-opis` |
| Commit / PR | `ESK-<broj> Opis` |

Koristi **ESK-broj** iz YouTrack-a, ne A-01/M-01 (to je samo summary).

- Ne pushati direktno na `main`
- Ne mjesati vise issue-a u jednu granu
- VCS integracija: Project Settings -> Version Control -> GitHub

### Definition of Done

- PR povezan s ESK-ID
- CI zelen
- Review drugog clana
- Unit test za servisnu logiku (gdje ima smisla)
- Issue Done

---

## 9. CI / testovi - kada

- Ne pisati feature testove prije koda
- E-01 kostur -> E-02 CI koji builda/testira prazan ili smoke setup
- Testovi uz feature (E-03, M-01...) u istom PR-u

---

## 10. Fajlovi

U **eSekretar/** (IDE / modul, ovaj folder):

| Fajl | Namjena | U Git? |
| --- | --- | --- |
| `TIM-DOKUMENTACIJA.md` | Ovaj prirucnik | **DA** |
| `AGENTS.md` | Pravila za AI agente u IDE | **NE** |

U **docs/youtrack/** (Git root):

| Fajl | Namjena | U Git? |
| --- | --- | --- |
| `TASKOVI-SKRACENO.md` | Lista YouTrack taskova | po zelji |

KB članak **Opis projekta i zahtjevi** živi samo u YouTracku (ne u Gitu). Edit u **Markdown** modu, ne Visual.
Lista taskova: `../docs/youtrack/TASKOVI-SKRACENO.md` (iz ovog foldera).

---

## 11. Brzi FAQ

**Zasto sprintovi ako je Waterfall?**  
Samo UI YouTrack-a; sprint = faza. Metoda ostaje Waterfall.

**Zasto M-01 a u planu STU?**  
M-01 je veliki YouTrack task; STU-01... su checklist unutra.

**Svi taskovi su u Open?**  
Normalno dok ne radite. Prevuci u In Progress kad kreneš.

**Swimlanes?**  
Po Assignee - pregled po osobi; ne zamjenjuju State.

**Due Date nema na formi?**  
Settings -> Custom Fields -> Use existing -> Due Date (nije auto-attach na default template).

**Tag Shared / Remove on resolution?**  
Shared ON (tim); Remove on resolution OFF (FR ostaje na Done).

**Gantt - svih 55?**  
Ne. Samo F1-F6.

**CI testovi bez koda?**  
Ne. CI prvo zelen build; testovi uz implementaciju.

**Gdje je detalj sta raditi u A-01 / M-01?**  
Sekcija **12** ispod (checklist po tasku).

**Ko pravi semu baze i je li gotova?**  
Adnan, task D-02. Gotova je: ER, `V1__init.sql`, `V2__seed.sql` i view su u repou. Svi je prate (sekcija 6.1). Ne pise se nova sema uz feature.

**Kako pokrenuti app bez svog MySQL root-a?**  
Docker Desktop, pa `mvn javafx:run`. Baza je na portu 3307, korisnik i lozinka `esekretar`. Detalj u sekciji 6.2.

---

## 12. Detaljni opis svakog taska (sta i kako)

Kako koristiti:
1. Otvori YouTrack issue (npr. A-02)
2. Nadji ID u ovoj sekciji
3. Radi checklist redom
4. Kad je sve oznaceno -> State Done

Za F3, u zagradi je mapiranje na stari plan (INF, STU...).

---

### F1 Analiza

#### A-01 YouTrack + GitHub setup (Emir)

**Gotovo kada:** tim ima YouTrack (board, polja, KB) i GitHub repo s pristupom.

Checklist:
- [x] YouTrack projekat ESK; polja Type, State, MoSCoW, Faza, Due Date, Assignee
- [x] State: Open, In Progress, Code Review, Done, Obsolete
- [x] Board eSekretar Waterfall; kolone = State; swimlanes = Assignee; sprintovi = Faza
- [x] Uneseni epici F1-F6 i skraceni taskovi; Faza i Due Date popunjeni
- [x] Gantt: samo F1-F6, start 16.11.2026, bez Estimation
- [x] KB: Pravila rada + Opis projekta i zahtjevi
- [x] People: Emir, Emin, Adnan mogu editovati issue-e
- [x] Tagovi FR/NFR/milestone Shared ON, Remove on resolution OFF
- [x] GitHub repo; README; .gitignore (Java/Maven, `AGENTS.md` van Gita; `TIM-DOKUMENTACIJA.md` ide u Git, sekcija 10)
- [x] Emin i Adnan kao GitHub collaboratori (write: eminahbabovich, adnan-jasarevic)
- [ ] (Opciono) VCS YouTrack <-> GitHub

#### A-02 Sastanak s klijentom + Excel/izvjestaj (Emir + Adnan)

**Gotovo kada:** odgovori + struktura Excela/ministarstva u SRS (puni Excel nije potreban).

- [x] Odgovori + primjer reda + ministarstvo + fakulteti u SRS v1.4
- [x] Pun produkcijski Excel **ne treba** — mock seed u F3

#### A-03 Poslovni procesi, uloge, use case (Emin)

**Gotovo kada:** dokumentovani procesi + use case dijagram + kratki opisi UC.

- [x] `docs/dijagrami/use-case.png` + `docs/dijagrami/use-case-opis.pdf` (ESK-9/12)
- [x] Linkovi u SRS v1.6 (§4–§5); bez use-case.md

#### A-04 Lista FR i NFR sa MoSCoW (Emir + Adnan NFR)

**Gotovo kada:** kompletan spisak u SRS (§6–7). YouTrack → **Done**.

- [x] FR/NFR + MoSCoW u `docs/SRS-v1.0.md`

#### A-05 SRS v1.0 (Emir)

**Gotovo kada:** SRS spaja F1. **Fajl:** `docs/SRS-v1.0.md` v1.6.

- [x] Sve sekcije; A-03 PNG + kratki PDF opis
- [x] Spojeno u main (PR #3, `feature/ESK-12-srs-finish`)

#### A-06 Review SRS + M1 (Emir)

**Bez** potvrde klijenta na SRS.

- [x] Tim review SRS; F1 taskovi Done (18./19.11.2026)
- [x] Milestone M1 / F1 zatvoren u YouTracku

---

### F2 Dizajn

#### D-01 Arhitektura, paketi, Git, plan CI/CD (Emir)

**Fajl:** `docs/arhitektura.pdf` (ESK-13)

- [x] Dokument slojeva: View -> Controller -> Service -> DAO -> DB
- [x] Struktura paketa `ba.sczenica.esekretar`
- [x] Izbor biblioteka s kratkim obrazlozenjem
- [x] Git pravila (grana, commit ESK-id, PR, tagovi)
- [x] Plan CI: ci.yml (build+test), release.yml (tag v*), jpackage Windows
- [x] Spojeno u main (PR #4, ESK-13)

#### D-02 ER + SQL V1/V2 + view (Adnan)

Sema je gotova i u repou. Kasniji taskovi je ne mijenjaju usput (sekcija 6.1).

- [x] ER dijagram (student, prijava, soba, smjestaj, uplata, cijena, kanton...)
- [x] Relacijska sema: tipovi, PK/FK, indeksi, unique (JMBG, broj ugovora u godini)
- [x] `V1__init.sql` + `V2__seed.sql` (admin, fakulteti, kantoni, sobe, cijena 165 KM)
- [x] View `v_student_pregled` (Excel kolone + uplate + dug)
- [x] Whitelist kolona za custom upite

#### D-03 UML klasa + dijagram stanja (Emin)

**ESK-15, PR #9.** Fajlovi u `docs/dijagrami/`.

- [x] UML: model + enumi (`uml-model-domena.png`, `uml-model-sistem.png`)
- [x] UML: DAO + servisi (`uml-dao.png`, `uml-servisi-domena.png`, `uml-servisi-platforma.png`)
- [x] Dijagram stanja prijave (`stanja-prijave.png`: PRIJAVLJEN, LISTA_CEKANJA, PRIMLJEN, ODBIJEN, ISELJEN)

#### D-04 Mockup Emir

**Folder:** `docs/mockupi/` (ESK-16)

- [x] Login (`01-login.html`)
- [x] Glavni prozor (`02-glavni-prozor.html`)
- [x] Custom upit (`03-custom-upit.html`)
- [x] Uvoz Excel (`04-uvoz-excel.html`)
- [x] Korisnici, postavke (`05`, `06`)
- [x] Spojeno u main (PR #5 i #6, ESK-16)

#### D-05 Mockup Emin

**ESK-17, PR #10.** `docs/mockupi/D05-01` … `D05-09`.

- [x] Lista studenata (filteri)
- [x] Forma studenta (sve Excel kolone)
- [x] Detalji studenta
- [x] Lista cekanja
- [x] Carobnjak prenosa
- [x] Dashboard (skica kartica/grafikona)

#### D-06 Mockup Adnan

**ESK-18, PR #8.** `docs/mockupi/D06-01` … `D06-11`.

- [x] Pregled soba po spratovima
- [x] Detalji sobe / zaduzenje
- [x] Matrica uplata kao Excel
- [x] Unos uplate, dugovanja
- [x] Cijena smjestaja
- [x] Izvjestaji, backup

#### D-07 Format izvjestaja + plan testiranja (Adnan / Emin)

**ESK-19, PR #11.**

- [x] Zaglavlje ustanove, kolone za ministarstvo (`docs/izvjestaji/ministarstvo-format.pdf`)
- [x] Lista rucnih/unit/IT test slucajeva po FR (`docs/testiranje/plan-testiranja.pdf`)

#### D-08 Review dizajna M2 (Emir)

- [x] Tim review ER/UML/mockupa
- [x] Milestone M2; F2 Done

---

### F3 Implementacija - Emir

#### E-01 Maven kostur (INF) - Due 03.12. (ESK-21)

**Zavisi od:** F2 (D-02 SQL skripte spremne).

- [x] `pom.xml` u Git rootu: Java 25, JavaFX 25, javafx-maven-plugin
- [x] Zavisnosti: MySQL, HikariCP, Flyway, BCrypt, iText, POI, AtlantaFX, Jackson, Logback, JUnit, Mockito
- [x] Paketi i resursi (view, css, db/migration)
- [x] Main + Launcher
- [x] AppConfig (config.example.properties u Gitu; config.properties van Gita)
- [x] Database + HikariCP + transakcije
- [x] Flyway: V1/V2 (+ R__) iz dizajna
- [x] AppContext + FXML controller factory
- [x] SceneNavigator, main.fxml, CSS, AlertUtil
- [x] Validator + BaseDao + Logback
- [x] Aplikacija se pokrece i pokazuje glavni prozor (Docker MySQL na 3307, korisnik `esekretar`; ne treba licni root)

Napomena (01.12.): `TransactionManager`, `JdbcBaseDao`, `CrudDao`, `ValidacijaException` i `PoslovnoPraviloException` iz UML-a D-03 nisu bili u E-01, pa su dodani uz N-01 (ESK-32). Mockito je podignut na 5.25.0 (stari Byte Buddy ne podrzava JDK 25).

#### E-02 CI/CD (CI) - Due 10.12.

**Zavisi od:** E-01.

- [x] `.github/workflows/ci.yml` (ubuntu, Temurin 25, Maven, unit testovi)
- [x] Integracijski testovi *IT + MySQL service (Flyway smoke; ostali IT uz feature)
- [x] Badge u README + check na pull requestu
- [x] Zastita `main`: obavezan check `build` (grana mora biti azurna); vazi i za admina. Autor PR-a moze sam spojiti. Direktni push i force-push su zabranjeni (05.12.2026, CI na `9ae4907` zelen)
- [x] `build` pada na pull requestu ako bilo koji commit u PR-u ima `Co-authored-by` za Cursor ili Claude (`scripts/check-coauthor.sh`). Spajanje je blokirano jer je `build` obavezan check
- [x] Pakovanje JAR + libs; jpackage Windows zip (`scripts/package-windows.ps1`, artefakti u `release.yml`)
- [x] `release.yml` za tag `v*`
- [x] Tag `v0.1.0` na `9ae4907` (CI na `main` zelen). Tag pokrece Release (Windows zip + JAR)

Napomena: feature testove dodavati uz feature. `v0.1.0` je na trenutnom `main`, ne na samom kosturu.

#### E-03 Prijava i korisnici (AUT) - Due 10.12.

**Zavisi od:** E-01, N-01 (aktivna godina u Session). **ESK-23, PR #18 i #21.**

- [x] Model Korisnik (e-mail jedinstven, prikazno ime); KorisnikDao
- [x] PasswordUtil BCrypt + test
- [x] AuthService (prijava e-mail+lozinka, odjava, blokada 5x) + testovi
- [x] Session (korisnik + aktivna godina)
- [x] login.fxml + LoginController (polje E-mail)
- [x] Puni pristup nakon prijave (nema podjele uloga u v1.0)
- [x] Promjena vlastite lozinke
- [x] KorisnikService + ekran korisnika
- [x] Odjava; KorisnikDaoIT

#### E-04 Postavke, tema, notifikacije okvir (PST + NOT) - Due 17.12.

**ESK-24, PR #22.**

- [x] PostavkeDao/Service (kljuc-vrijednost); `PostavkeService` implementira `BackupPostavke`
- [x] Tamna/svijetla tema bez restarta; pamcenje po korisniku
- [x] Ekran postavki (ustanova, mysqldump putanja, backup folder, interval)
- [x] NotifikacijaService + model (`NotifikacijaObjava`)
- [x] Zvonce u headeru + toast

#### E-05 Custom upiti (CQ) - Due 17.12.

**Zavisi od:** IZV eksporteri (N-05 bar TableData/Pdf/Excel) i D-08 view. **ESK-25.**

- [x] Migracija/view v_student_pregled (već u D-02: `R__v_student_pregled.sql`; tabela `upit_sablon` u V1)
- [x] QueryDefinition + whitelist (`KolonaUpita`, samo kolone iz ER-modela §6)
- [x] QueryBuilder (parametrizovan SQL) + testovi injection (`QueryBuilderTest`)
- [x] UI: kolone, filteri, pregled (meni "Custom upiti")
- [x] Export PDF i **.xlsx** (FileChooser, snimanje fajla; bar dvije kolone)
- [x] Sabloni (JSON u bazi, `upit_sablon.definicija`)

#### E-06 Uvoz Excel + Pregled kao Excel (IMP + IZV-13) - Due 17.12.

**Zavisi od:** M-01, N-03, N-04, N-01/AKG-06; N-05 ExcelExporter.

- [x] Citanje .xlsx (POI), pregled prije uvoza
- [x] Mapiranje kolona (ime/prezime, kanton, fakultet, mjeseci, soba) — tačno SRS §8.2, bez dodatnih kolona
- [x] Validacija + izvjestaj gresaka
- [x] Uvoz u transakciji za izabranu godinu (meni „Uvoz Excel“)
- [x] Izvjestaj "Pregled kao Excel" (sve kolone + mjeseci, sheetovi aktivni/razduzeni)
- [x] Dugme **Izvezi .xlsx** na backup ekranu (`ExcelBackupIzvoz`) i „Pregled kao Excel“ — fajl se može ponovo učitati

---

### F3 Implementacija - Emin

#### M-01 Studenti i prijave (STU) - Due 10.12.

**Zavisi od:** E-01 (bolje i N-01).

Checklist (STU-01..18 sažeto), ESK-27:
- [x] Modeli Student, Prijava, Fakultet, Kanton, StatusHistorija + enumi
- [x] DAO CRUD; pretraga ime/JMBG/licna/pasos
- [x] StudentService / PrijavaService + jedinstvenost JMBG i broj ugovora + testovi
- [x] Lista studenata + filteri (status, fakultet, kanton, opcina...)
- [x] Forma: licni podaci + opcina autocomplete
- [x] Forma: podaci za aktivnu godinu + uvjerenja
- [x] Fotografija (upload, skaliranje, prikaz)
- [x] Detalji studenta; brisanje uz potvrdu
- [x] Demo podaci; DaoIT testovi
- [x] Filter "Nedostaju uvjerenja"

Napomene za M-02 i dalje:
- Pretraga liste radi u memoriji nad redovima iz `StudentPregledDao` (~300 redova), pa tekst nikad ne ide u SQL. Globalna pretraga u headeru (M-02) ide u bazu, jer traži i kad lista nije otvorena; tekst je samo parametar.
- Status prijave mijenja samo `PrijavaService.promijeniStatus()`. Lista čekanja (M-03) i smještaj (N-03) zovu tu metodu, a ona sama upisuje red u historiju.
- Demo podaci: `demo.podaci=true` u config fajlu upiše 22 izmišljena studenta (2 strana) ako je tabela `student` prazna. U produkciji se ne postavlja.
- `StudentPrijavaIT` radi u transakciji koju na kraju poništi, pa se može puštati i nad razvojnom bazom.

#### M-02 Strani studenti + pretraga (STR + PRT) - Due 10.12.

**Zavisi od:** M-01.

- [x] Polja strani (drzava, pasos, razmjena, boravak) vidljiva za STRANI
- [x] Validacija pasos umjesto JMBG + testovi
- [x] Filter "Strani studenti"
- [x] Globalna pretraga u headeru (ime, JMBG, ugovor, soba...)
- [x] Popup rezultata -> detalji

Napomene uz M-02 (ESK-28):
- Kvačica "Strani student" otključa državu, pasoš, program razmjene i boravak. Za stranog su obavezni država i pasoš, za domaćeg JMBG. Kad se kvačica skine, servis ta polja obriše.
- `StudentPregledDao.pretrazi()`: svaka riječ mora postojati u nekom polju (ime, prezime, ime roditelja, JMBG, lična, pasoš, država, e-mail, telefon, ugovor, kartica, soba, fakultet). Poređenje je bez kvačica (`utf8mb4_0900_ai_ci`), a `%`, `_` i `!` se traže doslovno. Najviše 30 rezultata.
- Ugovor, kartica i soba se traže samo u aktivnoj AG.

#### M-03 Lista cekanja (LC) - Due 17.12.

**Zavisi od:** M-01, N-03. **ESK-29.**

- [x] Rang (bodovi, pa datum)
- [x] Primi (PRIMLJEN, NAKNADNO) + zaduzenje sobe
- [x] Odbij s razlogom
- [x] Ekran liste; historija statusa u detaljima
- [x] Unit testovi servisa + ListaCekanjaIT

Napomene uz M-03 (ESK-29):
- Ekran "Lista čekanja" je u glavnom meniju odmah ispod Studenti (D05-04). Tabovi: na listi, primljeni naknadno, odbijeni; filter po spolu; iznad tabele broj na listi i slobodna mjesta M/Ž.
- Rang: bodovi opadajuće, kod istih bodova ranije predata prijava; bez bodova ili bez datuma ide na kraj. Isti redoslijed koristi i izvještaj "Lista čekanja" (prije je gledao samo bodove). Dvoklik na bodove ih mijenja i lista se odmah preračuna.
- "Primi" (D05-05) zove `ListaCekanjaService.primi()`: u jednoj transakciji `primljen_naknadno`, status PRIMLJEN i `SmjestajService.zaduzi(...)`. Ako zaduženje padne (puna soba, u sobi je drugi spol, datum van AG), student ostaje na listi i u historiji nema traga. Nude se aktivne sobe sa slobodnim mjestom koje su prazne ili u njima već stanuje isti spol.
- "Odbij" (D05-06) traži razlog (do 500 znakova). Razlog ide u `prijava.razlog_odbijanja` i u napomenu historije. Isti dijalog je i na kartici studenta.
- Kartica studenta (D05-03) ima "Stavi na listu čekanja" (samo PRIJAVLJEN, u historiju ide "bodovi 41,50") i "Odbij" (PRIJAVLJEN ili LISTA_CEKANJA). Kartica otvorena s liste čekanja vraća se na listu.
- Nova polja se ne upisuju kroz `PrijavaDao.update`, nego posebnim metodama (`oznaciPrimljenNaknadno`, `updateRazlogOdbijanja`, `updateBodovi`), da forma prijave ne pregazi status ili razlog. Migracija nije trebala.
- Za M-05 (dashboard): broj na listi i slobodna mjesta daje `ListaCekanjaService.getLista(godinaId)` i `getSlobodnaMjesta()`; prvih 5 = `getLista(...).naListi()` do indeksa 5.

#### M-04 Prenos (PRE) - Due 17.12.

**Zavisi od:** N-01/AKG, M-01, N-03. **ESK-30.**

- [x] Kandidati PRIMLJEN iz izvorne godine
- [x] Prenos u transakciji; opcije godina+1 / zadrzi sobu
- [x] Ne prenosi ugovor/uvjerenja; prenosi karticu
- [x] Carobnjak 3 koraka + IT test

Napomene (ESK-30):
- Ekran "Prenos" u meniju (D05-07 odabir, D05-08 potvrda, korak 3 rezultat). Iz AG je aktivna AG, U AG je prva AG poslije nje. Ako je nema, ekran kaže da se napravi na "Akad. godine / cijena".
- Kandidati su sve prijave izvorne AG. Uz uključen filter "samo primljeni i iseljeni" vide se samo PRIMLJEN i ISELJEN, i oni su odabrani unaprijed. Ko već ima prijavu u ciljnoj AG ne može se odabrati. Završna godina (godina studija = trajanje, npr. IV/4) nije odabrana, a dug iz izvorne AG je samo oznaka u tabeli. I završnu godinu i dug sekretarica može ručno promijeniti.
- `PrenosService.prenesi` je jedna transakcija (NFR-05): ako jedna prijava ne uspije, ne upisuje se nijedna. To provjerava `PrenosIT.greskaUsredPrenosaNeOstavljaNista` na pravoj bazi.
- Nova prijava: PRIJAVLJEN, `prethodna_prijava_id` na staru prijavu, fakultet, godina studija, trajanje, godina upisa i broj kartice. Bez ugovora, uvjerenja, bodova, datuma prijave, sobe i uplata (SRS 4.5). U historiji statusa piše "Prenos iz 2026/2027", a u historiji promjena (Z-03) "Prenos iz 2026/2027: <student>". Stara prijava se ne mijenja.
- Opcija "godina +1": I→II…VII→VIII. Završna godina i upis koji nije rimski broj (npr. "apsolvent") ostaju isti.
- Opcija "zadrži sobu": SRS 4.5 kaže da smještaj nove AG kreće od nule, a stari smještaj je aktivan do kraja AG, pa bi automatsko zaduženje zauzelo drugo mjesto u sobi. Zato se soba ne zadužuje sama. Broj sobe iz izvorne AG ide u napomenu nove prijave ("Preneseno iz 2026/2027, soba 20."), a soba se zadužuje s kartice studenta (tab Smještaj) kad ga stari smještaj pusti.
- Testovi: `PrenosServiceTest` (9) i `PrenosIT` (2).

#### M-05 Dashboard + NOT pravila (DSH) - Due 17.12.

**Zavisi od:** M-01 (bolje N-02, N-04). **ESK-31.**

- [x] Agregati: smjesteni, slobodna mjesta, lista cekanja, strani, dug
- [x] Bar/Line chartovi (pie izbačen, vidi napomene)
- [x] Osvjezavanje pri promjeni godine/podataka
- [x] NOT pravila: lista cekanja+slobodna mjesta; istek boravka; bez foto/uvjerenja
- [x] `DashboardServiceTest` (7), `NotifikacijaPravilaStudenataTest` (16), `DashboardIT`

Napomene (ESK-31):
- Dashboard je prva stavka menija i početni ekran (D05-09). Pet kartica: popunjenost, slobodna mjesta M/Ž, lista čekanja M/Ž, strani studenti (kome boravak ističe) i dospjeli dug. Četiri grafikona: popunjenost po spratu, uplate po mjesecima (obaveza i uplaćeno), prijave po statusu i dug kroz godinu. Desno je prvih 5 s liste čekanja (klik na ime otvara karticu) i nepročitane obavijesti s linkom na ekran koji ih rješava.
- Pie za statuse sam izbacio. Pet statusa s 61 primljenim i po 2-8 u ostalima se na torti ne mogu porediti, pa su statusi vodoravne trake, kao u mockupu. Line je "dug kroz godinu".
- `DashboardService` ne računa ništa svoje. Sobe daje `SobaService.getSazetak` (isti broj kao ekran Sobe), lista `ListaCekanjaService.getLista`, uplate i dug `UplataService.getMatrica`, a statuse i strane `StudentService.getPregled`. "Dospjeli dug" je zbir pozitivnog `dugDospjeli` po kartici, tj. samo završeni mjeseci, kao `dug_dospjeli` u pogledu.
- "Dug kroz godinu": za svaki mjesec koji je počeo, obaveza minus uplate za taj i sve ranije mjesece. Zadnja tačka je dug do danas. Mjeseci koji nisu počeli nemaju tačku, ali stoje na osi.
- AG bez cijene ne ruši ekran. Kartica duga pokaže "—", a iznad je poruka da se cijena unese na "Akad. godine / cijena".
- Osvježavanje: ekran se učitava iznova pri svakom otvaranju i na "Osvježi", u pozadini (NFR-04). Promjena AG u headeru (N-01, ESK-32) ponovo otvara trenutni ekran, pa i dashboard, s novom AG.
- `StudentPregledRed` je dobio `boravakDo` (kolona `student.boravak_do` već postoji u ER-u, migracija nije trebala).
- NOT pravila su u `NotifikacijaPravilaStudenata`, po jedna obavijest po ključu: `LISTA_CEKANJA_SLOBODNO` (neko čeka, a ima slobodnih mjesta za njegov spol), `BORAVAK_ISTICE` (strani s prijavom u toku, boravak ističe za 30 dana ili je istekao), `BEZ_FOTOGRAFIJE` i `NEDOSTAJU_UVJERENJA` (samo PRIMLJEN). Poruka ima do 5 imena i "i još N".
- Pravila se provjeravaju kad se otvori dashboard i, u pozadini, poslije svake promjene ekrana u glavnom prozoru. Servis pamti posljednju objavljenu poruku, pa ista poruka ne pravi novi toast niti vraća obavijest koju je sekretarica već pročitala. Kad se broj promijeni, objavi se nova. Kad uslov prestane, obavijest se ukloni.
- Link iz obavijesti na Studente postavi filter: strani za boravak, "Status: primljen" + bez fotografije ili + nedostaju uvjerenja za druga dva pravila (`StudentiController.primijeniBrziFilter`).
- Boje grafikona: plava pa narandžasta (#257de0, #f47230; u tamnoj temi #338ced, #e76624), provjerene za daltonizam. Kartice koriste boje AtlantaFX teme, pa tamna tema radi bez posebnog CSS-a.

---

### F3 Implementacija - Adnan

#### N-01 Akademske godine + cijena (AKG) - Due 03.12.

**Zavisi od:** E-01 (Flyway). **ESK-32, PR #14.**

- [x] Model/DAO AkademskaGodina
- [x] Service: jedna aktivna; lista mjeseci iz perioda (10, 11, 12, 1 do 7) + testovi
- [x] Ekran godina (naziv, period od-do) + dijalog nove AG
- [x] Izbor aktivne godine u headeru (padajuca lista "AG", najnovija prva; potvrda kao na ekranu godina, pa `AkademskaGodinaService.postaviAktivnu` i ponovno ucitavanje trenutnog ekrana; AG bez cijene se odbija i izbor se vraca)
- [x] CijenaSmjestaja DAO; CijenaService (cijena po AG) + testovi
- [x] Ekran cijene: cijena po AG (SRS v1.4), mijenja se samo za AG u pripremi; broj odluke UO u koloni `broj_odluke` (migracija V3)
- [x] Seed 165 KM (V2)
- [x] Integracioni test DAO-a nad pravom bazom (preskace se bez `-Desekretar.it.url`)

#### N-02 Sobe (SOB) - Due 10.12.

**Zavisi od:** E-01, N-01 (platformske klase). **ESK-33, PR #19.**

- [x] Model/DAO/Service (jedinstven broj, kapacitet) + testovi
- [x] Lista + forma (dijalog nova/uredi soba)
- [x] Vizuelni pregled po spratovima (boje)
- [x] Detalji + historija; filteri
- [x] SobaDaoIT (CRUD, jedinstven broj i kapacitet iz seme, sprat, popunjenost, stanari i historija, zakljucavanje)
- Pravila: brisanje samo ako soba nikad nije imala smjestaj, inace status "van upotrebe"; zauzeta soba ne smije ispod broja stanara, ne mijenja tip i ne ide van upotrebe/renoviranje; zauzeto = `datum_razduzenja IS NULL`.
- Zaduzi/Premjesti/Razduzi su ukljuceni u N-03; izvoz dodan u N-05; kolona "Uplate" (uredno / dug) dodana u N-04.

#### N-03 Smjestaj (SMJ) - Due 10.12.

**Zavisi od:** E-01, M-01. **ESK-34.**

- [x] SmjestajDao
- [x] zaduzi / premjesti / razduzi + testovi (kapacitet, tip, transakcija)
- [x] Dijalog zaduzenja (D06-03), razduzenja (D06-04) i premjestaja
- [x] Akcije u detaljima sobe i u meniju sobe na pregledu
- [x] Akcije na kartici studenta (tab "Smještaj", spojeno u Z-01, ESK-38)
- [x] SmjestajDaoIT (TC-FR08-01, TC-FR09-03, -04, -05)

Napomene uz N-03 (ESK-34):
- Zaduziti se moze prijava PRIJAVLJEN (prelazi u PRIMLJEN) ili PRIMLJEN bez aktivnog smjestaja. LISTA_CEKANJA, ODBIJEN i ISELJEN se odbijaju.
- Za M-03 "Primi": postaviti `primljen_naknadno`, `PrijavaService.promijeniStatus(PRIMLJEN)`, pa `SmjestajService.zaduzi(...)`, sve u jednoj `tx.inTransaction`.
- Soba mora biti aktivna i imati slobodno mjesto. Prazna soba prima oba spola; ako u njoj već stanuje muškarac, žena ne može ući, i obrnuto. Soba se zakljucava (`SobaDao.zakljucajZaIzmjenu`) prije provjere. Kolona `soba.tip` ostaje u bazi, ali se ne koristi za ovo pravilo.
- Datum zaduzenja, premjestaja i razduzenja je u periodu AG prijave; razduzenje i premjestaj ne mogu biti prije zaduzenja.
- Premjestaj: stari red dobije datum i razlog PREMJESTAJ, novi se otvori istog dana; status ostaje PRIMLJEN.
- Razduzenje (iseljenje, kraj AG, ostalo) prebacuje prijavu u ISELJEN; napomena ide u historiju statusa. Upozorenje o dugu iz D06-04 dodano u N-04.
- Broj kartice iz dijaloga zaduzenja se snima na prijavu u istoj transakciji.

#### N-04 Uplate (UPL) - Due 17.12.

**Zavisi od:** M-01, N-01 (CijenaService). **ESK-35.**

- [x] Uplata model/DAO/Service + testovi
- [x] Obracun duga (cijena AG x mjeseci u domu - uplaceno)
- [x] Dijalog unosa (iznos predlozen po cijeni, D06-06)
- [x] Uplate u detaljima studenta (tab "Uplate" na kartici studenta, dvoklik na mjesec = unos/izmjena)
- [x] Matrica kao Excel (10..7) + boje (D06-05)
- [x] Ekran dugovanja (D06-07)
- [x] Brzi unos dvoklik na celiju
- [x] UplataDaoIT (TC-FR12-02, -03, -04, TC-FR18-01)

Napomene uz N-04 (ESK-35):
- Obracun je u `ObracunUplata` (isto pravilo kao `v_obracun_prijave`): mjesec se placa cijeli ako je student bio u domu bar jedan dan (ER-model §5); premjestaj u toku mjeseca ne duplira mjesec; dug = mjeseci koji su poceli do danas x cijena AG - sve uplate. `UplataDaoIT` provjerava da Java obracun i pogled daju isti dug.
- Jedna uplata po mjesecu (bez rata); samo X..VII; samo mjesec u kojem je student bio ili ce biti u domu (aktivan student moze platiti unaprijed). Postojeca uplata se mijenja ili brise iz istog dijaloga.
- Migracija `V4__uplata_broj_priznanice.sql`: polje "Br. priznanice" iz mockupa D06-06. Sljedeca migracija je V5.
- Za E-06 (uvoz Excela): uplate upisivati kroz `UplataService.evidentiraj(...)` ili direktno u tabelu `uplata` (UNIQUE prijava+mjesec, CHECK bez VIII i IX).
- Za M-05 (dashboard): dug po studentu daje `UplataService.getMatrica(godinaId)` ili pogled (`dug`, `dug_dospjeli`).
- Glavni meni: dodani Sobe, Uplate i Backup (N-02, N-04, N-06). Automatski backup (`AutomatskiBackup`) se od Z-01 pokreće u `Main` pri startu i gasi pri izlazu (`AppContext.close`).

#### N-05 Izvjestaji (IZV) - Due 17.12.

**Zavisi od:** E-01 eksporteri-osnova; bolje M-01/N-04 za podatke. **ESK-36.**

- [x] TableData, **ExcelExporter** (pravi `.xlsx` preko POI), PdfExporter (iText) + testovi (paket `report`, testovi porede s D-07 primjerom)
- [x] IzvjestajService + ekran (D06-09, meni "Izvještaji")
- [x] Spiskovi: smjesteni, sobe, lista cekanja, strani, uplate/dug, statistika, ministarstvo
- [x] Export dugmad: **PDF** i **.xlsx** (FileChooser); pozadinski Task; isto na ekranima Sobe i Uplate (matrica, dugovanja)
- [x] IzvjestajDaoIT (TC-FR15-07, redoslijed po nasoj abecedi radi baza)

Napomene uz N-05 (ESK-36):
- Podaci dolaze iz `v_student_pregled` (`IzvjestajDao`, ORDER BY prezime, ime, ime roditelja u bazi); uplate i dug iz `UplataService.getMatrica` (isti obracun kao ekran Uplate).
- Ministarstvo tacno po D-07: R.br. + kolone SRS §8.5, strani ne ulaze, obuhvat "Smjesteni (aktivni)" / "Svi smjesteni u AG", provjera podataka koji fale prije izvoza (Otvori studenta / Izvezi svejedno / Otkazi), predlozeni naziv `Ministarstvo_2026-2027_2026-11-18`.
- PDF: A4 polozeno, font Liberation Sans u `resources/fonts` (OFL), zaglavlje tabele na svakoj strani, red se ne dijeli, potpisi idu na novu stranu zajedno s posljednja tri reda, "Strana X od Y".
- Fajl se pise u privremeni fajl pa zamijeni; ako je otvoren u Excelu: "Fajl je otvoren u drugom programu...".
- Za E-05 (custom upiti) i E-06 (Pregled kao Excel): napraviti `TableData` (builder) i pozvati `IzvjestajService.izvezi(podaci, FormatIzvoza, Path)`, ili `IzvozFajla.izvezi(...)` iz kontrolera (FileChooser + pozadinski izvoz). Novi izvjestaj na ekranu = nova vrijednost u `VrstaIzvjestaja`.

(Napomena: IZV-13 "Pregled kao Excel" + izvoz .xlsx za rezervu radi Emir u E-06.)

#### N-06 Backup + NOT pravila (BKP) - Due 17.12.

**ESK-37, PR #13.**

- [x] BackupService (mysqldump, lozinka ne u CLI nego u privremenom `--defaults-extra-file`)
- [x] Restore uz dvostruku potvrdu (upis `VRATI`, sigurnosni backup prije vracanja)
- [x] Ekran (`view/backup.fxml`)
- [x] Automatski backup po intervalu/postavci (`backup.interval_dana`)
- [x] Unit test BackupService (+ `BackupRestoreIT` nad pravom bazom)
- [x] NOT: backup stariji od `notifikacija.backup_dana` (`BACKUP_ZASTARIO`)
- [x] NOT: neplacen prošli mjesec (`NEPLACEN_MJESEC`, uradjeno u N-04: `UplataService.provjeriNeplacenPrethodniMjesec`, pri otvaranju glavnog prozora i poslije svake izmjene uplata)
- Spojeno s E-03 i E-04: `PostavkeService` je `BackupPostavke`, `NotifikacijaService` je `NotifikacijaObjava`, odjava iz backupa ide preko `OdjavaKorisnika`. `ExcelBackupIzvoz` je `ExcelUvozService` (E-06): backup ekran više ne dobija `null`.

---

### F3 Rezerva

#### Z-01 Feature freeze v0.9.0 - Due 19.12.

**ESK-38.**

- [x] Integracija modula (vidi ispod)
- [x] Svi Must taskovi Done ili dogovoreni: M-04, M-05, E-05, E-06 i izbor AG u headeru su dogovoreni izuzeci freeze-a, idu na `main` do 17.12. (tabela ispod)
- [x] Tag `v0.9.0` na `main` poslije merge-a ESK-38 (PR #27); milestone M3

Integracija (ESK-38):
- Kartica studenta ima tab "Smještaj": trenutna soba, historija smještaja u AG i dugmad Zaduži sobu / Premjesti / Razduži. Premjesti i Razduži otvaraju iste dijaloge kao ekran Sobe (D06-04 s upozorenjem o dugu). Zaduži koristi dijalog `ZaduzenjeStudentaDijalogController`, isti koji radi i "Primi" s liste čekanja (bivši `PrimiDijalogController`). Student na listi čekanja ne može dobiti sobu s kartice, nego samo preko "Primi".
- `AutomatskiBackup` se pokreće pri startu (`AppContext.automatskiBackup()`). Bez podešenih Postavki (mysqldump, folder) samo upiše upozorenje u log svakih sat vremena i ništa ne ruši.
- Zaduženje gleda spol trenutnih stanara (`SmjestajDao.findSpoloviStanara`), ne `soba.tip`. `tipZa` ostaje samo kao stari prevod spola u tu kolonu.
- U dijalozima tekst s prelomom (`wrapText`) više se ne siječe u "…" (`minHeight="-Infinity"`), npr. upozorenje o dugu kod razduženja.
- `IntegracijaModulaIT`: jedan student prođe M-01 → M-03 → N-03 → N-04 → N-05 nad MySQL-om (lista čekanja, primi, uplata i dug, premještaj bez dupliranja mjeseca, razduženje, izvještaji "lista čekanja" i "smješteni" aktivni/svi, historija statusa).

Stanje Must zahtjeva (FR-01…FR-21) na dan 05.12.2026:

| Task | FR | Stanje |
| --- | --- | --- |
| E-01, E-02, E-03, E-04 | NFR, FR-01…03, FR-18, FR-20 | Done (PR #12, #15, #18, #21, #22) |
| N-01…N-06 | FR-04, FR-07…09, FR-12, FR-15, FR-18, FR-19 | Done (PR #13, #14, #19, #20, #23, #24) |
| M-01, M-02, M-03 | FR-05, FR-06, FR-10, FR-11, FR-14 | Done (PR #16, #17, #26) |
| M-04 Prenos | FR-13 | Done (ESK-30) |
| M-05 Dashboard + NOT pravila | FR-17, FR-18 | Done (ESK-31) |
| E-05 Custom upiti | FR-16 | Done (ESK-25) |
| E-06 Uvoz Excel + Pregled kao Excel | FR-21, FR-15 | Done (ESK-26, PR #36) |
| N-01 izbor AG u headeru | FR-04 | dogovoren izuzetak, uradjeno u ESK-32 (padajuca lista u headeru) |

Pravila freeze-a (od taga `v0.9.0`):
- Na `main` idu samo bugfixevi i dogovoreni izuzeci iz tabele iznad (rok 17.12.). Sve ostalo je Change Request (Z-02).
- Tag `v0.9.0` je anotirani tag na merge commitu ESK-38, napravljen kad je CI prošao:
  `git checkout main && git pull && git tag -a v0.9.0 -m "v0.9.0 feature freeze (M3)" && git push origin v0.9.0`.
  Tag pokreće `release.yml` (Windows zip + JAR na GitHub Release).
- Izuzeci koji uđu poslije taga idu u bugfix verziju `v0.9.x` istim postupkom, a `v1.0.0` ostaje za kraj F4.
- Poslije taga: milestone M3 u YouTracku, faza F3 Done.

#### Z-02 Rezerva CR (Emir)

- [ ] Odobreni Change Request-ovi u ova 2 dana

#### Z-05 Zaboravljena lozinka — nije u F3

**ESK-56, FR-24.** Could. Premjesteno u F6: radi se samo ako sekretarica zatrazi tokom odrzavanja. Checklist je tamo.

#### Z-03 Could Audit (Adnan)

**ESK-40.**

- [x] Migracija `V5__audit_log.sql` (tabela `audit_log`, redovi se samo dodaju)
- [x] AuditService + ekran "Historija promjena" (meni; nema uloga, vidi ga svaki prijavljeni korisnik po SRS §2.2)
- [x] Bilježenje u servisima + AuditIT

Napomene uz Z-03 (ESK-40):
- Servis dobija `Audit` kroz konstruktor (AppContext daje `auditService()`) i poslije promjene zove `audit.zabiljezi(akcija, podrucje, id, opis)` u istoj transakciji, pa poništena promjena ne ostavlja trag. Stari konstruktori koriste `Audit.NISTA`, pa postojeći testovi rade bez izmjena.
- Bilježi se: studenti (i fotografija), prijave (status, bodovi, izmjene), smještaj (zaduženje, premještaj, razduženje), uplate, sobe, akademske godine i cijena, korisnici i lozinke, prijava/odjava i neuspjele prijave, postavke, ručni backup i vraćanje backupa. Automatski backup i promjena teme se ne bilježe.
- Izmjena upisuje samo polja koja su se promijenila ("telefon: (prazno) → 061 123 456"), napomene samo kao "napomena izmijenjena". Lozinke se nikad ne upisuju.
- Greška pri upisu u historiju ne ruši posao (Could), samo ide u log aplikacije.
- Ekran: filter od/do, područje, korisnik, tekst u opisu; najnovije prvo, najviše 1000 redova.
- Vraćanje backupa vraća i historiju iz tog backupa; poslije toga se upiše red "Baza vraćena iz ...". Nova funkcija = novi `PodrucjeAudita`/`AkcijaAudita` po potrebi i poziv `audit.zabiljezi(...)` u servisu.

#### Z-04 Could PDF kartica (Emin)

**ESK-41.**

- [x] PDF s fotografijom + dugme u detaljima

Napomene uz Z-04 (ESK-41):
- Dugme "PDF kartica" je u zaglavlju kartice studenta, pored "Obriši studenta". Novi student ga nema dok se ne snimi. PDF uzima podatke iz baze, pa izmjena koja nije snimljena ne ide na karticu.
- Sadržaj (FR-23, UC-24): zaglavlje ustanove iz Postavki i datum, fotografija 35 × 47 mm gore desno (ili okvir "bez fotografije"), lični podaci, za stranog studenta državu, pasoš, program razmjene i boravak, pa za aktivnu AG prijavu, smještaj (sve sobe, i prije premještaja), uplate po mjesecima s dugom na danas i historiju statusa. Sekcija bez podataka ima jednu rečenicu umjesto prazne tabele.
- A4 uspravno, isti font (Liberation Sans) i sive tabele kao izvještaji (D-07). Obična kartica stane na jednu stranu; duža ide dalje, zaglavlje tabele se ponavlja, a u podnožju svake strane je ime studenta i "Strana X od Y".
- Kolona "Uplaćeno" piše isto što i tab Uplate ("0,00 (neplaćeno)", "nije dospjelo"). Ako AG nema cijenu, kartica se ipak napravi, samo bez uplata.
- Snimanje ide istim putem kao izvoz izvještaja: `IzvozFajla.snimi(...)` (FileChooser s nazivom `Kartica_Prezime_Ime_datum.pdf`, posljednji folder, rad u pozadini, obavijest "Kartica je snimljena") i `SnimanjeFajla` (privremeni fajl pa zamjena, poruka kad je fajl otvoren u drugom programu). Oba sam izdvojio iz `IzvozFajla`/`IzvjestajService`, pa izvještaji rade kao i prije.
- Kod: `KarticaStudentaService.pripremi(studentId)` skuplja `KarticaStudenta` iz postojećih servisa (bez novih tabela i upita), `KarticaStudentaPdf` crta PDF. Testovi: `KarticaStudentaServiceTest` (10, čita tekst iz PDF-a) i `KarticaStudentaIT`.

---

### F4 Testiranje (Due 23.12.)

#### T-01 CI + sigurnosni smoke (Emir)

- [ ] Svi automatski testovi zeleni
- [ ] Bez logina nema podataka; SQL injection smoke na pretrazi/custom

#### T-02 Rucni test platforma (Emir)

- [ ] Auth, korisnici, postavke, custom upiti, uvoz Excel

#### T-03 Rucni test studenti (Emin)

- [ ] Studenti, strani, lista cekanja, prenos, dashboard

#### T-04 Rucni test smjestaj/finansije (Adnan)

- [ ] Sobe, smjestaj, uplate, izvjestaji, backup
- [ ] Instalacija zip na cistom Windowsu
- [ ] Probni uvoz anonimiziranog Excel-a (brojke)

#### T-05 UAT + bugovi (Emir)

- [ ] Demo klijentu; Bug/CR issue-i; ispravke

#### T-06 Test izvjestaj + v1.0.0-rc1 (Emin/Emir)

- [ ] Kratki test izvjestaj
- [ ] Tag `v1.0.0-rc1` (M4)

---

### F5 Isporuka (Due 28.12.)

#### R-01 Release v1.0.0 (Emir)

- [ ] Verzija u pom + CHANGELOG
- [ ] Tag v1.0.0 + GitHub Release (zip + JAR) M5

#### R-02 Uputstvo instalacije (Adnan)

- [ ] MySQL, baza, config.properties, prvo pokretanje, uvoz Excel-a

#### R-03 Korisnicko uputstvo (Emin)

- [ ] Screenshotovi + opis aplikacije / use case final

#### R-04 Dokumentacija metoda + CI + ER/UML (Emir + Adnan)

- [ ] Waterfall + YouTrack board/Gantt
- [ ] CI/CD opis + link Release
- [ ] ER/UML uskladjeni s kodom

#### R-05 Finalni PDF + prezentacija (Emin + Adnan)

- [ ] Spojeni dokument
- [ ] Slajdovi + demo scenario

---

### F6 Odrzavanje (Due 31.12.)

#### Z-05 Could: Zaboravljena lozinka + mail (Emir) — FR-24

**ESK-56.** Samo ako sekretarica to zatrazi u ovoj fazi. Inace se ne radi i nije dio v1.0.0. Sema je vec spremna (`privremena_lozinka_do`, SMTP kljucevi u `postavka`); to nije razlog da se krene prije zahtjeva.

- [ ] Link na login: Zaboravljena lozinka?
- [ ] Unos e-maila naloga; ista poruka bez obzira postoji li nalog
- [ ] Slanje privremene lozinke / reset uputa na e-mail sekretarice (SMTP iz postavki)
- [ ] Forsirana promjena lozinke nakon prijave s privremenom
- [ ] Unit/smoke test gdje je moguce (mock mail)

#### O-01 Bugovi / v1.0.1 (Emir)

- [ ] Pracenje Bug issue-a; patch release po potrebi

#### O-02 Generalna proba (Adnan)

- [ ] Proba prezentacije s timom

#### O-03 Zatvaranje (Emir)

- [ ] Svi issue-i Done/Obsolete
- [ ] Finalni YouTrack export

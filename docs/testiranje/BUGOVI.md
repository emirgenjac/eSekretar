# Bugovi za ispravku (F4)

Lista nađena tokom testiranja `v0.9.1`. Novi bug dodaj na kraj, sljedećim brojem. Ne briši stavku kad se popravi: označi je sa `[x]`.

## 1. Obavijesti se otvaraju pored zvona i izlaze iz ekrana

- [x] Klik na zvono otvara malu listu (`ListView` 380×240) zalijepljenu ispod dugmeta. Duga obavijest širi taj prozor udesno. Horizontalni scroll pomjera cijeli prozor obavijesti, ne samo tekst unutra.

**Očekivano:** jedan prozor na sredini ekrana, sa svim obavijestima. Tekst ostaje unutar prozora. Skrol pomjera samo listu. Svaka obavijest se može obrisati, a prozor se zatvara dugmetom Zatvori.

**Gdje:** `MainController.onObavijesti` otvara `ObavijestiDijalogController`. Brisanje ide kroz `NotifikacijaService.obrisi`.

## 2. Custom upit nema horizontalni scroll

- [x] Kad je odabrano više kolona, tabela ih stisne u širinu prozora. Nema horizontalnog scrolla. Jedini način da se vidi sadržaj je ručno širenje kolona.

**Očekivano:** horizontalni scroll. Svaka kolona je široka bar koliko najduži unos u njoj (i naslov kolone).

**Gdje:** `custom-upit.fxml` koristi `CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN`. Kolone u `CustomUpitController` nemaju širinu po sadržaju.

## 3. PDF custom upita izlazi van stranice

- [x] Izvoz PDF stavlja sve kolone u jednu tabelu na A4 položeno. Kad ih je više, tabela ide udesno i dio kolona se ne vidi.

**Očekivano:** kolone koje ne stanu idu u sljedeći dio PDF-a. Svaki dio staje na stranicu, tekst ostaje u ćeliji, a prva kolona se ponavlja da se red prepozna.

**Gdje:** `CustomUpitService.zaIzvoz` uključuje `dijeliKolone()`. `PdfExporter` slaže dijelove.

## 4. Provjera PDF formata custom upita sa sekretaricom

- [ ] Trenutni PDF dijeli širok upit na dijelove stranice (A4 položeno, „Dio i od n“, prva kolona se ponavlja). Pitati sekretaricu da li joj ovakav format odgovara prije nego što se smatra konačnim.

## 5. Iznos "1.500" se snima kao 1,50 KM

- [x] Unos cijene ili uplate "1.500" ili "2.000" (tačka kao razdvajanje hiljada) snima se kao 1,50 odnosno 2,00 KM, bez greške. Cijena aktivne AG se poslije ne može ispraviti. Prolaze i "1e3" i "+165".

**Očekivano:** "1.500" je 1500,00 KM. Tačka iza koje slijede tačno tri cifre je razdvajanje hiljada (1.500, 1.165,50), a tačka s jednom ili dvije cifre je decimalna (165.5). Prihvataju se samo brojevi oblika 165, 165,00, 1.500, 1.165,50 i 165.5, uz opcionalno "KM" na kraju. Sve ostalo ("1e3", "+165", "1.5000") daje poruku da iznos nije ispravan broj.

**Gdje:** `UnosFormat.parseIznos` sada provjerava oblik broja prije pretvaranja (testovi u `UnosFormatTest`). Koriste ga ekran cijene (N-01) i unos uplate (N-04).

## 6. Uplata različita od cijene mjeseca

- [x] Uplata može biti bilo koji iznos od 0,01 do 9.999,99 KM. Uplata od 1 KM daje mjesec PLAĆENO (ćelija nije crvena) i gasi obavijest o neplaćenom mjesecu, a dug ostaje. Preplata od 9.999,99 za X daje negativan dug, pa student nije na Dugovanjima iako su XI i XII crveni. Dashboard, obavijest i Dugovanja tada pokazuju različite brojeve.

**Očekivano:** bez rata (SRS): uplata za mjesec mora biti tačno cijena AG prijave. Drugi iznos se odbija s porukom koja kaže cijenu.

**Gdje:** `UplataService` (evidentiraj i izmijeni) sada odbija iznos različit od cijene AG prijave, s porukom "Uplata za XI mora biti tačno 165,00 KM ...". `ObracunUplata` mjesec označava PLAĆENO tek kad uplata pokrije cijenu, pa stara manja uplata ostaje crvena. Isto pravilo važi i za uvoz uplata iz Excela. Testovi u `UplataServiceTest`, `ObracunUplataTest` i `UplataDaoIT`.

## 7. Nepostojeći datum se tiho ispravlja

- [x] Ručno upisan "31.02.2027" postaje 28.02.2027, a "31.04.2027" postaje 30.04.2027, bez greške. "1.10.2026" (bez nule) se odbija kao prazan datum.

**Očekivano:** nepostojeći datum daje poruku da datum nije ispravan. Dan i mjesec se mogu upisati i bez nule.

**Gdje:** `UnosFormat.datumConverter` sada čita datum strogo (ResolverStyle.STRICT), dan i mjesec s nulom ili bez nje. Neispravan tekst ostaje u polju kad ono izgubi fokus (`UnosFormat.postaviDatum`), pa forma javlja da datum nije ispravan umjesto da ga tiho obriše. Forme akademske godine sada javljaju neispravan datum početka, završetka i odluke.

## 8. Akademska godina nema razumne granice

- [x] Mogu se napraviti AG 1900/1901 i 9998/9999, AG od jednog dana i AG koja obuhvata avgust i septembar (29.02.2028 – 28.02.2029). AG koja počinje 10.01.2031. dobije naziv 2031/2032 i tako blokira pravu AG 2031/2032.

**Očekivano:** AG počinje u avgustu, septembru ili oktobru i završava sljedeće godine, najkasnije 31.07. Godina početka je od 2000. do pet godina poslije tekuće. Inače dijalog javlja grešku kod datuma.

**Gdje:** `AkademskaGodinaService.validiraj` provjerava mjesec i godinu početka i kraj AG. `AkademskaGodina.nazivZa` datumu od januara do jula daje naziv prethodne AG.

## 9. Dvije AG s preklapajućim periodom nastanu istovremeno

- [x] Kad se dvije AG kreiraju u isto vrijeme, obje prođu provjeru preklapanja (test: 2042/2043 i 2043/2044 se preklapaju od februara do oktobra 2043).

**Očekivano:** druga AG dobije poruku da se period preklapa ili da AG s tim nazivom već postoji.

**Gdje:** `AkademskaGodinaService.upisi` sada u transakciji zaključa sve AG (`AkademskaGodinaDao.zakljucajSve`) prije provjere, pa druga AG čeka prvu i vidi je. Test: `AkademskaGodinaParalelnoIT`.

## 10. Uplata unaprijed ostaje poslije ranijeg razduženja

- [x] Student plati VI unaprijed, pa bude razdužen 31.10. Uplata za VI ostaje PLAĆENO, dug je -165,00 KM i nigdje se ne vidi da novac treba vratiti.

**Očekivano:** razduženje upozori da postoje uplate za mjesece poslije razduženja. Matrica i Dugovanja pokazuju preplatu. Popravljeno: dijalog razduženja upozori na uplate za mjesece poslije izabranog datuma (prvi klik na Razduži samo prikaže upozorenje ako ga još nije bilo). Takav mjesec je "za povrat": u Matrici je ljubičast, a u Dugovanjima je student s oznakom "povrat VI" (i kad je uključeno "samo aktivni"). Isto se vidi na kartici studenta i u PDF kartici. Preplata nestaje kad se uplata obriše.

**Gdje:** `RazduzenjeDijalogController`, `ObracunUplata` (stanje `ZA_POVRAT`), `KarticaUplata`, `UplataService.getZaPovrat`, `UplateController`.

## 11. Uplata i razduženje istovremeno

- [x] Kad se uplata za XII i razduženje sa 31.10. pokrenu u isto vrijeme, oba prođu. Ostaje uplata za mjesec u kojem student nije bio u domu.

**Očekivano:** jedno od ta dva čeka drugo. Uplata za XII se odbija jer student nije bio u domu.

**Gdje:** `UplataService.evidentiraj` i zaduženje, premještaj i razduženje u `SmjestajService` prvo zaključaju red prijave (`PrijavaService.zakljucajZaIzmjenu`, `SELECT ... FOR UPDATE OF p`), pa tek onda čitaju smještaj. Test: `UplataRazduzenjeParalelnoIT`.

## 12. Paralelna zaduženja probijaju kapacitet sobe i pravilo M/Ž

- [x] Kad se ista soba zaduži iz dva mjesta u isto vrijeme, oba zaduženja prođu. Soba bude prepunjena (4/2, 3/1) ili u njoj budu i muškarci i žene. Isto važi za premještaj.

**Očekivano:** drugo zaduženje (ili premještaj) čeka prvo i odbija se ako soba više nema mjesta ili u njoj stanuje drugi spol. Transakcije rade na READ COMMITTED, pa provjera poslije zaključavanja sobe vidi ono što je druga transakcija upravo snimila.

**Gdje:** `TransactionManager.inTransaction` postavlja READ COMMITTED (prije je MySQL REPEATABLE READ zadržavao stari snimak i poslije `sobaDao.zakljucajZaIzmjenu`). Test: `SmjestajParalelnoIT`.

## 13. Dijalozi smještaja biraju po tipu sobe, a ne po spolu stanara

- [x] Sobe → Zaduži studenta nudi samo studente čiji spol odgovara tipu sobe, pa se studentica ne može zadužiti u praznu "mušku" sobu. Premještaj nudi samo sobe istog tipa, i to i one u kojima stanuje drugi spol. Kartica studenta → Zaduži sobu nudi "muške" sobe u kojima stanuje žena (zaduženje onda padne), a ne nudi prazne sobe drugog tipa. Tekst "spol = tip sobe" je zastario.

**Očekivano:** svi dijalozi prate pravilo iz ESK-26: prazna soba je za oba spola, a soba sa stanarima samo za njihov spol.

**Gdje:** `SmjestajService.getKandidati(godina, soba)` ponovo pročita sobu i nudi oba spola za praznu sobu, a samo spol stanara za zauzetu. Premještaj i Zaduži sobu s kartice koriste `SobaService.getSlobodneSobe(Spol)`. `PopunjenostSobe.prima` ne prima nikoga u sobu u kojoj su oba spola. Tekstovi u dijalozima i u `student-forma.fxml` više ne pominju tip sobe.

## 14. Matrica uplata odsiječe iznose, a banner pomjera ekran

- [x] Pri podrazumijevanoj veličini prozora matrica odsiječe i obične iznose ("165,00" se vidi kao "16…", zbir kao "1.65…"). Banner (fotografije, lista čekanja) se sam pojavljuje i nestaje i svaki put pomjeri ekran za 32–48 px, pa klik pogodi pogrešno dugme. Dugmad "Premj…" i "Razd…" u detaljima sobe su odsječena.

**Očekivano:** iznosi se vide cijeli, banner ne pomjera sadržaj ispod sebe, tekst na dugmadima se vidi.

**Gdje:** `UplateController` + nova `CelijaPunogTeksta`: kolona matrice je uvijek široka koliko najduži iznos (i zbir), a kad sve ne stane, matrica dobije horizontalni scroll. `main.fxml` / `MainController.toast`: obavijest lebdi u donjem desnom uglu iznad ekrana i ne pomjera sadržaj. `SobaDetaljiController` / `soba-detalji.fxml`: dugmad Premjesti/Razduži se ne skupljaju i vide se sva 3 stanara; isto za dugmad na pregledu soba (`sobe-pregled.fxml`).

## 15. Bez postavki backupa nema nikakve obavijesti

- [x] Na svježoj instalaciji folder backupa i putanja do mysqldump nisu postavljeni. Automatski backup tada nikad ne radi, a u zvoncetu nema ni "backup nije uspio" ni "još nije napravljen nijedan backup". Greška ide samo u log, a vidi se tek kad se otvori ekran Backup.

**Očekivano:** obavijest u zvoncetu da backup nije podešen ili da još nije napravljen.

**Gdje:** `BackupPostavke.nepodeseno` kaže šta od foldera i mysqldump nedostaje. `BackupNotifikacijaPravilo.provjeri` tada objavljuje "Backup nije podešen: ..." u zvoncu, a `AutomatskiBackup.provjeri` preskače backup umjesto da padne. Obavijest se pojavi pri prvoj provjeri, minut nakon pokretanja (testovi u `BackupNotifikacijaPraviloTest` i `AutomatskiBackupTest`).

## 16. Matrica uplata se raspadne poslije snimljene uplate

- [x] Poslije svake snimljene uplate kolona R.BR. zauzme cijelu širinu matrice, a ime, soba i mjeseci se skupe na par piksela. Ostaje tako dok se ne ode na drugi ekran i vrati.

**Očekivano:** matrica poslije uplate izgleda isto kao prije.

**Gdje:** `UplateController.napraviKoloneMatrice` je kolone dodavao jednu po jednu dok je tabela prikazana, pa je `CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN` prvoj koloni dao cijelu širinu. Sada se sve kolone postavljaju odjednom (`getColumns().setAll`).

## 17. Fajl s budućim datumom zaustavi automatski backup

- [x] Ako se u folderu backupa nađe fajl s datumom iz budućnosti u imenu (npr. kopiran s računara s pogrešnim satom), automatski backup i upozorenje o starom backupu stanu do tog datuma. Ekran Backup pokazuje "sljedeći automatski" u toj budućnosti.

**Očekivano:** fajl iz budućnosti se ne uzima kao posljednji backup (ili se uzima vrijeme fajla), pa automatski backup radi normalno.

**Gdje:** `BackupService.posljednjiBackup` (vrijeme iz imena fajla), `AutomatskiBackup.potreban`, `BackupNotifikacijaPravilo`.

## 18. Odsječen natpis u razduženju i pogrešno dugme nazad

- [x] U dijalogu razduženja natpis "Datum razduženja" je odsječen ("Datum razduženj…"). "Otvori studenta" iz dijaloga za ministarstvo (Izvještaji) otvori karticu čije dugme nazad vodi na Studente, a ne nazad na Izvještaje.

**Očekivano:** natpis se vidi cijeli; nazad s kartice vraća na Izvještaje.

**Gdje:** `razduzenje-dijalog.fxml`, `IzvjestajiController` / `MainController.prikaziStudenta`.

## 19. Razduženje prima datum u budućnosti

- [x] Razduženje (i premještaj) prima datum poslije današnjeg. Student odmah postaje ISELJEN i mjesto u sobi se oslobodi, a obaveza mu teče do tog budućeg datuma. Razduženje se unosi samo na dan stvarnog iseljenja.

**Očekivano:** datum razduženja i premještaja ne može biti poslije današnjeg. Poruka kaže današnji datum, a kalendar u oba dijaloga ne nudi buduće dane. Uvoz Excela razdužene iz AG koja još traje razduži s današnjim datumom umjesto kraja AG.

**Gdje:** `SmjestajService.razduzi` i `premjesti` provjeravaju i da datum nije poslije današnjeg (testovi u `SmjestajServiceTest`). `RazduzenjeDijalogController`, `PremjestajDijalogController` (`UnosFormat.bezBuducihDana`), `ExcelUvozService`.

## 20. Dugmad u potvrdama su na engleskom

- [x] Potvrde i obavijesti (npr. prvi korak vraćanja backupa, potvrde preko `AlertUtil`) imaju dugmad "Cancel" i "OK", a neki dijalozi "Cancel" ili "Close".

**Očekivano:** sva dugmad su na bosanskom ("U redu", "Odustani", "Zatvori").

**Gdje:** `AlertUtil` ima dugmad `U_REDU`, `ODUSTANI`, `ZATVORI` i metodu `alert(...)` koja ih stavlja umjesto JavaFX zadanih. Koriste ih `AlertUtil.confirm/info/warn/error`, `BackupController` (prva potvrda vraćanja, obavijest o završenom vraćanju, greška) i dijalozi u `AkademskeGodineController`, `KorisniciController`, `UplateController`.

## 21. Ekran Backup bez podešenog foldera iskače grešku

- [x] Na svježoj instalaciji (folder backupa nije podešen) svako otvaranje ekrana Backup iskoči prozor s greškom "Folder backupa nije postavljen u Postavkama.", a prozor ima naslov "Error" na engleskom. Poslije neuspjelog "Napravi backup sada" iskoče dva prozora.

**Očekivano:** ekran se otvori bez iskačućeg prozora i na sebi kaže da backup nije podešen i gdje se podešava. Prozori s greškom imaju naslov na bosanskom.

**Gdje:** `BackupController` (osvježavanje liste i `greska`), `ui/AlertUtil`.

## 22. Custom upit ne stane u početni prozor

- [x] Pri početnoj veličini prozora (1100x700) dugmad su odsječena ("Pokr…", "Sačuvaj šab…", "Uči…", "Obriši šabl…"), a s dva filtera tabela rezultata nema mjesta: vidi se samo zaglavlje i "Redova: 5".

**Očekivano:** dugmad se vide cijela, a rezultat ima mjesta za redove i kad je prozor mali (kolone i filteri se tada skrolaju).

**Gdje:** `custom-upit.fxml`.

## 23. Prazna tabela uvoza piše "No content in table"

- [x] Na ekranu Uvoz Excel prazna tabela prije učitavanja fajla piše "No content in table" na engleskom.

**Očekivano:** poruka na bosanskom, npr. "Odaberite fajl i kliknite „Učitaj i pregledaj“."

**Gdje:** `uvoz-excel.fxml`.

## 24. Dva korisnika istovremeno deaktiviraju jedan drugog

- [x] Kad dva prijavljena korisnika u isto vrijeme deaktiviraju jedan drugog (a drugih aktivnih naloga nema), obje izmjene prođu i ne ostane nijedan aktivan nalog. Niko se više ne može prijaviti.

**Očekivano:** uvijek ostaje bar jedan aktivan nalog; druga izmjena dobije poruku "Mora ostati bar jedan aktivan nalog."

**Gdje:** `KorisnikService.sacuvaj` (provjera i izmjena nisu u istoj transakciji, nema zaključavanja).

## 25. Obavijest "Neplaćen prethodni mjesec" se vraća poslije svake uplate

- [x] Poslije svake snimljene uplate obavijest "Neplaćen prethodni mjesec" se ponovo objavi i iskoči toast, i kad ju je sekretarica obrisala ili pročitala, i kad uplata nema veze s tim mjesecom (spisak dužnika se nije promijenio).

**Očekivano:** obavijest se ponovo objavi samo kad se spisak promijeni; obrisana ili pročitana obavijest s istim tekstom se ne vraća.

**Gdje:** `UplataService.provjeriNeplacenPrethodniMjesec`.

## 26. Upozorenje o starom backupu iskače svaki sat

- [x] Upozorenje "Backup" (nije podešen, nema backupa, posljednji je star N dana) se objavljuje sa toastom pri svakoj provjeri automatskog backupa, svakih sat vremena, i vraća se i kad je obrisano. Poslije ručnog backupa upozorenje ostaje do sljedeće provjere (do 1 h).

**Očekivano:** ista poruka se ne objavljuje ponovo; poslije ručnog backupa ili vraćanja backupa upozorenje se odmah osvježi.

**Gdje:** `BackupNotifikacijaPravilo`, `AutomatskiBackup`, `BackupController`.

## 27. Log se ne piše (logs/esekretar.log ne nastaje)

- [x] Aplikacija ne pravi `logs/esekretar.log`, ni na Windowsu (zip v0.9.1) ni u razvoju. Pri pokretanju SLF4J javlja "Failed to load class org.slf4j.impl.StaticLoggerBinder" i prelazi na NOP, pa se greške nigdje ne zapisuju.

**Uzrok:** HikariCP povuče `slf4j-api` 1.7.36, a Maven ga izabere umjesto 2.0.x koju traži logback 1.5.18.

**Očekivano:** log se piše u `logs/esekretar.log` kako je podešeno u `logback.xml`.

**Gdje:** `pom.xml`.

## 28. Jedna pogrešna uplata zaustavi cijeli uvoz Excela

- [x] Ako je kod jednog studenta u Excelu iznos drugačiji od cijene akademske godine (npr. 100 umjesto 165 KM), ili je uplata upisana za mjesec kad student nije bio u domu, ne uveze se niko. Pregled prije uvoza za taj red piše "OK", a poruka pri uvozu ne kaže koji je red i student.

**Očekivano:** pogrešna uplata je greška tog reda i vidi se već u pregledu. Pri uvozu se preskoči samo ta uplata, a student, njegove ostale uplate i svi drugi redovi se uvezu.

**Gdje:** `ExcelUvozService.provjeriUplate`, `ExcelRed`, `UplataService.getCijena`. Provjereno u `ExcelUvozServiceTest`.

## 29. Kolona DUG u matrici uplata nestane poslije unosa uplate

- [x] Kad matrica ima više redova nego što stane na ekran, poslije unosa uplate iznosi u koloni DUG odu desno ispod trake za pomjeranje i ne vide se. Isto se, malo manje, desi i kad se uključi ili isključi "samo dužnici". Vrati se tek kad se ekran Uplate ponovo otvori iz menija.

**Uzrok:** kolone se prošire tek dok se ćelije crtaju, a ostale se poslije toga ne smanje, pa zbir širina pređe vidljivu širinu tabele.

**Očekivano:** kolona DUG se vidi cijela i poslije unosa uplate i poslije promjene filtera.

**Gdje:** `CelijaPunogTeksta.uklopiKolone`. Provjereno u `RasporedProzoraTest`.

## 30. Poruka o grešci u unosu uplate sakrije dugmad

- [x] Kad se u "Unos uplate" upiše pogrešan iznos (npr. 100), pokaže se poruka o grešci, ali prozor ostane iste visine, pa su dugmad "Snimi i novi", "Otkaži" i "Snimi uplatu" odsječena ili se uopšte ne vide.

**Očekivano:** prozor se poveća za poruku i sva dugmad se vide. Kad poruka nestane, vrati se na početnu visinu.

**Gdje:** `ProzorDijaloga.pratiPoruke`, `UnosUplateDijalogController`. Provjereno u `RasporedProzoraTest`.

## 31. Poruka o grešci odsiječe dugmad i u drugim prozorima

- [x] U "Primi i zaduži sobu" klik na "Primi i zaduži sobu" bez izabrane sobe pokaže poruku "Izaberite sobu.", ali prozor ostane iste visine, pa je donji dio dugmadi odsječen. Isto se desi u zaduženju, premještaju i razduženju, a uz dužu poruku i u "Nova soba" i "Odbij".

**Očekivano:** prozor se poveća za poruku i sva dugmad se vide.

**Gdje:** `ProzorDijaloga.pratiPoruke`, pozvano u svim prozorima s porukom o grešci. Provjereno u `RasporedProzoraTest`.

## 32. Uvoz Excela cijeli stane i zbog ugovora, sobe ili datuma jednog studenta

- [x] Ako u Excelu jedan student ima broj ugovora koji već postoji u bazi za tu akademsku godinu, sobu koja nije u upotrebi, ili je razdužen a datum zaduženja mu je poslije današnjeg dana, ne uveze se niko. Pregled prije uvoza za taj red piše "OK".

**Očekivano:** to je greška tog reda i vidi se već u pregledu. Student se uveze bez broja ugovora, odnosno bez sobe i uplata, a svi drugi redovi se uvezu cijeli.

**Gdje:** `ExcelUvozService.validiraj` i `provjeriSobu`, `PrijavaService.postojiUgovor`. Provjereno u `ExcelUvozServiceTest`.

## 33. Iseljeni student se uveze bez sobe i uplata ako mu je soba kasnije popunjena

- [x] U Excelu je student u sheetu "razduzeni", a njegovu sobu su poslije popunili drugi iz sheeta "aktivni". Pregled prijavi "soba je puna" (ili "u sobi je drugi spol"), pa se iseljeni uveze bez sobe i bez uplata.

**Očekivano:** iseljeni ne zauzima mjesto onima koji su sada u sobi. Uveze se sa svojom sobom i uplatama, i vodi se kao razdužen.

**Gdje:** `ExcelUvozService.uvezi` (razduženi se uvoze prvi) i `validiraj`. Provjereno u `ExcelUvozServiceTest`.

## 34. Izmjene na tabu Prijava nestanu kad se klikne "Snimi" u zaglavlju

- [x] Na kartici studenta se na tabu Prijava upiše npr. broj ugovora, pa se klikne "Snimi" gore desno umjesto "Snimi prijavu". Piše "Student je snimljen.", a upisani ugovor nestane.

**Očekivano:** "Snimi" snimi i studenta i izmijenjenu prijavu. Ako prijava nije ispravna, ne snima se ništa, a upisano ostaje na formi uz poruku šta ne valja.

**Gdje:** `StudentFormaController.onSnimi`. Provjereno u `EkraniStudenataTest`.

## 35. Na kartici studenta se vidi samo prva greška

- [x] Prazan "Novi student" pa "Snimi": vidi se samo "Prezime je obavezno polje....", a greške za ime, spol i JMBG su odsječene.

**Očekivano:** vide se sve greške, svaka u svom redu.

**Gdje:** `student-forma.fxml` (`lblPoruka`). Provjereno u `EkraniStudenataTest`.

## 36. Redni broj nestane u listi studenata poslije filtera

- [x] Na ekranu Studenti se nešto upiše u pretragu, pa se pretraga obriše. Dio redova onda nema broj u koloni R.br.

**Očekivano:** svaki red ima redni broj i poslije svake promjene filtera.

**Gdje:** `StudentiController.napraviKolone`. Provjereno u `EkraniStudenataTest`.

## 37. Dugmad na Prenosu izlaze iz početnog prozora

- [x] U prozoru početne veličine (1100x700) je dugme za nastavak na dnu ekrana Prenos odsječeno. Natpisi "Iz AG", "U AG" i "samo primljeni i iseljeni" su skraćeni na "...".

**Očekivano:** sva tri koraka stanu u početni prozor i natpisi se vide cijeli.

**Gdje:** `prenos.fxml`, `PrenosController` (opis i opcije se vide samo u prvom koraku). Provjereno u `EkraniStudenataTest`.

## 38. Skraćen tekst na dashboardu, u historiji statusa i u koloni Kanton

- [x] Na karticama dashboarda piše "za muškarce 215 · za že..." i "boravak uredan (30 d...". U historiji statusa se ne vidi vrijeme promjene, a naslov kolone Kanton je "Kant...".

**Očekivano:** tekst se vidi cijeli i u početnom prozoru.

**Gdje:** `dashboard.fxml`, `student-forma.fxml`, `StudentiController`. Provjereno na pokrenutoj aplikaciji.

## 39. Engleski tekst u izmjeni bodova i u kalendaru

- [x] Prozor za izmjenu bodova na listi čekanja ima dugmad "OK" i "Cancel". Na Windowsu na engleskom je i kalendar u poljima za datum na engleskom ("October", "Sun", "Mon").

**Očekivano:** "U redu" i "Odustani", a kalendar na bosanskom na svakom računaru (NFR-03).

**Gdje:** `ListaCekanjaController.urediBodove`, `Main.main`. Dugmad su provjerena u `EkraniStudenataTest`, kalendar na pokrenutoj aplikaciji.

## 40. Poruka o grešci odsiječe dugmad u promjeni lozinke

- [x] Korisnici, "Promijeni moju lozinku...", pa "Sačuvaj" s praznim poljima: vidi se samo prva greška, a dugmad su odsječena.

**Očekivano:** prozor se poveća za poruku, vide se sve greške i oba dugmeta.

**Gdje:** `KorisniciController.onMojaLozinka`, `PromjenaLozinkeController.pratiVisinu`. Provjereno na pokrenutoj aplikaciji.

## 41. Lista studenata nema filter po godini studija

- [x] FR-14 traži pretragu i po godini, a na mockupu D05-01 je filter "Godina: sve". Na ekranu Studenti ga nema.

**Očekivano:** filter po godini studija, s godinama koje postoje u prijavama.

**Gdje:** `StudentFilter.godinaStudija`, `StudentiController`, `studenti.fxml`. Provjereno u `StudentFilterTest`.

## 42. Nejasna poruka kad je putanja do mysqldump pogrešna

- [x] U Postavkama se upiše putanja do mysqldump koja ne postoji, pa se na ekranu Backup klikne "Napravi backup sada". Piše "Backup nije uspio: Cannot run program ... error=2, No such file or directory".

**Očekivano:** poruka na bosanskom kaže koji se program ne može pokrenuti i da treba provjeriti putanju u Postavkama (TC-FR19-05).

**Gdje:** `BackupService.napraviBackupBezZakljucavanja` i `pokreniMysql`, `SistemskiProcessRunner`. Provjereno u `BackupServiceTest` i na pokrenutoj aplikaciji.

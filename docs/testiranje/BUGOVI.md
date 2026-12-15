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

- [ ] Unos cijene ili uplate "1.500" ili "2.000" (tačka kao razdvajanje hiljada) snima se kao 1,50 odnosno 2,00 KM, bez greške. Cijena aktivne AG se poslije ne može ispraviti. Prolaze i "1e3" i "+165".

**Očekivano:** "1.500" je 1500,00 KM. Prihvataju se samo brojevi oblika 165, 165,00, 1.165,50 i 165.5. Sve ostalo daje poruku da iznos nije ispravan broj.

**Gdje:** `UnosFormat.parseIznos` tačku bez zareza uvijek čita kao decimalni zarez. Koriste ga ekran cijene (N-01) i unos uplate (N-04).

## 6. Uplata različita od cijene mjeseca

- [ ] Uplata može biti bilo koji iznos od 0,01 do 9.999,99 KM. Uplata od 1 KM daje mjesec PLAĆENO (ćelija nije crvena) i gasi obavijest o neplaćenom mjesecu, a dug ostaje. Preplata od 9.999,99 za X daje negativan dug, pa student nije na Dugovanjima iako su XI i XII crveni. Dashboard, obavijest i Dugovanja tada pokazuju različite brojeve.

**Očekivano:** bez rata (SRS): uplata za mjesec mora biti tačno cijena AG prijave. Drugi iznos se odbija s porukom koja kaže cijenu.

**Gdje:** `UplataService.validiraj` (evidentiraj i izmijeni) ne poredi iznos s cijenom AG. `ObracunUplata` mjesec s bilo kojom uplatom označava PLAĆENO.

## 7. Nepostojeći datum se tiho ispravlja

- [ ] Ručno upisan "31.02.2027" postaje 28.02.2027, a "31.04.2027" postaje 30.04.2027, bez greške. "1.10.2026" (bez nule) se odbija kao prazan datum.

**Očekivano:** nepostojeći datum daje poruku da datum nije ispravan. Dan i mjesec se mogu upisati i bez nule.

**Gdje:** `UnosFormat.datumConverter` koristi `dd.MM.yyyy.` s podrazumijevanim ResolverStyle.SMART.

## 8. Akademska godina nema razumne granice

- [ ] Mogu se napraviti AG 1900/1901 i 9998/9999, AG od jednog dana i AG koja obuhvata avgust i septembar (29.02.2028 – 28.02.2029). AG koja počinje 10.01.2031. dobije naziv 2031/2032 i tako blokira pravu AG 2031/2032.

**Očekivano:** AG počinje u avgustu, septembru ili oktobru i završava najkasnije 31.07. sljedeće godine. Godina je u razumnom rasponu.

**Gdje:** `AkademskaGodinaService.validiraj` i `AkademskaGodina.nazivZa`.

## 9. Dvije AG s preklapajućim periodom nastanu istovremeno

- [ ] Kad se dvije AG kreiraju u isto vrijeme, obje prođu provjeru preklapanja (test: 2042/2043 i 2043/2044 se preklapaju od februara do oktobra 2043).

**Očekivano:** druga AG dobije poruku da se period preklapa.

**Gdje:** `AkademskaGodinaService.upisi` čita sve AG bez zaključavanja. Baza ne čuva preklapanje.

## 10. Uplata unaprijed ostaje poslije ranijeg razduženja

- [ ] Student plati VI unaprijed, pa bude razdužen 31.10. Uplata za VI ostaje PLAĆENO, dug je -165,00 KM i nigdje se ne vidi da novac treba vratiti.

**Očekivano:** razduženje upozori da postoje uplate za mjesece poslije razduženja. Matrica i Dugovanja pokazuju preplatu.

**Gdje:** `RazduzenjeDijalogController` (upozorenje o dugu), `ObracunUplata`.

## 11. Uplata i razduženje istovremeno

- [ ] Kad se uplata za XII i razduženje sa 31.10. pokrenu u isto vrijeme, oba prođu. Ostaje uplata za mjesec u kojem student nije bio u domu.

**Očekivano:** jedno od ta dva čeka drugo. Uplata za XII se odbija jer student nije bio u domu.

**Gdje:** `UplataService.evidentiraj` ne zaključava prijavu ni smještaj.

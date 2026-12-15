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

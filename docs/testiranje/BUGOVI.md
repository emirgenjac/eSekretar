# Bugovi za ispravku (F4)

Lista nađena tokom testiranja `v0.9.1`. Novi bug dodaj na kraj, sljedećim brojem. Ne briši stavku kad se popravi: označi je sa `[x]`.

## 1. Obavijesti se otvaraju pored zvona i izlaze iz ekrana

- [ ] Klik na zvono otvara malu listu (`ListView` 380×240) zalijepljenu ispod dugmeta. Duga obavijest širi taj prozor udesno. Horizontalni scroll pomjera cijeli prozor obavijesti, ne samo tekst unutra.

**Očekivano:** jedan prozor na sredini ekrana, sa svim obavijestima. Tekst ostaje unutar prozora. Skrol pomjera samo listu.

**Gdje:** `MainController.onObavijesti` pravi `Popup` i poziva `popup.show` na koordinatama zvona.

## 2. Custom upit nema horizontalni scroll

- [ ] Kad je odabrano više kolona, tabela ih stisne u širinu prozora. Nema horizontalnog scrolla. Jedini način da se vidi sadržaj je ručno širenje kolona.

**Očekivano:** horizontalni scroll. Svaka kolona je široka bar koliko najduži unos u njoj (i naslov kolone).

**Gdje:** `custom-upit.fxml` koristi `CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN`. Kolone u `CustomUpitController` nemaju širinu po sadržaju.

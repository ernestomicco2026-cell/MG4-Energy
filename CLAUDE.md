# MG4 Energia — regole del progetto

## Che cos'è
- MG4 Energia è un'**unica app** per i software SWI68, SWI69, SWI132 e SWI133 (ricarica, programmazione, consumi, V2L).
  Il modello viene riconosciuto in automatico (`Model.java`, come MG4 Clima).
- Dati e comandi: servizio veicolo SAIC `IVehicleChargingService` su SWI68/SWI133 (`SaicBackend.java`), CarService
  di Android (`CarBMSManager`) su SWI69/SWI132 (`CarBackend.java`). Gli ID sono gli stessi su tutti i firmware: vedi lo
  studio in `ProgettiMG4/Energia/Occorrente/studio/RESOCONTO-STUDIO.md`.
- Al primo avvio di ogni installazione parte da sola l'**autodiagnosi** (`Autodiagnosi.java`): sistema (permessi,
  accessibilità, animazione, log: quello che manca lo sistema da sola quando può), dati dell'auto in sola lettura (trova
  la fonte che risponde e salva in `Profilo.java` cosa si legge), prova dei comandi ad auto ferma (ogni valore cambiato
  viene rimesso com'era). La prova parte da sola una volta per installazione (scelta di Ernesto del 28/11): schermata
  aperta, autodiagnosi riuscita, auto accesa, ferma in P e senza cavo, 5 secondi con «Annulla»; si spegne in
  Impostazioni → Controlli. Avvio e stop di ricarica e V2L e lo sblocco del connettore non si provano mai da soli. Quello che il profilo segna come mancante resta spento; un comando si spegne solo
  dopo 2 prove fallite di fila ("no1" = una volta, "no" = spento).
- Sostituisce l'app Energia originale **solo se l'autodiagnosi ha letto i dati principali** sulla versione
  dell'originale di quell'auto (`Guardiano.java`). Se no resta l'originale.
- Dalla 0.1.8 (issue #1) il registro delle ricariche (`Ricariche.java`): lo alimenta `Auto` a ogni lettura, anche a
  schermata chiusa (ogni 2 s in DC, 10 s in AC, 30 s senza ricarica). kWh integrati da tensione × corrente del pacco
  (l'auto non dà l'energia caricata); tratti senza letture oltre 90 s non si contano e la ricarica è «parziale».
  Dati solo nell'app (`files/ricariche/`, 400 giorni, ultime 30 curve DC); nei log solo conteggi, mai orari o elenchi.
- Dalla 0.2.0 (regola di Ernesto del 06/12, tutte le app MG4): aggiornamenti e pacchetti delle animazioni in Wi-Fi si
  scaricano da soli; con la connessione dati (`Rete.java` + `ReteScelta.java`: NOT_METERED o TRANSPORT_WIFI = Wi-Fi;
  dalla 0.2.1, se ACCESS_NETWORK_STATE non è concesso, WifiManager acceso + COMPLETED + IP = Wi-Fi; tutto il resto e il
  dubbio = dati) prima si chiede l'ok con il peso in MB, «Più tardi» di serie, anche per gli obbligatori. Cambio di rete a
  metà: pausa e domanda, ripresa in Wi-Fi con `ReteJob` (NETWORK_TYPE_UNMETERED). Voce «Con la connessione dati: chiedi
  prima» in Sistema. Log `aggiornamento.rete` e (0.2.1, nell'autodiagnosi) `rete.permessi`, verifica `verifica.rete` con
  la strada usata.
- Disinstalla in fondo a Sistema, rosso `Ui.DANGER` E5484D (mai arancione: l'arancione solo per calore e ricarica), con
  conferma; prima di disinstallare `Guardiano.restoreForUninstall` toglie l'accessibilità e la rispegne se l'aveva accesa
  l'app. L'originale non viene mai disattivata.
- In `releases/latest.json` i campi stanno alla radice, come i launcher: `version`, `apk`, `size`, `sha256`, `notes`.

- Dalla 0.2.2 l'animazione segue anche il **cerchio**: `mg4_car_wheel` scritto dal launcher (nero16 / aero17 /
  luxury18 / xpower18), altrimenti la voce «Cerchi» in Aspetto e lingua (di serie 17" Aero). Pacchetti per colore e
  cerchio con le regole di `ChargePackLogic.java` (copiato dal launcher SWI68 1.4.4): Aero 17" dalla voce "colori",
  gli altri da "cerchi"/<cerchio>/<colore>; se il pacchetto del cerchio manca si usa l'Aero 17" già scaricato,
  altrimenti niente animazione. Gli altri pacchetti si cancellano solo dopo che quello scelto è scaricato e controllato.
  Log `animazione.pacchetto`, verifica `verifica.animazione`.
- Icona chiara e scura (0.2.2, regola di tutte le app MG4): scura `ic_energia.xml` (android:icon), chiara
  `ic_energia_giorno.xml` (meta-data `mg4.icona_giorno`), generata con `python3 tools/icona_giorno_vettoriale.py`
  (metodo dello Store 0.4.5 e del launcher). Non modificarla a mano. Verifica `verifica.icona`.

- «Consumo medio» (0.2.3, issue #2, `Consumo.java`): come le app originali (VehicleSettings SWI68 ed EvCharge, studiate
  il 17/12) è la media dei valori validi (1–100 kWh/100 km) della lista dei consumi, la stessa della linea del grafico;
  se la lista è vuota l'ultimo valore valido (salvato con l'ora, mostrato con «Ultimo valore: …»); se non c'è mai stato,
  «--» con «Serve un po' di strada». Il consumo al km è valido solo per un attimo: su SWI69/SWI132 `CarBackend` si
  iscrive ai cambi di consumo e validità (`CarPropertyManager.registerListener`, solo lettura). Riga STATO LETTO con
  grezzo, validità e mostrato; verifica `verifica.consumo`.

- `consumo.grezzo` (0.2.4, solo studio, `ConsumoGrezzo.java`): su SWI69/SWI132 la lista dei consumi è quella salvata
  dall'app (testo in Store, scritta fino alla 0.2.2 con i valori validi > 0) e nessun valore entra in 1–100. Nei log,
  una volta per avvio (dopo 3 letture) e alla verifica, per tutti e 4 i modelli: lista (numero, zeri, negativi, NaN,
  min, max, media dei valori ≠ 0, tipi Java, primi 5 e ultimi 5 così come arrivano), ultime 5 letture diverse di
  PER_KM/PER_KM_V con il tipo, DIST_UNIT. Solo numeri, nessuna data o ora. Nessuna regola di conversione finché
  Ernesto non ha visto i numeri; la schermata resta «--» con «Serve un po' di strada».
- Lista dei consumi con la virgola (0.2.5, `Consumo.leggi/leggiLista/riscrivi`): una SWI69 aveva la lista salvata da
  una versione precedente alla 0.2.0 con la virgola decimale («41,1;37,7»): Float.parseFloat la scartava tutta. Ora si
  legge punto o virgola (cifre con un solo separatore; testo sporco scartato) e, una volta per installazione (flag
  `consumiRiscritti025`), la lista si riscrive col punto: log `consumo.lista: riscritta N valori (virgola → punto)` o
  `consumo.lista: niente da riscrivere (lista di N valori)`. Solo fuori da SAIC (SWI69/SWI132). Si scrive sempre
  con `Consumo.scrivi` (Locale.ROOT). Gli altri valori salvati (ricariche, curve, ultimo consumo) erano già scritti con
  Locale.US/ROOT; l'ultimo consumo ora si legge anche con la virgola. Le cifre a schermo usano la lingua (`L.locale()`).
- Tasti (0.2.4, regola comune del 19/12, `Tasti.java`): X grande della schermata (riquadro 72, angoli 22, ic_x 54×40
  «sub» su «chip», a 40/40 dall'angolo); X piccola di impostazioni, curva salvata e licenza (`smallClose`: cerchio 64
  «chip», ic_close 30 «text», centro a 76 da destra e 66 dall'alto del pannello); l'ingranaggio resta nel menu a schede
  (scelta di Ernesto), ic_gear del launcher. Verifica `verifica.tasti`.
- Icone col tema (0.2.4, regola comune): le icone disegnate dall'app prendono sempre il colore dalla palette del tema
  (`Ui.name`); l'app non mostra icone di altre app. Verifica `verifica.icone`.
- ABRP (0.2.6, `Abrp.java` logica pura, `AbrpInvio.java`): POST a https://api.iternio.com/1/tlm/send con api_key, token
  e tlm; solo i campi letti davvero (soc, power = V×A/1000 già col segno giusto, voltage, current, speed, is_charging,
  is_dcfc, is_parked, ext_temp dove c'è); car_model non si manda: la lista (con la chiave) ha 10 MG4, ma l'app non conosce batteria e versione dell'auto. Chiave
  dell'app da `tools/abrp-key.txt` o `MG4_ABRP_KEY`, messa nell'APK da build.sh come `AbrpConfig` (XOR, cancellato
  dopo); senza chiave la sezione «Collegamenti» non c'è e il log dice `abrp.chiave = mancante`. Intervalli: 10 s in
  marcia, 60 s ferma o in ricarica, niente ad auto spenta (lo stesso tick di `Auto`). Senza rete solo l'ultimo
  pacchetto, attese 1, 2, 5 minuti poi ogni 5; 401/403 o token non valido = stop finché il token non cambia. GPS
  (ACCESS_FINE_LOCATION concessa dall'app) solo mentre serve, mai posizioni più vecchie di 30 s. Token, posizione,
  velocità e orari mai nei log (del token solo l'impronta). Verifica `verifica.abrp`.
- Ricariche (0.2.6, segnalazione SWI132 R25): una lettura senza dati (servizio scollegato, stato −1) non chiude la
  ricarica; `CarBackend` si ricollega da solo dopo `onServiceDisconnected`. Un buco > 90 s con la percentuale prima e
  dopo si stima (% × capacità da `StimaRicarica`: dalle ricariche intere, altrimenti 61,7 kWh presunti) e la ricarica è
  «con stima» (colonna parziale = 2); «parziale» (1) solo senza percentuale. Anche dopo il riavvio (infotainment
  spento ad auto spenta, entro 24 h). Una riga di log per ricarica col motivo; verifica `verifica.ricariche`.
- Consumi (0.2.6): sulla SWI132 la seconda serie di ID come EvCharge MY24 (`e0.k()`), clima + accessori (ATC+ACCRY);
  SWI69 la prima; l'altra solo se NaN. Un valore NaN mostra «--» e «non disponibile su questa auto». `verifica.statistiche`.
- Sblocco connettore (0.2.6, `Sblocco.java`, `Cmd.UNLOCK`): ELEC_CLCK_CTRL 0x2140f413 (SAIC: setter 16), 1 = bloccato,
  2 = sbloccato, uguali in lettura e scrittura su tutti e 4 i modelli. Tasto solo con cavo collegato (stati 1–4, 6–10),
  niente V2L e blocco letto 1; regole di `Comandi`. Riga `studio.sblocco` quando cambia; `verifica.sblocco`.
- Modalità officina (dalla 0.2.7 **solo comune**, allegato 1 del prompt 0.2.7, `Officina.java` logica pura +
  `OfficinaStato.java`): Settings.Global `mg4_officina_fino` (ms UTC come testo; vuota, «0», non numerica o passata =
  spenta) e `mg4_officina_da` (pacchetto, facoltativa); meta-data `mg4.officina_comune`="1". Energia la legge
  all'avvio, la segue con un ContentObserver, alla scadenza parte un allarme (AlarmManager con listener, thread
  dell'officina); con WRITE_SECURE_SETTINGS la **scrive** (riquadro «Modalità officina (tutte le app MG4)» in Sistema:
  1/3/7 giorni, «Attiva» con conferma, «Termina» = «0»); senza permesso solo stato e «Apri MG4 Store». La vecchia
  officina propria (`Store.officinaFino`) passa nella chiave comune solo se più lontana e poi si cancella (log
  `officina.passaggio`). In officina: Guardiano non sostituisce (originale mai disattivata), niente aggiornamenti (anche
  la ripresa in Wi-Fi), prova automatica, novità e ABRP; alla fine ripartono gli aggiornamenti rimandati. Log
  `officina.stato = accesa da … fino al … | spenta (scaduta / Termina da …)`, al massimo una riga al giorno mentre è
  attiva. `verifica.officina`.
- Disinstalla (0.2.6, `Disinstalla.java`): PackageInstaller.uninstall come MG4 Store (DELETE_PACKAGES); il log
  «disinstallazione esito» parte prima; se non riesce, messaggio con «Disinstalla da MG4 Store».
- `verifica.animazione` (0.2.6): «in attesa» (né ✓ né ✗) quando il pacchetto aspetta l'ok per i dati; ✗ solo se il
  download è fallito o il pacchetto è rovinato.
- Finestra delle novità (0.2.6, regola comune, `Novita.java`): riquadro 1000, angoli 28, solo «OK»; solo dopo un
  aggiornamento, una volta per versione, ad auto ferma in P e senza chiamata. Voci (3–5) in `i18n.py` (`nv_XYZ_n`) e in
  `Novita.ids()`. `verifica.novita`.
- Viaggi (0.2.7, `Viaggi.java` logica pura, `ViaggiStore.java`): un viaggio = auto accesa e non in ricarica/V2L (due
  letture «spenta» lo chiudono; buco > 10 min = viaggio nuovo; buco > 30 s non si integra). kWh da V×A del pacco (usati e
  recuperati a parte), km dal contachilometri PERF_ODOMETER se plausibile (da 5 km, fra 0,5× e 2× della velocità
  integrata) altrimenti dalla velocità. Punto del grafico ogni 2 s = energia/distanza (vuoto sotto 10 m), scala fissa
  −10..30 kWh/100 km. Sotto 0,1 km il viaggio non si salva. Dati in `files/viaggi/` (elenco.csv 400 giorni, ultimi 30
  grafici), nei log solo conteggi. Schermata: Statistiche → «Ricariche | Viaggi», Giorni/Settimane/Mesi, elenco, finestra
  «Grafico». Stessa cadenza di `Auto` (2 s ad auto accesa). `verifica.viaggi`.
- Consumi SWI69/SWI132 (0.2.7): l'auto dà kWh interi: «Dall'accensione» totale e recupero calcolati dall'app dal viaggio
  in corso (nota «calcolato dall'app»), 0 dell'auto = «--» con «meno di 1 kWh», interi senza decimali. Studio in sola
  lettura `studio.consumi` (`StudioConsumi.java`, `CarBackend.studio`), `verifica.consumi`.
- Animazione (0.2.7): se il pacchetto del cerchio non arriva (e non aspetta l'ok per i dati) si scarica l'Aero 17" come
  riserva; motivo dell'errore del catalogo nella riga; `Diag.putDaily` = stessa riga al massimo una volta al giorno.
- Tema dal launcher (0.2.7, allegato 2, `TemaLauncher.java` + `Tema.java`): Settings.Global `mg4_tema` = giorno/notte
  vince su tutto (ContentObserver, subito); in Aspetto e lingua la scelta si nasconde (resta salvata) e c'è «Il tema segue
  MG4 Launcher». Log `tema.cambio` solo quando cambia, `verifica.tema`.
- Salta versione (0.2.7, `Salta.java`): Settings.Global `mg4_salta_com.mg4.energia` = versione saltata in MG4 Store,
  non proposta né installata da sola (la successiva sì, gli obbligatori sotto «minima» mai saltati). `verifica.salta`.
- Prima dello sblocco (0.2.7, `Utente.sbloccato`): Ricariche, Viaggi e il calcolo del tema non toccano `files/` né
  preferenze CE; `Store` è nella memoria non cifrata (device protected) e si legge sempre.
- Unità del consumo (0.2.8, issue #4, `Unita.java` logica pura): `Store.consumoUnita` (kWh/100 km di serie, mi/kWh),
  riga in Aspetto e lingua (gruppo «Lingua e unità»). Dentro l'app tutto resta in kWh/100 km (medie = energia/distanza),
  si converte solo per scrivere: mi/kWh = 62,137 / (kWh/100 km); fermo, 0, recupero o oltre 99,9 mi/kWh = «—». Nei
  grafici la scala resta in kWh/100 km e ogni riga della griglia porta il valore convertito, con «mi/kWh · scala in
  kWh/100 km» nell'intestazione. Km/miglia restano quelli dell'auto. Valore sotto il dito nel grafico del viaggio.
  `verifica.unita`.
- Avvio prima dello sblocco (0.2.8, regola comune completa): ogni accesso a file, cache e preferenze normali passa da
  `Ce` (conta le violazioni); chi serve all'avvio chiede `AvvioBloccato.pronto(punto, lavoro)`: prima dello sblocco il
  lavoro va in coda (una volta per punto) e parte una volta sola a ACTION_USER_UNLOCKED (ricevitore registrato) o al
  BOOT_COMPLETED. Una riga `avvio.bloccato` per accensione, `verifica.avvioBloccato`. Prova Robolectric
  `AvvioBloccatoRoboTest` (avvio bloccato → eventi → sblocco) e `UnitaAvvioTest` senza Android.
- Licenza: GNU GPL-3.0 o successive (file `LICENSE`, paragrafo nel README, voce Licenza in Sistema, riga SPDX in cima
  ai file di codice): non toglierli. Il codice sorgente resta pubblico.
  (0.2.4: `build.sh` copia `LICENSE` negli assets dell'APK; prova `test/prova_spdx.py`; verifica `verifica.licenza`.)
- Copyright (0.2.5, regola di Ernesto): «© 2026 ernestomicco2026-cell e gli autori dei contributi». Mai nome e cognome
  della persona nell'app, nel codice, nel README o nel copyright: al massimo l'account GitHub. `test/prova_spdx.py` lo
  controlla (esclusi solo CLAUDE.md e il testo della GPL). L'autore dei commit resta quello di sempre.

## Come rispondere
- Rispondere sempre in italiano, in modo leggibile, con spiegazioni semplici.
- Se manca qualcosa (un file, un APK da analizzare, uno strumento), fermarsi e chiedere a Ernesto. Non inventare.

## Git e GitHub
- Niente va su GitHub (codice, APK, README, `releases/latest.json`) senza l'ok esplicito di Ernesto.
  Prima si consegna l'APK da provare, poi, solo dopo l'ok, si fa commit e push.
- Messaggio di commit sempre generico: `Aggiornamento`.
  Autore: `ernestomicco2026-cell <ernesto.micco@gmail.com>`.
  I dettagli delle modifiche vanno solo nel changelog del README.
- Non toccare gli APK vecchi in `releases/` né le Release di GitHub: restano tutti.
  La Release su GitHub la crea da sola l'azione "Release automatica" (`.github/workflows/release-automatica.yml`)
  quando si pubblica `releases/latest.json`, cioè dopo l'ok di Ernesto: non crearla a mano.

## File segreti ed esclusi da git
- `tools/android.jar`, `tools/d8.jar`, `tools/apksig.jar`, `tools/log-token.txt`, `tools/log-relay.txt`,
  `tools/abrp-key.txt` (chiave ABRP, dalla 0.2.6) e ogni token
  sono esclusi da git (vedi `.gitignore`): mai committarli, mai stamparli, mai scriverli in file del repository.
- I log passano dal ponte Cloudflare (come MG4 Launcher 1.0.7): chiave del ponte in `tools/log-token.txt` (o
  `MG4_LOG_TOKEN`), indirizzo in `tools/log-relay.txt` (o `MG4_LOG_RELAY`). Mai un token GitHub nell'APK.
- Nei log nessun dato personale: niente telaio, posizione, indirizzi o contatti.
- Log sempre in italiano, qualunque sia la lingua dello schermo: per i testi delle risorse `L.it()` o `L.both()`.
- Date nei log e nei percorsi con `Locale.US`. Errori che si ripetono (es. aggiornamenti 404): una riga al giorno.

## Comandi all'auto
- Nessun comando mentre si viaggia. Ogni comando dato a mano parte subito, senza conferma e senza finestra «Invio»
  (scelta di Ernesto del 05/12, dalla 0.1.9; esito in un piccolo avviso in alto), con ricontrollo dello stato subito prima dell'invio (ferma in
  P, BMS disponibile o quadro acceso), rilettura dopo l'invio e riga nel log (`Comandi.java`).
- Attenzione ai valori diversi tra lettura e scrittura: riscaldamento batteria (letto 0 = acceso, si scrive 1 per
  accendere e 2 per spegnere); caricatori della programmazione (il servizio accetta 1 e 2: per ora solo in lettura).
- Orari della ricarica programmata (0.2.2, `Orari.java`): stessa attesa della prova automatica (fino a 7 s, si esce
  appena ore E minuti sono giusti) e, solo per gli orari, un secondo invio dopo aver ricontrollato che l'auto sia ferma
  in P. Un orario scelto mentre un altro comando è in corso resta in attesa (l'ultima scelta per inizio e per fine) e
  parte dopo; se l'auto parte si annulla con un avviso. «comando-non-riuscito» solo dopo il secondo invio fallito.
  Avvio e stop della ricarica e del V2L non si rimandano mai da soli. Verifica `verifica.orari`.
- Da non toccare: wallbox MG via Bluetooth (`CHRG_STTN_MCHNG`), `ELEC_MANAGEMENT_STATUS`, unità km/miglia del quadro.

## README
- Changelog in italiano e in inglese (sezioni "Versioni" e "Changelog").
- Solo numeri di versione, niente date.
- Pulsante PayPal come negli altri README (donazione volontaria, nessun importo minimo, anche 2 € sono un aiuto).

## A ogni nuova versione
- Alzare `VERSION_CODE` e `VERSION_NAME` in `MG4Energia/version.properties`.
- In `releases/latest.json` aggiornare `version`, `apk`, `notes` e anche `size` e `sha256` del nuovo APK.
- Aggiornare il changelog del README (IT + EN).
- Testi: tutti in `MG4Energia/i18n.py` (8 lingue), poi `python3 i18n.py` e `python3 controlla-testi.py`.

## Grafica
- Impostazioni sul modello del launcher (menu a sinistra con sezioni e versione in fondo, voci in riquadri,
  interruttori a destra, scelte come bottoni, X per chiudere); "Aspetto e lingua" e "Sistema" come nelle altre app MG4.
- Palette MG4 fissa (da `ui/Theme.java` del launcher SWI68, in `Ui.java`): nessun colore nuovo senza chiedere.
- Animazione di ricarica: stessi pacchetti del launcher SWI68 (`releases/animazioni.json` di quel repository),
  `ChargePack`, `ChargeFrames`, `ChargeAnimView` copiati dal launcher.
- Se cambia qualcosa di visibile, aggiornare gli screenshot in `docs/` (Robolectric, 1920×720, giorno e notte).

## Come compilare
```bash
cd MG4Energia && ./build.sh
```
- Serve Java (JDK 17 o più recente), `python3`, `zip`, `unzip`, `curl`.
- La versione viene letta da `MG4Energia/version.properties`.
- La cartella `tools/` è nella radice del repository (da `build.sh` è `../tools`).
- **La chiave di firma `keys/platform.p12` NON è nel repository** (dalla 0.2.2, decisione del 16/12 per tutti i
  progetti; esclusa da `.gitignore`). Si copia da `ProgettiMG4/Launcher/SWI68/Occorrente/segreti/platform.p12` (copia
  anche in `ProgettiMG4/Energia/Occorrente/segreti/`) in `keys/platform.p12` nella radice. SHA-256 giusto:
  `aba9e0b85fc8a87c50d0d37df6dd18eebbabd0764273337f435b99b783f7c18c`. Se manca o è diversa `build.sh` si ferma.
  Se non si trova, chiedere a Ernesto: **mai generarne una nuova** (con un'altra firma l'app non si aggiorna più).
- Se mancano `tools/android.jar` o `tools/d8.jar`, `build.sh` li scarica da dl.google.com
  (piattaforma Android API 28 `platform-28_r06` e R8/D8 8.5.35 da Google Maven) e controlla l'hash SHA-256.
  Se d8.jar non contiene la libreria di firma, scarica anche `tools/apksig.jar` (apksig 8.5.2, Google Maven).
- Se mancano la chiave o l'indirizzo del ponte, compila lo stesso ma avvisa che l'APK non invierà i log.
  Il sorgente generato (LogConfig) viene cancellato subito dopo la compilazione.
- Se manca `tools/abrp-key.txt` (o `MG4_ABRP_KEY`) compila lo stesso: la sezione ABRP resta nascosta. La chiave sta in
  `ProgettiMG4/Energia/Occorrente/tools/abrp-key.txt` (file RTF di TextEdit: la chiave di 36 caratteri è nell'ultima
  riga e va copiata come testo semplice). Anche AbrpConfig si cancella dopo la compilazione.
- Passaggi: aapt2 (risorse) → javac (bytecode 8) → D8 → firma v1+v2 con `keys/platform.p12`.
- Prove senza Android: `cd MG4Energia && test/prove.sh` (regola Wi-Fi/dati, orari, pacchetti per cerchio, consumo medio,
  consumo.grezzo, tasti; Java semplice; in fondo la prova Python delle righe SPDX). Prove Robolectric sulle
  classi vere: progetti in `ProgettiMG4/Energia/Occorrente/prove/` (non nel repository).
- APK di versioni diverse possono avere la stessa dimensione (la firma porta il file a una misura fissa):
  confrontare sempre lo sha256.
- L'APK esce in `MG4Energia/build/MG4Energia-<VERSION_NAME>.apk` (la cartella `build/` è esclusa da git).
  Va copiato in `releases/` solo per una nuova versione, e solo con l'ok di Ernesto.

# MG4 Energia: versioni / changelog

Le versioni precedenti all'ultima. L'ultima versione è nel [README](README.md#versioni).
Earlier versions. The latest one is in the [README](README.md#changelog).

[Italiano](#italiano) · [English](#english)

## Italiano

#### 0.2.7
Novità
- Viaggi (Statistiche → Viaggi): ogni viaggio con durata, km, kWh usati e recuperati, media e batteria usata; grafico del consumo con il recupero sotto lo zero; medie per giorno, settimana e mese
- Modalità officina comune a tutte le app MG4: si accende e si termina anche da MG4 Energia (Impostazioni → Sistema)
- Il tema giorno e notte segue MG4 Launcher; in Aspetto e lingua c'è la riga «Il tema segue MG4 Launcher»
- Una versione saltata in MG4 Store non viene più proposta (gli aggiornamenti obbligatori restano)

Correzioni
- Statistiche più precise sulle MG4 MY23 e MY24 (SWI69 e SWI132): l'auto dà i kWh solo interi, quindi «Dall'accensione» usa i kWh calcolati dall'app e uno 0 diventa «--» con «meno di 1 kWh»
- Animazione di ricarica: se il pacchetto dei cerchi non arriva si scarica l'Aero 17" come riserva; gli errori che si ripetono finiscono nel log una volta al giorno
- All'accensione dell'auto nulla legge le preferenze prima dello sblocco del sistema

#### 0.2.6
Novità
- ABRP: dati dal vivo verso A Better Routeplanner (Impostazioni → Collegamenti), con il token dell'auto; posizione facoltativa
- Ricarica: tasto «Sblocca connettore», solo con il cavo collegato e il connettore bloccato
- Sistema: modalità officina per 1, 3 o 7 giorni
- Dopo un aggiornamento, una finestra con le novità della versione

Correzioni
- Ricariche: quando l'infotainment resta spento durante la ricarica, i kWh mancanti si stimano dalla percentuale e la ricarica è «con stima» invece di «parziale». Le letture senza dati non chiudono più la ricarica a metà; il servizio dell'auto si ricollega da solo
- Consumi: sulla SWI132 si leggono i valori giusti, come nell'app originale; i valori che l'auto non dà mostrano «--» con «non disponibile su questa auto»
- «Disinstalla» funziona anche sulla SWI133 e, se non riesce, indica MG4 Store

#### 0.2.5
- Consumi: su SWI69 e SWI132 il consumo medio torna visibile anche quando la lista era stata salvata da una versione vecchia con la virgola.
- Licenza: il copyright indica l'account GitHub ernestomicco2026-cell.

#### 0.2.4
- Consumi: su SWI69 e SWI132 i log raccolgono i numeri grezzi del consumo, per capire perché il consumo medio resta «--». La schermata non cambia.
- Statistiche: la curva salvata di una ricarica DC si chiude con la X piccola tonda, come gli altri pannelli.
- Impostazioni → Sistema: nuova voce «Licenza» (GNU GPL-3.0 o successive), con il testo completo della licenza.

#### 0.2.3
- Consumi: il consumo medio resta sempre visibile anche in marcia; è la media degli ultimi valori, la stessa del grafico.

#### 0.2.2
- Animazione di ricarica: segue anche i cerchi dell'auto (16" nero, 17" Aero, 18" Luxury, 18" XPower), presi dal launcher MG4 o dalla nuova voce «Cerchi» in Aspetto e lingua.
- Ricarica programmata: gli orari di inizio e fine vengono confermati anche quando l'auto risponde in ritardo.
- Ricarica programmata: un orario cambiato mentre è in corso un altro comando non va più perso.
- Icona: chiara con il tema giorno, scura con il tema notte.

#### 0.2.1
- Rete: il Wi-Fi viene riconosciuto anche sulle auto dove risultava sempre come connessione dati.
- Animazioni e aggiornamenti: in Wi-Fi tornano a scaricarsi da soli, senza chiedere l'ok.

#### 0.2.0
- Aggiornamenti e animazioni di ricarica: in Wi-Fi si scaricano da soli come prima; con la connessione dati dell'auto, che ha pochi MB, l'app chiede prima («Più tardi» o «Scarica», con il peso in MB), anche per gli aggiornamenti obbligatori. Se a metà la rete passa ai dati lo scaricamento si ferma e chiede; quando torna il Wi-Fi riprende da dove era. Voce in Impostazioni → Sistema: «Con la connessione dati: chiedi prima» (accesa di serie).
- Il pulsante Disinstalla è rosso, come nelle altre app MG4, e prima di disinstallare rimette tutto com'era (accessibilità tolta, l'app Energia originale torna a aprirsi da sola). Rosso anche «Cancella» delle statistiche.

#### 0.1.9
- Tutti i comandi sono silenziosi: niente più «Confermi?» né finestra «Invio del comando» (limite e corrente di ricarica, avvio e stop, programmazione, riscaldamento della batteria, V2L e sua soglia). Il controllo resta sul valore scelto e l'esito compare in un piccolo avviso in alto. Restano il ricontrollo dell'auto prima dell'invio e la rilettura dopo.

#### 0.1.8
- Curva della ricarica DC in tempo reale: in DC, al posto dell'auto, il grafico della potenza (kW) sulla percentuale della batteria, con la potenza di adesso e la massima. In AC la schermata resta com'era.
- Statistiche delle ricariche AC e DC per giorno e settimana: nuova scheda con i kWh caricati (barre AC e DC, totali) e l'elenco delle ultime ricariche; per le DC si riapre la curva. Le ricariche si registrano da sole anche a schermata chiusa e restano solo nell'app; in Impostazioni → Sistema si esportano in CSV o si cancellano.
- Grazie a mailnicolacalabro-ui per l'idea.

#### 0.1.7
- Il limite di ricarica parte appena lo scegli, senza «Confermi?»: l'app ricontrolla lo stato dell'auto subito prima dell'invio e rilegge il valore dopo, e se l'auto non lo accetta il cursore torna al valore letto.
- Nuova X in alto a destra, come in MG4 Clima: chiude e torna all'app da cui eri arrivato, di solito il launcher. Anche il tasto indietro e lo swipe del launcher dal bordo basso tornano lì, mai alla home dell'auto né all'app Energia originale.
- Controlli automatici di queste novità nell'autodiagnosi e nei log.

#### 0.1.6
- Correzioni: aggiornamenti con una sola riga di errore al giorno nel log; accensione letta anche sulle SWI69 (o «non disponibile» senza errore); prova dei comandi più paziente (rilettura e seconda spedizione), e un comando si spegne solo dopo due prove fallite; log sempre in italiano.

#### 0.1.5
- Impostazioni rifatte come quelle del launcher MG4: menu a sinistra con Ricarica, App originale, Controlli, Aspetto e lingua, Sistema e la versione in fondo; voci in riquadri, interruttori a destra, scelte come bottoni; lingua scelta con un tocco; Disinstalla in fondo a Sistema.
- Prova dei comandi automatica dopo ogni aggiornamento, ad auto accesa, ferma in P e senza cavo, con 5 secondi per annullarla; si può spegnere in Controlli.

#### 0.1.4
- Orari della ricarica programmata sulle SWI68 e SWI133: dopo ore e minuti si rimanda lo stato della programmazione, come fa l'app originale (prima l'auto teneva gli orari vecchi). Gli orari si cambiano solo a programmazione accesa.
- Prova dei comandi: gli orari si provano con la programmazione accesa (accesa per la prova e poi rispenta, solo senza cavo).

#### 0.1.3
- Aggiornamenti automatici come le altre app MG4: controllo dopo l'accensione e ogni 6 ore, avviso con «Aggiorna» quando c'è una versione nuova.
- Il riquadro dell'animazione prende il colore vero dello sfondo delle clip: niente più stacco intorno all'auto.
- Grafica armonizzata con il launcher MG4: stesse icone, caratteri senza grassetto (numeri grandi sottili), menu laterale come le impostazioni del launcher, colore dell'auto scelto con i pallini.

#### 0.1.2
- Prima versione: ricarica con l'animazione del launcher, limite di ricarica, corrente AC, avvio e stop; ricarica programmata e riscaldamento intelligente della batteria; consumi con l'andamento; V2L; tema e 8 lingue; log e aggiornamenti.
- Autodiagnosi al primo avvio: controlla sistema e dati dell'auto, sistema da sola permessi, accessibilità e animazione, trova la fonte dei dati che risponde e spegne quello che sull'auto non si legge. Prova dei comandi a richiesta, con ogni valore rimesso com'era. L'app Energia originale viene sostituita solo se l'autodiagnosi riesce.
- Schermata a tutto schermo, senza barre di sistema; colore dell'auto preso dal launcher MG4 quando lo comunica.

## English

#### 0.2.7
New
- Trips (Statistics → Trips): every trip with duration, km, kWh used and recovered, average and battery used; consumption chart with recovery below zero; averages per day, week and month
- Workshop mode shared by all MG4 apps: it can be turned on and ended from MG4 Energy too (Settings → System)
- The day and night theme follows MG4 Launcher; in Look and language there is the line «The theme follows MG4 Launcher»
- A version skipped in MG4 Store is no longer offered (mandatory updates stay)

Fixes
- More precise statistics on the MG4 MY23 and MY24 (SWI69 and SWI132): the car gives kWh only as whole numbers, so «Since start» uses the kWh calculated by the app and a 0 becomes «--» with «less than 1 kWh»
- Charging animation: if the wheel package does not arrive, the 17" Aero is downloaded as a fallback; repeated errors go into the log once a day
- When the car starts, nothing reads the preferences before the system is unlocked

#### 0.2.6
New
- ABRP: live data to A Better Routeplanner (Settings → Connections), with the car token; position optional
- Charging: «Unlock connector» button, only with the cable plugged in and the connector locked
- System: workshop mode for 1, 3 or 7 days
- After an update, a window with what's new in the version

Fixes
- Charges: when the infotainment stays off during charging, the missing kWh are estimated from the percentage and the charge is «estimated» instead of «partial». Readings without data no longer end a charge halfway; the car service reconnects by itself
- Consumption: on the SWI132 the right values are read, like in the original app; values the car does not give show «--» with «not available on this car»
- «Uninstall» also works on the SWI133 and, if it fails, points to MG4 Store

#### 0.2.5
- Consumption: on SWI69 and SWI132 the average consumption shows again when the list had been saved by an old version with a decimal comma.
- License: the copyright now names the GitHub account ernestomicco2026-cell.

#### 0.2.4
- Consumption: on SWI69 and SWI132 the logs now collect the raw consumption numbers, to find out why the average consumption stays «--». The screen does not change.
- Statistics: the saved curve of a DC charge now closes with the small round X, like the other panels.
- Settings → System: new «License» item (GNU GPL-3.0 or later), with the full license text.

#### 0.2.3
- Consumption: the average consumption now stays visible, also while driving; it is the average of the latest values, the same as the chart.

#### 0.2.2
- Charging animation: it now also follows the car's wheels (16" black, 17" Aero, 18" Luxury, 18" XPower), taken from the MG4 launcher or from the new «Wheels» setting in Look and language.
- Scheduled charging: start and end times are confirmed even when the car answers late.
- Scheduled charging: a time changed while another command is running is no longer lost.
- Icon: light with the day theme, dark with the night theme.

#### 0.2.1
- Network: Wi-Fi is recognised also on cars where it always showed up as a data connection.
- Animations and updates: on Wi-Fi they download by themselves again, without asking.

#### 0.2.0
- Updates and charging animations: on Wi-Fi they download by themselves as before; on the car's data connection, which has only a few MB, the app asks first («Later» or «Download», with the size in MB), also for mandatory updates. If the network switches to data halfway, the download pauses and asks; when Wi-Fi is back it resumes where it stopped. Setting in Settings → System: «On the data connection: ask first» (on by default).
- The Uninstall button is red, as in the other MG4 apps, and before uninstalling it puts everything back (accessibility removed, the original Energy app opens by itself again). «Delete» in the statistics is red too.

#### 0.1.9
- All commands are silent: no more «Confirm?» or «Sending command» window (charge limit and current, start and stop, schedule, battery heating, V2L and its level). The control stays on the chosen value and the result appears in a small notice at the top. The car is still re-checked before sending and the value read back afterwards.

#### 0.1.8
- Real-time DC charging curve: during DC charging, in place of the car, a chart of power (kW) against battery percentage, with current and peak power. AC charging keeps the usual screen.
- AC and DC charging statistics per day and week: new tab with the kWh charged (AC and DC bars, totals) and the list of recent charges; DC charges reopen their curve. Charges are recorded automatically even with the screen closed and stay only in the app; Settings → System exports them as CSV or deletes them.
- Thanks to mailnicolacalabro-ui for the idea.

#### 0.1.7
- The charge limit is sent as soon as you choose it, without «Confirm?»: the app re-checks the car state right before sending and reads the value back afterwards; if the car does not accept it, the slider goes back to the value read.
- New X at the top right, as in MG4 Climate: it closes the app and goes back to the app you came from, usually the launcher. The back key and the launcher swipe from the bottom edge go back there too, never to the car home screen or to the original Energy app.
- Automatic checks of these changes in the self-diagnosis and in the logs.

#### 0.1.6
- Fixes: updates write a single error line a day in the log; ignition read on SWI69 too (or «not available» without errors); more patient command test (re-read and second send), a command is turned off only after two failed tests; logs always in Italian.

#### 0.1.5
- Settings redone like the MG4 launcher ones: side menu with Charging, Original app, Checks, Look and language, System and the version at the bottom; items in boxes, switches on the right, choices as buttons; language picked with one tap; Uninstall at the bottom of System.
- Automatic command test after each update, with the car on, stopped in P and unplugged, with 5 seconds to cancel it; it can be turned off in Checks.

#### 0.1.4
- Scheduled charging times on SWI68 and SWI133: after hours and minutes the schedule state is sent again, as the original app does (before, the car kept the old times). Times can only be changed with the schedule on.
- Command test: times are tested with the schedule on (turned on for the test and then off again, only without the cable).

#### 0.1.3
- Automatic updates like the other MG4 apps: check after start-up and every 6 hours, notice with «Update» when a new version is out.
- The animation box takes the real background colour of the clips: no more visible edge around the car.
- Look matched to the MG4 launcher: same icons, no bold type (thin large numbers), side menu like the launcher settings, car colour picked from the colour dots.

#### 0.1.2
- First version: charging with the launcher animation, charge limit, AC current, start and stop; scheduled charging and smart battery heating; consumption with the trend; V2L; theme and 8 languages; logs and updates.
- Self-check on first start: it checks the system and the car data, fixes permissions, accessibility and animation by itself, finds the data source that answers and turns off whatever cannot be read on the car. Command test on request, with every value set back as before. The original Energy app is replaced only if the self-check passes.
- Full screen, without system bars; car colour taken from the MG4 launcher when it shares it.

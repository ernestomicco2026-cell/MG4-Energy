# MG4 Energia

<!-- AVVISO-INIZIO (nota temporanea, da rimuovere entro il 2026-12-30) -->
> **Due parole da chi fa queste app** 🙂
>
> Queste app MG4 le faccio nel tempo libero, per passione e senza guadagnarci niente: non sono un programmatore di mestiere, e anzi ci metto anche dei soldi miei. In queste settimane ci ho messo tante ore, tolte al riposo e alle mie cose.
>
> Un chiarimento sul codice, perché voglio essere trasparente. Una parte legata all'avvio del launcher era partita dal progetto di Skittle (MG4Dash): l'avevo riadattata, ma veniva dal suo. Lavorando con l'AI mi sono fidato in buona fede e non me ne sono accorto. È stato un mio errore e mi sono scusato con lui. Skittle è stato corretto e disponibile: appena me l'ha fatto notare ho tolto e riscritto quella parte, e ho messo tutte le app sotto licenza GPL-3.0 con il suo credito, d'accordo con lui. Una cosa ci tengo a dirla: lui non mi ha mai attaccato. Le accuse sono arrivate da qualche utente, ed è soprattutto questo che mi ha amareggiato.
>
> Quel codice era nel launcher, dalle versioni di fine ottobre (SWI68 0.9.6, SWI69 0.3.9, SWI132 0.2.6, SWI133 0.2.6) fino alle ultime prima dell'aggiornamento della licenza (SWI68 1.4.5, SWI69 0.7.5, SWI132 0.6.5, SWI133 0.6.4). Nelle versioni attuali non c'è più: SWI68 2.0.0 e SWI69/SWI132/SWI133 1.0.0. Chi è aggiornato è a posto.
>
> Dietro queste app ci sono io e basta, non un'azienda. Quando sbaglio lo ammetto e correggo subito, come ho fatto stavolta. Vado avanti volentieri, perché ci tengo. Le app restano gratuite e libere (GPL-3.0), e nessuno è obbligato a usarle: chi le installa lo fa a proprio rischio. Grazie di cuore a chi capisce com'è nata questa cosa.
>
> ---
>
> **A word from the person behind these apps** 🙂
>
> I make these MG4 apps in my free time, out of passion and without earning anything from it: I'm not a professional developer, and I actually spend my own money on it. These past weeks I've put in a lot of hours, taken from my rest and my own things.
>
> A note about the code, because I want to be transparent. A part tied to the launcher's startup had come from Skittle's project (MG4Dash): I had reworked it, but it came from his. Working with AI I trusted it in good faith and didn't notice. It was my mistake, and I apologised to him. Skittle was fair and helpful: as soon as he pointed it out, I removed and rewrote that part, and I moved all the apps to the GPL-3.0 licence with credit to him, in agreement with him. One thing I want to make clear: he never attacked me. The accusations came from a few users, and that's mostly what upset me.
>
> That code was in the launcher, from the late-October versions (SWI68 0.9.6, SWI69 0.3.9, SWI132 0.2.6, SWI133 0.2.6) up to the last ones before the licence update (SWI68 1.4.5, SWI69 0.7.5, SWI132 0.6.5, SWI133 0.6.4). It's no longer in the current versions: SWI68 2.0.0 and SWI69/SWI132/SWI133 1.0.0. If you're updated, you're fine.
>
> Behind these apps there's just me, not a company. When I make a mistake I admit it and fix it right away, as I did this time. I'll keep going gladly, because I care about it. The apps stay free and open (GPL-3.0), and no one is required to use them: anyone who installs them does so at their own risk. Thank you to everyone who understands the spirit of this.
<!-- AVVISO-FINE -->

<p align="center"><img src="docs/hero.png" alt="MG4 Energia per l'infotainment MG4, tema notte e giorno (dati di prova) · MG4 Energy for the MG4 infotainment, night and day theme (test data)" width="100%"></p>

<p align="center">
<b>Ricarica, programmazione, consumi e V2L per l'infotainment MG4</b><br>
<i>Charging, scheduling, consumption and V2L for the MG4 infotainment</i>
</p>

<p align="center">
<a href="releases/MG4Energia-0.2.6.apk"><img alt="Scarica / Download 0.2.6" src="https://img.shields.io/badge/Scarica%20%2F%20Download-0.2.6-2ea44f?style=for-the-badge&logo=android&logoColor=white"></a>
<a href="https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT"><img alt="Sostieni il progetto con PayPal · Support the project with PayPal" src="https://img.shields.io/badge/Sostieni%20%2F%20Support-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white"></a>
</p>

<p align="center">
🇮🇹 <a href="#italiano">Italiano</a> · 🇬🇧 <a href="#english">English</a> ·
<a href="#versioni">Versioni</a> / <a href="#changelog">Changelog</a>
</p>

> ⚠️ **Compatibilità / Compatibility:** **un unico APK** per **SWI68 SAIC 1.0+**, **SWI69 Color Radio**, **SWI132** e
> **SWI133**: il software dell'auto si riconosce da solo · **one APK** for **SWI68 SAIC 1.0+**, **SWI69 Color Radio**,
> **SWI132** and **SWI133**: the car software is detected by itself.
> Versione **0.2.6, prima prova**: studiata sui firmware originali, da provare in auto · version **0.2.6, first test**:
> built from the original firmware, to be tested in the car.

> [!CAUTION]
> **Progetto amatoriale, sperimentale e non ufficiale**: non è affiliato né approvato da MG Motor o SAIC Motor. Manda
> comandi alla batteria (limite, corrente, avvio e stop della ricarica, programmazione, riscaldamento, V2L): installalo e
> usalo **a tuo rischio**, solo ad auto ferma e se sai come toglierlo. Può far decadere la garanzia dell'infotainment;
> nessuna responsabilità dell'autore per danni o problemi. I nomi MG / MG4 servono solo a indicare l'auto compatibile.
>
> **Hobby project, experimental and not official**: not affiliated with or endorsed by MG Motor or SAIC Motor. It sends
> commands to the battery (limit, current, charging start and stop, schedule, heating, V2L): install and use it **at your
> own risk**, only with the car stopped and if you know how to remove it. It may void the infotainment warranty; no
> liability of the author for damage or problems. The MG / MG4 names only identify the compatible car.

---

## Schermate / Screenshots

<table>
<tr>
<td width="50%" valign="top"><img src="docs/1-ricarica-giorno.png" alt="Ricarica" width="100%"><br>
<sub><b>Ricarica</b>: animazione del launcher, potenza, fine prevista, limite e corrente; l'esito dei comandi in un avviso in alto · <i><b>Charging</b>: launcher animation, power, expected end, limit and current; command results in a notice at the top</i></sub></td>
<td width="50%" valign="top"><img src="docs/2-programma-notte.png" alt="Programma" width="100%"><br>
<sub><b>Programma</b>: ricarica programmata e riscaldamento intelligente della batteria · <i><b>Schedule</b>: scheduled charging and smart battery heating</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/13-curva-dc-notte.png" alt="Curva DC" width="100%"><br>
<sub><b>Curva DC</b> in tempo reale: potenza e percentuale, adesso e massima · <i><b>DC curve</b> in real time: power and percentage, now and peak</i></sub></td>
<td width="50%" valign="top"><img src="docs/14-statistiche-giorno.png" alt="Statistiche" width="100%"><br>
<sub><b>Statistiche</b>: kWh in AC e DC per giorno o settimana, ultime ricariche · <i><b>Statistics</b>: AC and DC kWh per day or week, recent charges</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/3-consumi-giorno.png" alt="Consumi" width="100%"><br>
<sub><b>Consumi</b>: dall'accensione o dall'ultima carica, andamento del consumo · <i><b>Consumption</b>: since start or last charge, consumption trend</i></sub></td>
<td width="50%" valign="top"><img src="docs/4-v2l-notte.png" alt="V2L" width="100%"><br>
<sub><b>V2L</b>: soglia minima 20–80 %, tempo e autonomia a fine scarica · <i><b>V2L</b>: minimum level 20–80 %, time and range at the end</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/19-collegamenti-token-valido-giorno.png" alt="Collegamenti" width="100%"><br>
<sub><b>Collegamenti</b>: dati dal vivo verso ABRP, con il token dell'auto · <i><b>Connections</b>: live data to ABRP, with the car token</i></sub></td>
<td width="50%" valign="top"><img src="docs/22-ricarica-sblocca-notte.png" alt="Sblocca connettore" width="100%"><br>
<sub><b>Sblocca connettore</b>, solo con il cavo collegato e il connettore bloccato · <i><b>Unlock connector</b>, only with the cable plugged in and the connector locked</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/9-impostazioni-controlli-giorno.png" alt="Impostazioni" width="100%"><br>
<sub><b>Impostazioni</b> come nel launcher: Ricarica, App originale, Controlli, Collegamenti (ABRP), Aspetto e lingua, Sistema (statistiche, modalità officina) · <i><b>Settings</b> as in the launcher: Charging, Original app, Checks, Connections (ABRP), Look and language, System (statistics, workshop mode)</i></sub></td>
<td width="50%" valign="top"><img src="docs/6-autodiagnosi-notte.png" alt="Autodiagnosi" width="100%"><br>
<sub><b>Autodiagnosi</b> al primo avvio: cosa c'è, cosa manca, cosa si è sistemato da solo · <i><b>Self-check</b> on first start: what is there, what is missing, what was fixed by itself</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/7-prova-comandi-giorno.png" alt="Prova dei comandi" width="100%"><br>
<sub><b>Prova dei comandi</b>: ogni valore cambiato e rimesso com'era · <i><b>Command test</b>: each value changed and set back</i></sub></td>
<td width="50%" valign="top"><img src="docs/1-ricarica-notte.png" alt="Ricarica notte" width="100%"><br>
<sub>Tema <b>notte</b> (grigi neutri, come il launcher) · <i><b>Night</b> theme (neutral greys, like the launcher)</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/15-curva-salvata-notte.png" alt="Curva salvata" width="100%"><br>
<sub><b>Curva salvata</b> di una ricarica DC, con la X piccola dei pannelli · <i><b>Saved curve</b> of a DC charge, with the small panel X</i></sub></td>
<td width="50%" valign="top"><img src="docs/11-impostazioni-sistema-giorno.png" alt="Sistema" width="100%"><br>
<sub><b>Sistema</b>: aggiornamenti, log, statistiche, <b>Licenza</b> e Disinstalla · <i><b>System</b>: updates, logs, statistics, <b>License</b> and Uninstall</i></sub></td>
</tr>
</table>

<sub>Schermate generate con dati di prova (Robolectric, 1920×720) · <i>Screenshots made with test data (Robolectric, 1920×720)</i></sub>

---

## Italiano

### Cosa fa

MG4 Energia rifà l'app Energia dell'auto (ricarica e consumi) con la grafica del launcher MG4. È un'unica app per tutti
i software: riconosce da sola il modello e usa la stessa fonte dei dati dell'app originale.

- **Ricarica**: percentuale, stato della ricarica, potenza in kW, ora di fine prevista e tempo che manca, autonomia.
  Sopra c'è l'animazione di ricarica del launcher (aggancio, carica, finita, sgancio), con il colore e i cerchi della
  tua auto: gli stessi scelti nel launcher MG4 (dalla versione che li comunica), altrimenti si scelgono nelle impostazioni.
- **Limite di ricarica** dal 40 al 100 %, **corrente AC** (6, 8, 16 A o massima), **avvio e stop** della ricarica,
  **sblocco del connettore** (solo con il cavo collegato e il connettore bloccato).
- **Programma**: ricarica programmata con inizio e fine, «continua fino al limite dopo la fine» e
  **riscaldamento intelligente della batteria**, con la temperatura esterna.
- **Consumi**: consumo medio, totale, clima e accessori, energia e km recuperati, dall'accensione o dall'ultima carica,
  con il grafico dell'andamento.
- **Curva DC** in tempo reale durante la ricarica rapida, e **Statistiche**: kWh caricati in AC e DC per giorno e
  settimana, elenco delle ultime ricariche (registrate da sole, solo nell'app), esporta in CSV o cancella. Se
  l'infotainment resta spento durante una ricarica, i kWh mancanti si stimano dalla percentuale («con stima»).
- **ABRP**: dati dal vivo verso A Better Routeplanner, con il token dell'auto (vedi sotto).
- **Modalità officina** per il tagliando: per 1, 3 o 7 giorni resta l'app originale.
- **V2L** (solo se l'auto ce l'ha): stato, soglia minima dal 20 all'80 %, tempo e autonomia a fine scarica, avvio e
  stop.
- **Tema** giorno/notte come il launcher, oppure Chiaro o Scuro. **8 lingue**: italiano, inglese, spagnolo, tedesco,
  portoghese, francese, turco e polacco.

Da dove arrivano i dati:

| Software | App Energia originale | Fonte dei dati |
|---|---|---|
| SWI68 | dentro Impostazioni veicolo | servizio veicolo SAIC |
| SWI133 | app «chargesettings» | servizio veicolo SAIC |
| SWI69, SWI132 | app «saicev» | CarService di Android (gestore batteria) |

### Comandi e sicurezza

Ogni comando segue sempre gli stessi passi:

1. si sceglie e il comando parte subito, **senza conferma** e senza finestre: l'esito compare in un piccolo avviso in alto;
2. subito prima dell'invio si rileggono **marcia, velocità e stato**: l'auto deve essere ferma in **P** e accesa
   (altrimenti la batteria non accetta comandi). Per esempio non si avvia una ricarica durante una scarica V2L;
3. si manda il comando e si **rilegge** il valore fino a 4 secondi dopo;
4. il risultato va nel **log**: valore prima, valore mandato, valore riletto, esito.

Con l'auto in movimento i comandi sono spenti e si vedono solo i dati.

### Autodiagnosi al primo avvio

Alla prima apertura dopo ogni installazione o aggiornamento MG4 Energia fa da sola un'**autodiagnosi** e mostra il
risultato riga per riga (ok, sistemato, manca, non presente). Non manda comandi all'auto.

- **Sistema**: software dell'auto, permesso di sistema, servizio di accessibilità e permessi dell'auto (quelli che
  mancano li attiva da sola quando può), app Energia originale, animazione di ricarica (se manca la scarica), invio
  dei log.
- **Dati dell'auto**: cerca la fonte che risponde (prima quella prevista per il modello, poi l'altra), legge ogni dato
  tre volte e segna cosa c'è e cosa no. Quello che sull'auto non si legge viene spento nella schermata, con il motivo.
- **Prova dei comandi**, da sola dopo ogni aggiornamento, con l'auto accesa, ferma in P e senza cavo (prima 5
  secondi con «Annulla»; si spegne in Impostazioni → Controlli): cambia un valore alla volta (limite, corrente,
  orari, programmazione, riscaldamento, soglia V2L), controlla che l'auto lo rilegga e lo rimette subito com'era.
  Avvio e stop di ricarica e V2L non vengono toccati. Un comando la cui prova non riesce resta spento finché una
  nuova prova non va a buon fine.

Si può rifare quando si vuole da Impostazioni → Controlli. Ogni autodiagnosi e ogni prova mandano il loro log.

### App Energia originale

L'app originale **non viene modificata né disattivata**. MG4 Energia si apre al suo posto solo se l'autodiagnosi ha
letto i dati principali (stato, batteria, limite, corrente, avvio, marcia o velocità) su quella versione dell'app
originale. Se no resta l'originale e l'autodiagnosi si ripete da sola, al massimo ogni 6 ore.

- Interruttore **«Usa MG4 Energia al posto dell'originale»** nelle impostazioni.
- Pulsante **«Apri l'app Energia originale»**: la apre e per 2 minuti non la copre.
- Protezione anti-ciclo: se l'originale si riapre troppe volte di seguito, la sostituzione si ferma per 2 minuti.

### Installazione

```bash
adb install -r -f MG4Energia-0.2.6.apk
```

L'APK è firmato con la chiave di piattaforma, come le altre app MG4. Alla prima apertura MG4 Energia attiva da sola il
suo servizio di accessibilità (serve solo per sapere quando si apre l'app originale, non legge lo schermo) e fa
l'autodiagnosi.

### Aggiornamenti

MG4 Energia controlla da sola gli aggiornamenti dopo l'accensione e ogni 6 ore e, se c'è una versione nuova, lo
dice all'apertura con il pulsante «Aggiorna». Si può controllare anche a mano: Impostazioni → Sistema → **Controlla**. In tutti e due i casi legge `releases/latest.json` di questo repository, scarica l'APK, controlla
dimensione, impronta SHA-256 e firma, poi lo installa.

### Tornare all'app originale

Spegni l'interruttore «Usa MG4 Energia al posto dell'originale». Per il tagliando c'è **Impostazioni → Sistema →
Modalità officina** (1, 3 o 7 giorni): resta l'app originale e l'app torna da sola alla scadenza. Oppure disinstalla
(Impostazioni → Sistema → Disinstalla, o da MG4 Store):

```bash
adb uninstall com.mg4.energia
```

### ABRP (A Better Routeplanner)

Impostazioni → **Collegamenti** → «ABRP – dati dal vivo». In ABRP apri le impostazioni dell'auto → Dati dal vivo →
Collega → **Generico**, copia il token e incollalo in MG4 Energia, poi accendi «Invia i dati ad ABRP».

- Si inviano solo i dati che l'auto dà davvero: percentuale, potenza, tensione e corrente della batteria, velocità,
  ricarica in corso (AC o DC), auto parcheggiata e, dove si legge, la temperatura esterna. La posizione solo se
  «Invia anche la posizione» è acceso (di serie sì).
- Ogni 10 secondi in marcia, ogni minuto da ferma o in ricarica, niente ad auto spenta. Consumo dati: circa 0,4 MB
  l'ora in marcia. Senza rete si tiene solo l'ultimo pacchetto e si riprova dopo 1, 2, 5 minuti, poi ogni 5.
- Il token, la posizione, la velocità e gli orari non finiscono mai nei log. Se ABRP rifiuta il token l'invio si ferma
  finché non ne inserisci uno nuovo. In modalità officina l'invio è in pausa.

### Segnalare un problema

Impostazioni → Sistema → **Invia** (nessun dato personale: niente telaio, posizione o contatti). Poi scrivi nel gruppo
Telegram o apri una issue, dicendo il software dell'auto (es. SWI68 R69) e cosa è successo.

### Sostieni il progetto

MG4 Energia è e resterà **gratuita**. Se ti è utile e ti va di contribuire alle ore passate a svilupparla e provarla
in auto, puoi lasciare un'offerta: è del tutto **volontaria** e **non c'è un importo minimo**, puoi donare quello che
vuoi. Anche una stella al repository o una segnalazione di un problema sono un aiuto prezioso. Grazie!

Anche solo **2 €** sono un aiuto prezioso per continuare a sviluppare e provare in auto le nuove versioni.

[![Offrimi un caffè con PayPal](https://img.shields.io/badge/Offrimi%20un%20caff%C3%A8-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Versioni

#### 0.2.6
- ABRP: dati dal vivo verso A Better Routeplanner (Impostazioni → Collegamenti), con il token dell'auto; posizione facoltativa.
- Ricariche: quando l'infotainment resta spento durante la ricarica, i kWh mancanti si stimano dalla percentuale e la ricarica è «con stima» invece di «parziale». Le letture senza dati non chiudono più la ricarica a metà; il servizio dell'auto si ricollega da solo.
- Consumi: sulla SWI132 si leggono i valori giusti (come l'app originale); i valori che l'auto non dà mostrano «--» con «non disponibile su questa auto».
- Ricarica: tasto «Sblocca connettore», solo con il cavo collegato e il connettore bloccato.
- Sistema: modalità officina (1, 3 o 7 giorni); «Disinstalla» funziona anche sulla SWI133 e, se non riesce, indica MG4 Store.
- Dopo un aggiornamento, una finestra con le novità della versione.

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

---

## English

### Features

MG4 Energy rebuilds the car's Energy app (charging and consumption) with the MG4 launcher look. It is a single app for
every software: it detects the model by itself and uses the same data source as the original app.

- **Charging**: battery level, charging status, power in kW, expected end time and time left, range. On top there is
  the launcher's charging animation (plug in, charging, done, unplug) with your car's colour and wheels: the same ones
  chosen in the MG4 launcher (from the version that shares them), otherwise they are chosen in the settings.
- **Charge limit** from 40 to 100 %, **AC current** (6, 8, 16 A or maximum), charging **start and stop**,
  **connector unlock** (only with the cable plugged in and the connector locked).
- **Schedule**: scheduled charging with start and end, «continue to the limit after the end» and **smart battery
  heating**, with the outside temperature.
- **Consumption**: average, total, climate and accessories, recovered energy and km, since start or since the last
  charge, with the trend chart.
- Real-time **DC curve** during fast charging, and **Statistics**: AC and DC kWh per day and week, list of recent
  charges (recorded automatically, only in the app), export as CSV or delete. If the infotainment stays off during a
  charge, the missing kWh are estimated from the percentage («estimated»).
- **ABRP**: live data to A Better Routeplanner, with the car token (see below).
- **Workshop mode** for servicing: for 1, 3 or 7 days the original app stays.
- **V2L** (only if the car has it): status, minimum level from 20 to 80 %, time and range at the end of discharge,
  start and stop.
- Day/night **theme** like the launcher, or Light or Dark. **8 languages**: Italian, English, Spanish, German,
  Portuguese, French, Turkish and Polish.

Where the data comes from:

| Software | Original Energy app | Data source |
|---|---|---|
| SWI68 | inside Vehicle settings | SAIC vehicle service |
| SWI133 | «chargesettings» app | SAIC vehicle service |
| SWI69, SWI132 | «saicev» app | Android CarService (battery manager) |

### Commands and safety

Every command follows the same steps:

1. you choose and the command is sent at once, **without confirmation** and without windows: the result appears in a
   small notice at the top;
2. right before sending, **gear, speed and status** are read again: the car must be stopped in **P** and switched on
   (otherwise the battery takes no commands). For example, charging does not start during a V2L discharge;
3. the command is sent and the value is **read back** for up to 4 seconds;
4. the result goes into the **log**: value before, value sent, value read back, outcome.

While the car is moving the commands are off and only the data is shown.

### Self-check on first start

The first time it opens after each install or update, MG4 Energy runs a **self-check** by itself and shows the result
line by line (ok, fixed, missing, not fitted). It sends no commands to the car.

- **System**: car software, system permission, accessibility service and car permissions (missing ones are enabled
  by itself when possible), original Energy app, charging animation (downloaded if missing), log upload.
- **Car data**: it looks for the source that answers (first the one expected for the model, then the other), reads
  every value three times and marks what is there and what is not. Whatever cannot be read on the car is turned off
  on screen, with the reason.
- **Command test**, by itself after each update, with the car on, stopped in P and unplugged (first 5 seconds with
  «Cancel»; it can be turned off in Settings → Checks): it changes one value at a time (limit,
  current, times, schedule, heating, V2L limit), checks that the car reads it back and sets it straight back.
  Charging and V2L start and stop are not touched. A command whose test fails stays off until a new test passes.

It can be run again at any time from Settings → Checks. Every self-check and every test sends its log.

### Original Energy app

The original app is **neither modified nor disabled**. MG4 Energy opens instead of it only if the self-check read the
main values (status, battery, limit, current, start, gear or speed) on that version of the original app. Otherwise the
original stays and the self-check repeats by itself, at most every 6 hours.

- **«Use MG4 Energy instead of the original»** switch in the settings.
- **«Open the original Energy app»** button: it opens it and does not cover it for 2 minutes.
- Loop protection: if the original reopens too many times in a row, the replacement pauses for 2 minutes.

### Installation

```bash
adb install -r -f MG4Energia-0.2.6.apk
```

The APK is signed with the platform key, like the other MG4 apps. When first opened, MG4 Energy enables its own
accessibility service (only used to know when the original app opens, it does not read the screen) and runs the
self-check.

### Updates

MG4 Energy checks for updates by itself after start-up and every 6 hours and, when a new version is out, says so
when it opens, with an «Update» button. You can also check by hand: Settings → System → **Check**. Either way it
reads `releases/latest.json` from this repository, downloads the APK, checks size,
SHA-256 fingerprint and signature, then installs it.

### Back to the original app

Turn off «Use MG4 Energy instead of the original». For servicing there is **Settings → System → Workshop mode** (1, 3
or 7 days): the original app stays and the app comes back by itself when it ends. Or uninstall (Settings → System →
Uninstall, or from MG4 Store):

```bash
adb uninstall com.mg4.energia
```

### ABRP (A Better Routeplanner)

Settings → **Connections** → «ABRP – live data». In ABRP open the car settings → Live data → Link → **Generic**, copy
the token and paste it into MG4 Energy, then turn on «Send data to ABRP».

- Only data the car really gives is sent: state of charge, battery power, voltage and current, speed, charging (AC or
  DC), parked and, where readable, the outside temperature. The position only if «Also send the position» is on (on
  by default).
- Every 10 seconds while driving, every minute when parked or charging, nothing with the car off. Data use: about
  0.4 MB per hour while driving. Without network only the last packet is kept and it retries after 1, 2, 5 minutes,
  then every 5.
- The token, the position, the speed and times never end up in the logs. If ABRP rejects the token, sending stops
  until you enter a new one. In workshop mode sending is paused.

### Reporting a problem

Settings → System → **Send** (no personal data: no VIN, location or contacts). Then write in the Telegram group or open an
issue, with the car software (e.g. SWI68 R69) and what happened.

### Support the project

MG4 Energy is and will stay **free**. If it is useful to you and you would like to support the hours spent developing
and testing it in the car, you can leave a donation: it is completely **voluntary** and **there is no minimum amount**,
give whatever you like. A star on the repository or a bug report also help a lot. Thank you!

Even just **€2** is a great help to keep developing and testing new versions in the car.

[![Buy me a coffee with PayPal](https://img.shields.io/badge/Buy%20me%20a%20coffee-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Changelog

#### 0.2.6
- ABRP: live data to A Better Routeplanner (Settings → Connections), with the car token; position optional.
- Charges: when the infotainment stays off during charging, the missing kWh are estimated from the percentage and the charge is «estimated» instead of «partial». Readings without data no longer end a charge halfway; the car service reconnects by itself.
- Consumption: on the SWI132 the right values are read (like the original app); values the car does not give show «--» with «not available on this car».
- Charging: «Unlock connector» button, only with the cable plugged in and the connector locked.
- System: workshop mode (1, 3 or 7 days); «Uninstall» also works on the SWI133 and, if it fails, points to MG4 Store.
- After an update, a window with what's new in the version.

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

---

## Licenza / License

**IT:** MG4 Energia è software libero: il codice di questo repository è pubblicato con licenza [GNU GPL-3.0 o successive (GPL-3.0-or-later)](LICENSE). Puoi usarlo, studiarlo, modificarlo e ridistribuirlo, a condizione di mantenere la stessa licenza, i crediti e il codice sorgente pubblico. È fornito senza alcuna garanzia. Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi. Marchi, loghi, file e materiali di terzi (compresi quelli di MG e SAIC) restano dei rispettivi proprietari.

**EN:** MG4 Energia is free software: the code in this repository is released under the [GNU GPL-3.0 or later (GPL-3.0-or-later)](LICENSE) license. You may use, study, modify and redistribute it, provided you keep the same license, the credits and the source code public. It comes with no warranty. Copyright © 2026 ernestomicco2026-cell and the authors of the contributions. Third-party trademarks, logos, files and materials (including those of MG and SAIC) belong to their owners.

# MG4 Energia

<p align="center"><img src="docs/hero.png" alt="MG4 Energia per l'infotainment MG4, tema notte e giorno (simulazione) · MG4 Energy for the MG4 infotainment, night and day theme (mock-up)" width="100%"></p>

<p align="center">
<b>Ricarica, programmazione, consumi, V2L e ABRP per l'infotainment MG4</b><br>
<i>Charging, scheduling, consumption, V2L and ABRP for the MG4 infotainment</i>
</p>

<p align="center">
<a href="releases/MG4Energia-0.2.7.apk"><img alt="Scarica / Download 0.2.7" src="https://img.shields.io/badge/Scarica%20%2F%20Download-0.2.7-2ea44f?style=for-the-badge&logo=android&logoColor=white"></a>
<a href="https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT"><img alt="Sostieni il progetto con PayPal · Support the project with PayPal" src="https://img.shields.io/badge/Sostieni%20%2F%20Support-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white"></a>
</p>

<p align="center">
🇮🇹 <a href="#italiano">Italiano</a> · 🇬🇧 <a href="#english">English</a> ·
<a href="#versioni">Novità</a> / <a href="#changelog">What's new</a>
</p>

> ⚠️ **Compatibilità / Compatibility:** **un unico APK** per **SWI68 SAIC 1.0+** (MG4), **SWI69 Color Radio**
> (MG4 MY23), **SWI132** (MG4 MY24) e **SWI133** (MG4 Luxury MY24): il software dell'auto si riconosce da solo.
> <br>**One APK** for **SWI68 SAIC 1.0+** (MG4), **SWI69 Color Radio** (MG4 MY23), **SWI132** (MG4 MY24) and **SWI133**
> (MG4 Luxury MY24): the car software is detected by itself.

> [!CAUTION]
> **Progetto amatoriale e non ufficiale**, non affiliato a MG Motor o SAIC Motor. Manda comandi alla batteria (limite,
> corrente, avvio e stop della ricarica, programmazione, riscaldamento, V2L, sblocco del connettore): installalo e usalo
> **a tuo rischio**, solo ad auto ferma. Può far decadere la garanzia dell'infotainment.
>
> **Hobby project, not official**, not affiliated with MG Motor or SAIC Motor. It sends commands to the battery (limit,
> current, charging start and stop, schedule, heating, V2L, connector unlock): install and use it **at your own risk**,
> only with the car stopped. It may void the infotainment warranty.

---

## Schermate / Screenshots

<table>
<tr>
<td width="50%" valign="top"><img src="docs/energia-0.2.6-ricarica-notte.png" alt="Ricarica" width="100%"><br>
<sub><b>Ricarica</b> con l'animazione del launcher, potenza e fine prevista · <i><b>Charging</b> with the launcher animation, power and expected end</i></sub></td>
<td width="50%" valign="top"><img src="docs/energia-0.2.6-curva-dc-giorno.png" alt="Curva DC" width="100%"><br>
<sub><b>Curva DC</b> in tempo reale nella ricarica rapida · <i><b>DC curve</b> in real time while fast charging</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/energia-0.2.7-viaggi-notte.png" alt="Viaggi" width="100%"><br>
<sub><b>Viaggi</b>: consumo medio per giorno, settimana o mese e ultimi viaggi · <i><b>Trips</b>: average consumption per day, week or month and latest trips</i></sub></td>
<td width="50%" valign="top"><img src="docs/energia-0.2.7-viaggio-grafico-giorno.png" alt="Grafico del viaggio" width="100%"><br>
<sub><b>Grafico del viaggio</b>, con il recupero in verde sotto lo zero · <i><b>Trip chart</b>, with recovery in green below zero</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/energia-0.2.6-statistiche-notte.png" alt="Statistiche" width="100%"><br>
<sub><b>Statistiche</b>: kWh in AC e DC, ultime ricariche · <i><b>Statistics</b>: AC and DC kWh, recent charges</i></sub></td>
<td width="50%" valign="top"><img src="docs/energia-0.2.6-programma-giorno.png" alt="Programma" width="100%"><br>
<sub><b>Programma</b>: ricarica programmata e riscaldamento della batteria · <i><b>Schedule</b>: scheduled charging and battery heating</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/energia-0.2.6-consumi-notte.png" alt="Consumi" width="100%"><br>
<sub><b>Consumi</b> dall'accensione o dall'ultima carica · <i><b>Consumption</b> since start or since the last charge</i></sub></td>
<td width="50%" valign="top"><img src="docs/energia-0.2.6-v2l-giorno.png" alt="V2L" width="100%"><br>
<sub><b>V2L</b> con la soglia minima della scarica · <i><b>V2L</b> with the minimum discharge level</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/energia-0.2.6-collegamenti-notte.png" alt="Collegamenti ABRP" width="100%"><br>
<sub><b>Collegamenti</b>: dati dal vivo verso ABRP · <i><b>Connections</b>: live data to ABRP</i></sub></td>
<td width="50%" valign="top"><img src="docs/energia-0.2.6-sblocca-giorno.png" alt="Sblocca connettore" width="100%"><br>
<sub><b>Sblocca connettore</b>, con il cavo collegato · <i><b>Unlock connector</b>, with the cable plugged in</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="docs/energia-0.2.7-novita-notte.png" alt="Novità della versione" width="100%"><br>
<sub><b>Novità della versione</b>, dopo ogni aggiornamento · <i><b>What's new</b>, after every update</i></sub></td>
<td width="50%" valign="top"><img src="docs/energia-0.2.7-officina-giorno.png" alt="Sistema" width="100%"><br>
<sub><b>Sistema</b>: modalità officina per tutte le app MG4, Licenza e Disinstalla · <i><b>System</b>: workshop mode for all MG4 apps, License and Uninstall</i></sub></td>
</tr>
</table>

<sub>Simulazioni della grafica, valori di esempio · Design mock-ups, example values.</sub>

---

## Italiano

Rifà l'app Energia dell'auto con la grafica del launcher MG4. L'app originale **non viene modificata né disattivata**:
puoi tornarci quando vuoi.

**Indice:** [Cosa fa](#cosa-fa) · [Installazione](#installazione) · [Aggiornamenti](#aggiornamenti) · [ABRP](#abrp) · [Tornare all'originale](#tornare-allapp-originale) · [Problemi](#segnalare-un-problema) · [Sostieni](#sostieni-il-progetto) · [Versioni](#versioni)

### Cosa fa

- **Ricarica:** percentuale, stato, potenza, fine prevista, autonomia. Sopra c'è l'animazione di ricarica del launcher,
  con il colore e i cerchi della tua auto.
- **Comandi:** limite dal 40 al 100 %, corrente AC (6, 8, 16 A o massima), avvio e stop, sblocco del connettore.
- **Programma:** ricarica programmata con inizio e fine, riscaldamento intelligente della batteria.
- **Consumi:** medio, totale, clima e accessori, energia recuperata, con il grafico dell'andamento.
- **Curva DC e statistiche:** curva della ricarica rapida in tempo reale, kWh in AC e DC per giorno e settimana,
  elenco delle ricariche (solo nell'app), esportazione in CSV. Se l'infotainment resta spento durante una ricarica, i
  kWh mancanti si stimano dalla percentuale.
- **Viaggi:** ogni viaggio, dall'accensione allo spegnimento, con durata, km, kWh usati e recuperati, media e batteria
  usata; grafico del consumo (scala da −10 a 30 kWh/100 km, il recupero in verde) e medie per giorno, settimana e mese.
  Restano solo nell'app.
- **V2L** (se l'auto ce l'ha): soglia minima dal 20 all'80 %, tempo e autonomia a fine scarica.
- **ABRP:** dati dal vivo verso A Better Routeplanner.
- **Modalità officina (tutte le app MG4):** per 1, 3 o 7 giorni tornano le app originali MG e si fermano aggiornamenti
  e avvisi di tutte le app MG4.
- **Autodiagnosi** al primo avvio: controlla permessi e dati dell'auto, sistema da sola quello che può e spegne quello
  che sull'auto non si legge.
- **Tema** giorno e notte: segue MG4 Launcher. **8 lingue:** italiano, inglese, spagnolo, tedesco, portoghese, francese,
  turco e polacco.

Ogni comando parte solo ad auto ferma in **P**: l'app ricontrolla l'auto subito prima dell'invio, rilegge il valore
dopo e scrive l'esito nel log. In marcia si vedono solo i dati.

### Installazione

**Da MG4 Store**
Apri [MG4 Store](https://github.com/ernestomicco2026-cell/store) (è già nel launcher MG4), scegli MG4 Energia e tocca
**Installa**.

**Da chiavetta USB**
1. Scarica l'APK con il pulsante in alto e copialo su una chiavetta **FAT32** o **exFAT**.
2. Nell'auto apri un file manager e tocca l'APK.
3. Se Android lo chiede, attiva **Consenti da questa fonte**, torna indietro e tocca **Installa**.

**Da computer, con [adb](https://developer.android.com/tools/releases/platform-tools)**

```bash
adb install -r -f MG4Energia-0.2.7.apk
```

Alla prima apertura MG4 Energia attiva il suo servizio di accessibilità (serve solo a sapere quando si apre l'app
originale, non legge lo schermo) e fa l'autodiagnosi. Sostituisce l'app originale solo se l'autodiagnosi ha letto i dati
principali.

### Aggiornamenti

L'app controlla da sola se c'è una versione nuova. In Wi-Fi la scarica; con la connessione dati dell'auto prima chiede,
con il peso in MB. Si può controllare anche a mano da Impostazioni → Sistema → **Controlla**. Puoi aggiornarla anche da
[MG4 Store](https://github.com/ernestomicco2026-cell/store).

### ABRP

Impostazioni → **Collegamenti**. In ABRP apri le impostazioni dell'auto → Dati dal vivo → Collega → **Generico**, copia
il token, incollalo in MG4 Energia e accendi «Invia i dati ad ABRP».

- Partono solo i dati che l'auto dà davvero: percentuale, potenza, tensione, corrente, velocità, ricarica in corso,
  auto parcheggiata e, dove si legge, la temperatura esterna. La posizione solo se l'interruttore è acceso.
- Ogni 10 secondi in marcia, ogni minuto da ferma o in ricarica, niente ad auto spenta: circa 0,4 MB l'ora in marcia.
- Il token, la posizione e la velocità non finiscono mai nei log.

### Tornare all'app originale

- **Per un momento:** Impostazioni → App originale → «App Energia originale» → **Apri**.
- **Per sempre, senza disinstallare:** spegni «Usa MG4 Energia al posto dell'originale».
- **Per il tagliando:** Impostazioni → Sistema → **Modalità officina (tutte le app MG4)**, per 1, 3 o 7 giorni, poi
  **Attiva**. Vale per tutte le app MG4 e finisce da sola; **Termina** la chiude prima.
- **Disinstallare:** Impostazioni → Sistema → **Disinstalla**, oppure da MG4 Store.

### Segnalare un problema

Tocca Impostazioni → Sistema → **Invia** (log senza dati personali: niente telaio, posizione o contatti). Poi apri una
[segnalazione](https://github.com/ernestomicco2026-cell/MG4-Energy/issues) o scrivi nel gruppo Telegram, dicendo il
software dell'auto (per esempio SWI68 R69) e cosa è successo.

### Sostieni il progetto

MG4 Energia è e resterà **gratuita**. Se ti è utile puoi lasciare un'offerta **volontaria**, senza importo minimo: anche
**2 €** sono un aiuto prezioso. Lo sono anche una stella al repository o una segnalazione. Grazie!

[![Offrimi un caffè con PayPal](https://img.shields.io/badge/Offrimi%20un%20caff%C3%A8-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Versioni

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

Versioni precedenti: [`CHANGELOG.md`](CHANGELOG.md).

---

## English

It rebuilds the car's Energy app with the MG4 launcher look. The original app is **neither modified nor disabled**: you
can go back whenever you want.

**Contents:** [Features](#features) · [Installation](#installation) · [Updates](#updates) · [ABRP](#abrp-1) · [Going back](#going-back-to-the-original-app) · [Problems](#reporting-a-problem) · [Support](#support-the-project) · [Changelog](#changelog)

### Features

- **Charging:** battery level, status, power, expected end, range. On top there is the launcher's charging animation,
  with your car's colour and wheels.
- **Commands:** limit from 40 to 100 %, AC current (6, 8, 16 A or maximum), start and stop, connector unlock.
- **Schedule:** scheduled charging with start and end, smart battery heating.
- **Consumption:** average, total, climate and accessories, recovered energy, with the trend chart.
- **DC curve and statistics:** real-time fast-charging curve, AC and DC kWh per day and week, list of charges (only in
  the app), CSV export. If the infotainment stays off during a charge, the missing kWh are estimated from the percentage.
- **Trips:** every trip, from switching on to switching off, with duration, km, kWh used and recovered, average and
  battery used; consumption chart (scale from −10 to 30 kWh/100 km, recovery in green) and averages per day, week and
  month. They stay only in the app.
- **V2L** (if the car has it): minimum level from 20 to 80 %, time and range at the end of discharge.
- **ABRP:** live data to A Better Routeplanner.
- **Workshop mode (all MG4 apps):** for 1, 3 or 7 days the original MG apps come back and updates and notices of all
  MG4 apps stop.
- **Self-check** on first start: it checks permissions and car data, fixes what it can by itself and turns off whatever
  cannot be read on the car.
- Day and night **theme**: it follows MG4 Launcher. **8 languages:** Italian, English, Spanish, German, Portuguese, French,
  Turkish and Polish.

Every command is sent only with the car stopped in **P**: the app checks the car again right before sending, reads the
value back afterwards and writes the result in the log. While driving you only see the data.

### Installation

**From MG4 Store**
Open [MG4 Store](https://github.com/ernestomicco2026-cell/store) (already included in the MG4 launcher), pick MG4
Energia and tap **Install**.

**From a USB stick**
1. Download the APK with the button at the top and copy it to a **FAT32** or **exFAT** stick.
2. In the car, open a file manager and tap the APK.
3. If Android asks, turn on **Allow from this source**, go back and tap **Install**.

**From a computer, with [adb](https://developer.android.com/tools/releases/platform-tools)**

```bash
adb install -r -f MG4Energia-0.2.7.apk
```

On first opening MG4 Energy turns on its accessibility service (only to know when the original app opens, it does not
read the screen) and runs the self-check. It replaces the original app only if the self-check has read the main data.

### Updates

The app checks for new versions by itself. On Wi-Fi it downloads them; on the car's data connection it asks first,
showing the size in MB. You can also check by hand in Settings → System → **Check**. You can update it from
[MG4 Store](https://github.com/ernestomicco2026-cell/store) too.

### ABRP

Settings → **Connections**. In ABRP open the car settings → Live data → Link → **Generic**, copy the token, paste it into
MG4 Energy and turn on «Send data to ABRP».

- Only data the car really gives is sent: state of charge, power, voltage, current, speed, charging, parked and, where
  readable, the outside temperature. The position only if its switch is on.
- Every 10 seconds while driving, every minute when parked or charging, nothing with the car off: about 0.4 MB per hour
  while driving.
- The token, the position and the speed never end up in the logs.

### Going back to the original app

- **For a moment:** Settings → Original app → «Original Energy app» → **Open**.
- **For good, without uninstalling:** turn off «Use MG4 Energy instead of the original».
- **For servicing:** Settings → System → **Workshop mode (all MG4 apps)**, for 1, 3 or 7 days, then **Turn on**. It
  applies to all MG4 apps and ends by itself; **End** stops it earlier.
- **Uninstalling:** Settings → System → **Uninstall**, or from MG4 Store.

### Reporting a problem

Tap Settings → System → **Send** (logs without personal data: no VIN, position or contacts). Then open an
[issue](https://github.com/ernestomicco2026-cell/MG4-Energy/issues) or write in the Telegram group, with the car
software (for example SWI68 R69) and what happened.

### Support the project

MG4 Energy is and will stay **free**. If you find it useful you can leave a **voluntary** donation, with no minimum
amount: even **€2** is a precious help. So are a star on the repository or a problem report. Thank you!

[![Buy me a coffee with PayPal](https://img.shields.io/badge/Buy%20me%20a%20coffee-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Changelog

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

Earlier versions: [`CHANGELOG.md`](CHANGELOG.md).

---

## Ringraziamenti / Thanks

- **[mailnicolacalabro-ui](https://github.com/ernestomicco2026-cell/MG4-Energy/issues/1):** l'idea della curva DC e delle statistiche delle ricariche · the idea of the DC curve and the charging statistics.
- **[systeleinfo](https://github.com/ernestomicco2026-cell/MG4-Energy/issues/2):** la segnalazione sul consumo medio · the report about the average consumption.
- **Tutti gli utenti** che mandano log e segnalazioni · **All the users** who send logs and reports.

## Licenza / License

**IT:** MG4 Energia è software libero: il codice è pubblicato con licenza [GNU GPL-3.0 o successive (GPL-3.0-or-later)](LICENSE). Puoi usarlo, studiarlo, modificarlo e ridistribuirlo, a condizione di mantenere la stessa licenza, i crediti e il codice sorgente pubblico. È fornito senza alcuna garanzia. Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi. Le animazioni di ricarica vengono dal repository di MG4 Launcher, con la sua licenza. Marchi, loghi e materiali di terzi (compresi quelli di MG e SAIC) restano dei rispettivi proprietari.

**EN:** MG4 Energy is free software: the code is released under the [GNU GPL-3.0 or later (GPL-3.0-or-later)](LICENSE) license. You may use, study, modify and redistribute it, provided you keep the same license, the credits and the source code public. It comes with no warranty. Copyright © 2026 ernestomicco2026-cell and the authors of the contributions. The charging animations come from the MG4 Launcher repository, under its license. Third-party trademarks, logos and materials (including those of MG and SAIC) belong to their owners.

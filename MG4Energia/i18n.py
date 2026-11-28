#!/usr/bin/env python3
"""Genera app/res/values*/strings.xml di MG4 Energia in 8 lingue (come MG4 Clima e il launcher MG4).

Ogni voce: chiave -> (it, en, es, de, pt, fr, tr, pl). L'inglese è la lingua di riserva (cartella values/).
Uso: python3 i18n.py   (poi ./build.sh per compilare)
"""
import os
import re
import sys

LANGS = ["it", "en", "es", "de", "pt", "fr", "tr", "pl"]

S = {
    "app_name": ("MG4 Energia", "MG4 Energy", "MG4 Energía", "MG4 Energie", "MG4 Energia", "MG4 Énergie", "MG4 Enerji", "MG4 Energia"),
    "a11y_desc": (
        "Apre MG4 Energia quando si apre l'app Energia originale, solo dopo la verifica riuscita. Legge solo quale app è in primo piano.",
        "Opens MG4 Energy when the original Energy app is opened, only after a successful check. It only reads which app is in the foreground.",
        "Abre MG4 Energía cuando se abre la app Energía original, solo tras una verificación correcta. Solo lee qué app está en primer plano.",
        "Öffnet MG4 Energie, wenn die Original-Energie-App geöffnet wird, erst nach erfolgreicher Prüfung. Liest nur, welche App im Vordergrund ist.",
        "Abre o MG4 Energia quando se abre a app Energia original, só depois de uma verificação bem-sucedida. Lê apenas qual app está em primeiro plano.",
        "Ouvre MG4 Énergie quand l'appli Énergie d'origine s'ouvre, seulement après une vérification réussie. Lit seulement l'appli au premier plan.",
        "Orijinal Enerji uygulaması açıldığında, yalnızca başarılı bir kontrolden sonra MG4 Enerji'yi açar. Yalnızca ön plandaki uygulamayı okur.",
        "Otwiera MG4 Energia, gdy otwierana jest oryginalna aplikacja Energia, tylko po udanym sprawdzeniu. Odczytuje tylko, która aplikacja jest na wierzchu."),

    # ---- schede
    "tab_charge": ("Ricarica", "Charging", "Carga", "Laden", "Carga", "Recharge", "Şarj", "Ładowanie"),
    "tab_schedule": ("Programma", "Schedule", "Programa", "Zeitplan", "Programa", "Programme", "Program", "Harmonogram"),
    "tab_consumption": ("Consumi", "Consumption", "Consumo", "Verbrauch", "Consumo", "Consommation", "Tüketim", "Zużycie"),
    "tab_v2l": ("V2L", "V2L", "V2L", "V2L", "V2L", "V2L", "V2L", "V2L"),
    "tab_settings": ("Impostazioni", "Settings", "Ajustes", "Einstellungen", "Definições", "Réglages", "Ayarlar", "Ustawienia"),

    # ---- stato della ricarica (BMS_CHRG_STS)
    "st_0": ("Cavo scollegato", "Cable unplugged", "Cable desconectado", "Kabel getrennt", "Cabo desligado", "Câble débranché", "Kablo takılı değil", "Kabel odłączony"),
    "st_1": ("Ricarica AC", "AC charging", "Carga AC", "AC-Laden", "Carga AC", "Recharge AC", "AC şarj", "Ładowanie AC"),
    "st_2": ("Carica completata", "Charging complete", "Carga completada", "Laden abgeschlossen", "Carga concluída", "Recharge terminée", "Şarj tamamlandı", "Ładowanie zakończone"),
    "st_3": ("Bilanciamento", "Balancing", "Equilibrado", "Ausgleich", "Equilíbrio", "Équilibrage", "Dengeleme", "Wyrównywanie"),
    "st_4": ("Errore di ricarica", "Charging fault", "Error de carga", "Ladefehler", "Erro de carga", "Erreur de recharge", "Şarj hatası", "Błąd ładowania"),
    "st_5": ("Connessione…", "Connecting…", "Conectando…", "Verbinde…", "A ligar…", "Connexion…", "Bağlanıyor…", "Łączenie…"),
    "st_6": ("Collegato, non riconosciuto", "Connected, not recognised", "Conectado, no reconocido", "Verbunden, nicht erkannt", "Ligado, não reconhecido", "Branché, non reconnu", "Bağlı, tanınmadı", "Podłączony, nierozpoznany"),
    "st_7": ("Collegato, non in carica", "Connected, not charging", "Conectado, sin cargar", "Verbunden, lädt nicht", "Ligado, sem carregar", "Branché, sans recharge", "Bağlı, şarj olmuyor", "Podłączony, nie ładuje"),
    "st_8": ("Ricarica interrotta", "Charging stopped", "Carga interrumpida", "Laden unterbrochen", "Carga interrompida", "Recharge interrompue", "Şarj durduruldu", "Ładowanie przerwane"),
    "st_9": ("Ricarica programmata", "Scheduled charging", "Carga programada", "Geplantes Laden", "Carga programada", "Recharge programmée", "Planlı şarj", "Ładowanie zaplanowane"),
    "st_10": ("Ricarica rapida DC", "DC fast charging", "Carga rápida DC", "DC-Schnellladen", "Carga rápida DC", "Recharge rapide DC", "DC hızlı şarj", "Szybkie ładowanie DC"),
    "st_11": ("V2L collegato", "V2L connected", "V2L conectado", "V2L verbunden", "V2L ligado", "V2L branché", "V2L bağlı", "V2L podłączony"),
    "st_12": ("In ricarica", "Charging", "Cargando", "Lädt", "A carregar", "En recharge", "Şarj oluyor", "Ładowanie"),
    "st_13": ("Scarica in corso", "Discharging", "Descargando", "Entlädt", "A descarregar", "Décharge en cours", "Deşarj oluyor", "Rozładowywanie"),
    "st_14": ("Scarica interrotta", "Discharge stopped", "Descarga interrumpida", "Entladen unterbrochen", "Descarga interrompida", "Décharge interrompue", "Deşarj durduruldu", "Rozładowanie przerwane"),
    "st_15": ("Scarica finita", "Discharge complete", "Descarga terminada", "Entladen beendet", "Descarga concluída", "Décharge terminée", "Deşarj tamamlandı", "Rozładowanie zakończone"),
    "st_16": ("Ricarica senza fili", "Wireless charging", "Carga inalámbrica", "Kabelloses Laden", "Carga sem fios", "Recharge sans fil", "Kablosuz şarj", "Ładowanie bezprzewodowe"),
    "st_unknown": ("Stato non letto", "Status not read", "Estado no leído", "Status nicht gelesen", "Estado não lido", "État non lu", "Durum okunamadı", "Stan nieodczytany"),
    "st_v2l_unplugged": ("Collega l'adattatore V2L", "Plug in the V2L adapter", "Conecta el adaptador V2L", "V2L-Adapter anschließen", "Liga o adaptador V2L", "Branche l'adaptateur V2L", "V2L adaptörünü tak", "Podłącz adapter V2L"),

    # ---- motivi di interruzione (BMS_CHRG_SP_RSN)
    "reason_1": ("Rete elettrica anomala", "Mains supply fault", "Red eléctrica anómala", "Netzstörung", "Rede elétrica anómala", "Réseau électrique anormal", "Şebeke arızası", "Usterka sieci"),
    "reason_2": ("Presa di ricarica surriscaldata", "Charging port overheated", "Toma de carga sobrecalentada", "Ladeanschluss überhitzt", "Tomada de carga sobreaquecida", "Prise de recharge en surchauffe", "Şarj soketi aşırı ısındı", "Gniazdo ładowania przegrzane"),
    "reason_3": ("Connettore inserito male", "Connector not inserted correctly", "Conector mal insertado", "Stecker falsch eingesteckt", "Conector mal inserido", "Connecteur mal inséré", "Konnektör yanlış takıldı", "Wtyczka źle włożona"),
    "reason_4": ("Colonnina non compatibile", "Charging station not compatible", "Punto de carga no compatible", "Ladestation nicht kompatibel", "Posto de carga não compatível", "Borne non compatible", "Şarj istasyonu uyumsuz", "Stacja ładowania niezgodna"),
    "reason_9": ("Errore del blocco della presa", "Charging lock fault", "Error del bloqueo del conector", "Fehler der Steckerverriegelung", "Erro do bloqueio do conector", "Erreur du verrouillage de la prise", "Soket kilidi hatası", "Błąd blokady wtyczki"),
    "reason_other": ("Ricarica interrotta (codice %1$d)", "Charging stopped (code %1$d)", "Carga interrumpida (código %1$d)", "Laden unterbrochen (Code %1$d)", "Carga interrompida (código %1$d)", "Recharge interrompue (code %1$d)", "Şarj durdu (kod %1$d)", "Ładowanie przerwane (kod %1$d)"),

    # ---- Ricarica
    "r_power": ("Potenza", "Power", "Potencia", "Leistung", "Potência", "Puissance", "Güç", "Moc"),
    "r_range": ("Autonomia", "Range", "Autonomía", "Reichweite", "Autonomia", "Autonomie", "Menzil", "Zasięg"),
    "r_end": ("fine prevista · fra %1$s", "expected end · in %1$s", "fin prevista · en %1$s", "voraussichtliches Ende · in %1$s", "fim previsto · daqui a %1$s", "fin prévue · dans %1$s", "tahmini bitiş · %1$s sonra", "przewidywany koniec · za %1$s"),
    "r_no_cable": ("Collega il cavo per caricare", "Plug in the cable to charge", "Conecta el cable para cargar", "Kabel anschließen, um zu laden", "Liga o cabo para carregar", "Branche le câble pour recharger", "Şarj için kabloyu tak", "Podłącz kabel, aby ładować"),
    "r_anim_loading": ("Animazione in preparazione…", "Preparing the animation…", "Preparando la animación…", "Animation wird vorbereitet…", "A preparar a animação…", "Animation en préparation…", "Animasyon hazırlanıyor…", "Przygotowanie animacji…"),
    "r_limit_title": ("Limite di ricarica", "Charge limit", "Límite de carga", "Ladelimit", "Limite de carga", "Limite de recharge", "Şarj sınırı", "Limit ładowania"),
    "r_at_limit": ("%1$s al limite", "%1$s at the limit", "%1$s en el límite", "%1$s beim Limit", "%1$s no limite", "%1$s à la limite", "sınırda %1$s", "%1$s przy limicie"),
    "r_limit_unknown": ("Limite non letto", "Limit not read", "Límite no leído", "Limit nicht gelesen", "Limite não lido", "Limite non lue", "Sınır okunamadı", "Limit nieodczytany"),
    "r_current_title": ("Corrente di ricarica AC", "AC charging current", "Corriente de carga AC", "AC-Ladestrom", "Corrente de carga AC", "Courant de recharge AC", "AC şarj akımı", "Prąd ładowania AC"),
    "r_current_max": ("Max", "Max", "Máx", "Max", "Máx", "Max", "Maks", "Maks"),
    "r_start": ("Avvia ricarica", "Start charging", "Iniciar carga", "Laden starten", "Iniciar carga", "Démarrer la recharge", "Şarjı başlat", "Rozpocznij ładowanie"),
    "r_stop": ("Termina ricarica", "Stop charging", "Detener carga", "Laden beenden", "Parar carga", "Arrêter la recharge", "Şarjı durdur", "Zakończ ładowanie"),
    "dur_hm": ("%1$d h %2$d min", "%1$d h %2$d min", "%1$d h %2$d min", "%1$d h %2$d min", "%1$d h %2$d min", "%1$d h %2$d min", "%1$d sa %2$d dk", "%1$d godz. %2$d min"),
    "dur_m": ("%1$d min", "%1$d min", "%1$d min", "%1$d min", "%1$d min", "%1$d min", "%1$d dk", "%1$d min"),

    # ---- Programma
    "p_need_on": ("Accendi prima la ricarica programmata: gli orari valgono solo quando è accesa", "Turn scheduled charging on first: the times only apply when it is on", "Activa primero la carga programada: las horas solo valen cuando está activa", "Schalte zuerst das geplante Laden ein: die Zeiten gelten nur, wenn es an ist", "Liga primeiro a carga programada: as horas só valem quando está ligada", "Active d'abord la recharge programmée : les heures ne comptent que lorsqu'elle est active", "Önce programlı şarjı aç: saatler yalnızca açıkken geçerli", "Najpierw włącz ładowanie według harmonogramu: godziny działają tylko, gdy jest włączone"),
    "p_title": ("Ricarica programmata", "Scheduled charging", "Carga programada", "Geplantes Laden", "Carga programada", "Recharge programmée", "Planlı şarj", "Ładowanie zaplanowane"),
    "p_sub": ("Carica ogni giorno in questa fascia oraria", "Charges every day in this time window", "Carga cada día en esta franja horaria", "Lädt jeden Tag in diesem Zeitfenster", "Carrega todos os dias neste intervalo", "Recharge chaque jour dans cette plage horaire", "Her gün bu saat aralığında şarj eder", "Ładuje codziennie w tym przedziale godzin"),
    "p_start": ("Inizio", "Start", "Inicio", "Beginn", "Início", "Début", "Başlangıç", "Początek"),
    "p_end": ("Fine", "End", "Fin", "Ende", "Fim", "Fin", "Bitiş", "Koniec"),
    "p_until_limit": ("fino al limite", "until the limit", "hasta el límite", "bis zum Limit", "até ao limite", "jusqu'à la limite", "sınıra kadar", "do limitu"),
    "p_continue": ("Continua fino al limite dopo la fine", "Continue to the limit after the end", "Seguir hasta el límite tras el fin", "Nach dem Ende bis zum Limit weiterladen", "Continuar até ao limite depois do fim", "Continuer jusqu'à la limite après la fin", "Bitişten sonra sınıra kadar devam et", "Kontynuuj do limitu po końcu"),
    "p_continue_sub": ("Se a fine fascia non è arrivata al limite, continua", "If it has not reached the limit by the end time, it carries on", "Si al final no ha llegado al límite, sigue", "Ist das Limit zum Endzeitpunkt nicht erreicht, lädt sie weiter", "Se no fim não chegou ao limite, continua", "Si la limite n'est pas atteinte à la fin, elle continue", "Bitişte sınıra ulaşmadıysa devam eder", "Jeśli do końca nie osiągnie limitu, ładuje dalej"),
    "p_piles": ("Vale per", "Applies to", "Se aplica a", "Gilt für", "Aplica-se a", "S'applique à", "Geçerli olduğu yer", "Dotyczy"),
    "p_all": ("Tutti i caricatori", "All chargers", "Todos los cargadores", "Alle Ladegeräte", "Todos os carregadores", "Toutes les bornes", "Tüm şarj cihazları", "Wszystkie ładowarki"),
    "p_mg": ("Solo caricatore MG", "MG charger only", "Solo cargador MG", "Nur MG-Ladegerät", "Só carregador MG", "Borne MG seulement", "Yalnızca MG şarj cihazı", "Tylko ładowarka MG"),
    "p_next": ("La ricarica programmata parte alle %1$s", "Scheduled charging starts at %1$s", "La carga programada empieza a las %1$s", "Geplantes Laden beginnt um %1$s", "A carga programada começa às %1$s", "La recharge programmée démarre à %1$s", "Planlı şarj %1$s saatinde başlar", "Ładowanie zaplanowane rusza o %1$s"),

    # ---- riscaldamento intelligente della batteria
    "h_title": ("Riscaldamento intelligente della batteria", "Smart battery heating", "Calentamiento inteligente de la batería", "Intelligente Batterieheizung", "Aquecimento inteligente da bateria", "Chauffage intelligent de la batterie", "Akıllı batarya ısıtma", "Inteligentne ogrzewanie baterii"),
    "h_desc": (
        "Scalda la batteria con il freddo per ricaricare più veloce alla colonnina rapida. Consuma un po' di autonomia.",
        "Warms the battery in the cold so it charges faster at fast chargers. It uses a little range.",
        "Calienta la batería con frío para cargar más rápido en cargadores rápidos. Gasta algo de autonomía.",
        "Wärmt die Batterie bei Kälte, damit sie an Schnellladern schneller lädt. Kostet etwas Reichweite.",
        "Aquece a bateria com frio para carregar mais depressa nos carregadores rápidos. Gasta um pouco de autonomia.",
        "Chauffe la batterie par temps froid pour recharger plus vite sur les bornes rapides. Consomme un peu d'autonomie.",
        "Soğukta bataryayı ısıtır, hızlı şarj istasyonlarında daha hızlı şarj olur. Biraz menzil harcar.",
        "Ogrzewa baterię w zimnie, aby szybciej ładowała się na szybkich ładowarkach. Zużywa trochę zasięgu."),
    "h_outside": ("Fuori", "Outside", "Exterior", "Außen", "Exterior", "Extérieur", "Dışarısı", "Na zewnątrz"),
    "h_state": ("Stato", "Status", "Estado", "Status", "Estado", "État", "Durum", "Stan"),
    "h_on": ("acceso", "on", "activado", "an", "ligado", "activé", "açık", "włączone"),
    "h_off": ("spento", "off", "desactivado", "aus", "desligado", "désactivé", "kapalı", "wyłączone"),
    "note_commands": (
        "Ogni comando: conferma, auto ferma in P, rilettura dopo l'invio.",
        "Every command: confirmation, car stopped in P, read back after sending.",
        "Cada orden: confirmación, coche parado en P, relectura tras el envío.",
        "Jeder Befehl: Bestätigung, Auto steht in P, Rücklesen nach dem Senden.",
        "Cada comando: confirmação, carro parado em P, releitura após o envio.",
        "Chaque commande : confirmation, voiture arrêtée en P, relecture après l'envoi.",
        "Her komut: onay, araç P'de duruyor, gönderimden sonra tekrar okuma.",
        "Każde polecenie: potwierdzenie, auto stoi na P, ponowny odczyt po wysłaniu."),

    # ---- Consumi
    "c_since_start": ("Dall'accensione", "Since start", "Desde el arranque", "Seit Start", "Desde o arranque", "Depuis le démarrage", "Başlangıçtan beri", "Od uruchomienia"),
    "c_since_charge": ("Dall'ultima carica", "Since last charge", "Desde la última carga", "Seit letzter Ladung", "Desde a última carga", "Depuis la dernière recharge", "Son şarjdan beri", "Od ostatniego ładowania"),
    "c_avg": ("Consumo medio", "Average consumption", "Consumo medio", "Durchschnittsverbrauch", "Consumo médio", "Consommation moyenne", "Ortalama tüketim", "Średnie zużycie"),
    "c_total": ("Totale", "Total", "Total", "Gesamt", "Total", "Total", "Toplam", "Razem"),
    "c_acc": ("Clima e accessori", "Climate and accessories", "Clima y accesorios", "Klima und Zubehör", "Climatização e acessórios", "Climatisation et accessoires", "Klima ve aksesuarlar", "Klimatyzacja i akcesoria"),
    "c_regen": ("Recuperata", "Recovered", "Recuperada", "Zurückgewonnen", "Recuperada", "Récupérée", "Geri kazanılan", "Odzyskana"),
    "c_trend": ("Andamento del consumo", "Consumption trend", "Tendencia del consumo", "Verbrauchsverlauf", "Evolução do consumo", "Évolution de la consommation", "Tüketim eğilimi", "Trend zużycia"),
    "c_avg_line": ("media %1$s", "average %1$s", "media %1$s", "Mittel %1$s", "média %1$s", "moyenne %1$s", "ortalama %1$s", "średnia %1$s"),
    "c_none": ("Nessun valore ancora: arrivano mentre guidi", "No values yet: they arrive while you drive", "Aún no hay valores: llegan mientras conduces", "Noch keine Werte: sie kommen während der Fahrt", "Ainda sem valores: chegam enquanto conduzes", "Pas encore de valeurs : elles arrivent en roulant", "Henüz değer yok: sürerken gelir", "Brak wartości: pojawią się podczas jazdy"),
    "c_old": ("meno recente", "oldest", "más antiguo", "älteste", "mais antigo", "plus ancien", "en eski", "najstarsze"),
    "c_new": ("ora", "now", "ahora", "jetzt", "agora", "maintenant", "şimdi", "teraz"),
    "c_unit_per100": ("kWh/100 km", "kWh/100 km", "kWh/100 km", "kWh/100 km", "kWh/100 km", "kWh/100 km", "kWh/100 km", "kWh/100 km"),

    # ---- V2L
    "v_battery": ("Batteria", "Battery", "Batería", "Batterie", "Bateria", "Batterie", "Batarya", "Bateria"),
    "v_time": ("tempo di scarica stimato", "estimated discharge time", "tiempo de descarga estimado", "geschätzte Entladezeit", "tempo de descarga estimado", "durée de décharge estimée", "tahmini deşarj süresi", "szacowany czas rozładowania"),
    "v_range": ("autonomia a fine scarica", "range at the end of discharge", "autonomía al final de la descarga", "Reichweite am Entladeende", "autonomia no fim da descarga", "autonomie en fin de décharge", "deşarj sonunda menzil", "zasięg po rozładowaniu"),
    "v_start": ("Avvia scarica", "Start discharge", "Iniciar descarga", "Entladen starten", "Iniciar descarga", "Démarrer la décharge", "Deşarjı başlat", "Rozpocznij rozładowanie"),
    "v_stop": ("Ferma scarica", "Stop discharge", "Detener descarga", "Entladen stoppen", "Parar descarga", "Arrêter la décharge", "Deşarjı durdur", "Zatrzymaj rozładowanie"),
    "v_title": ("Ferma la scarica al", "Stop discharging at", "Detener la descarga al", "Entladen stoppen bei", "Parar a descarga aos", "Arrêter la décharge à", "Deşarjı şurada durdur", "Zatrzymaj rozładowanie przy"),
    "v_sub": ("La batteria non scende sotto questa soglia (20–80 %)", "The battery does not go below this level (20–80 %)", "La batería no baja de este nivel (20–80 %)", "Die Batterie fällt nicht unter diesen Wert (20–80 %)", "A bateria não desce abaixo deste nível (20–80 %)", "La batterie ne descend pas sous ce seuil (20–80 %)", "Batarya bu seviyenin altına inmez (%20–80)", "Bateria nie spada poniżej tego poziomu (20–80 %)"),
    "v_how": ("Come funziona", "How it works", "Cómo funciona", "So funktioniert es", "Como funciona", "Comment ça marche", "Nasıl çalışır", "Jak to działa"),
    "v_how1": ("1. Collega l'adattatore V2L alla presa di ricarica", "1. Plug the V2L adapter into the charging port", "1. Conecta el adaptador V2L a la toma de carga", "1. V2L-Adapter an den Ladeanschluss anschließen", "1. Liga o adaptador V2L à tomada de carga", "1. Branche l'adaptateur V2L sur la prise de recharge", "1. V2L adaptörünü şarj soketine tak", "1. Podłącz adapter V2L do gniazda ładowania"),
    "v_how2": ("2. Auto accesa e ferma in P", "2. Car switched on and stopped in P", "2. Coche encendido y parado en P", "2. Auto eingeschaltet und in P", "2. Carro ligado e parado em P", "2. Voiture allumée et arrêtée en P", "2. Araç açık ve P'de", "2. Auto włączone i stoi na P"),
    "v_how3": ("3. Premi «Avvia scarica» e conferma", "3. Press «Start discharge» and confirm", "3. Pulsa «Iniciar descarga» y confirma", "3. «Entladen starten» drücken und bestätigen", "3. Carrega em «Iniciar descarga» e confirma", "3. Appuie sur « Démarrer la décharge » et confirme", "3. «Deşarjı başlat»a bas ve onayla", "3. Naciśnij «Rozpocznij rozładowanie» i potwierdź"),

    # ---- Impostazioni
    "s_theme": ("Tema", "Theme", "Tema", "Design", "Tema", "Thème", "Tema", "Motyw"),
    "s_auto": ("Automatico", "Automatic", "Automático", "Automatisch", "Automático", "Automatique", "Otomatik", "Automatyczny"),
    "s_light": ("Chiaro", "Light", "Claro", "Hell", "Claro", "Clair", "Açık", "Jasny"),
    "s_dark": ("Scuro", "Dark", "Oscuro", "Dunkel", "Escuro", "Sombre", "Koyu", "Ciemny"),
    "s_replace": ("Usa MG4 Energia al posto dell'originale", "Use MG4 Energy instead of the original", "Usar MG4 Energía en lugar de la original", "MG4 Energie statt der Original-App verwenden", "Usar o MG4 Energia em vez da original", "Utiliser MG4 Énergie à la place de l'originale", "Orijinal yerine MG4 Enerji'yi kullan", "Używaj MG4 Energia zamiast oryginalnej"),
    "s_replace_ok": ("Verifica riuscita · originale %1$s", "Check passed · original %1$s", "Verificación correcta · original %1$s", "Prüfung bestanden · Original %1$s", "Verificação concluída · original %1$s", "Vérification réussie · originale %1$s", "Kontrol başarılı · orijinal %1$s", "Sprawdzenie udane · oryginał %1$s"),
    "s_replace_no": ("Verifica non ancora riuscita: si apre l'originale", "Check not passed yet: the original opens", "Verificación aún no superada: se abre la original", "Prüfung noch nicht bestanden: das Original öffnet sich", "Verificação ainda não concluída: abre a original", "Vérification pas encore réussie : l'originale s'ouvre", "Kontrol henüz başarılı değil: orijinal açılır", "Sprawdzenie jeszcze nieudane: otwiera się oryginał"),
    "s_anim": ("Animazione di ricarica", "Charging animation", "Animación de carga", "Ladeanimation", "Animação de carga", "Animation de recharge", "Şarj animasyonu", "Animacja ładowania"),
    "s_color_launcher": ("Il colore dell'auto si cambia nelle impostazioni del launcher MG4", "The car colour is changed in the MG4 launcher settings", "El color del coche se cambia en los ajustes del launcher MG4", "Die Autofarbe wird in den Einstellungen des MG4 Launchers geändert", "A cor do carro muda-se nas definições do launcher MG4", "La couleur de la voiture se change dans les réglages du launcher MG4", "Araç rengi MG4 launcher ayarlarından değiştirilir", "Kolor auta zmienia się w ustawieniach launchera MG4"),
    "dg_d_color_launcher": ("%1$s, dal launcher", "%1$s, from the launcher", "%1$s, del launcher", "%1$s, vom Launcher", "%1$s, do launcher", "%1$s, du launcher", "%1$s, launcher'dan", "%1$s, z launchera"),
    "dg_d_color_manual": ("%1$s, scelto a mano", "%1$s, chosen by hand", "%1$s, elegido a mano", "%1$s, von Hand gewählt", "%1$s, escolhido à mão", "%1$s, choisi à la main", "%1$s, elle seçildi", "%1$s, wybrany ręcznie"),
    "s_lang": ("Lingua", "Language", "Idioma", "Sprache", "Idioma", "Langue", "Dil", "Język"),
    "s_lang_auto": ("Come l'auto", "Same as the car", "Como el coche", "Wie im Auto", "Como o carro", "Comme la voiture", "Araçla aynı", "Jak w aucie"),
    "s_check_passed": ("Controllo riuscito: MG4 Energia si aprirà al posto dell'originale", "Check passed: MG4 Energy will open instead of the original", "Comprobación correcta: MG4 Energía se abrirá en lugar de la original", "Prüfung bestanden: MG4 Energie öffnet sich statt des Originals", "Verificação concluída: o MG4 Energia vai abrir em vez da original", "Contrôle réussi : MG4 Énergie s'ouvrira à la place de l'originale", "Kontrol başarılı: orijinal yerine MG4 Enerji açılacak", "Sprawdzenie udane: zamiast oryginału otworzy się MG4 Energia"),
    "s_check_failed": ("Controllo non riuscito: resta l'app originale", "Check failed: the original app stays", "Comprobación fallida: se queda la app original", "Prüfung fehlgeschlagen: die Original-App bleibt", "Verificação falhou: fica a app original", "Contrôle échoué : l'appli d'origine reste", "Kontrol başarısız: orijinal uygulama kalır", "Sprawdzenie nieudane: zostaje oryginalna aplikacja"),
    "s_send_log": ("Invia log", "Send log", "Enviar registro", "Log senden", "Enviar registo", "Envoyer le journal", "Günlüğü gönder", "Wyślij dziennik"),
    "s_log_sent": ("Log inviato", "Log sent", "Registro enviado", "Log gesendet", "Registo enviado", "Journal envoyé", "Günlük gönderildi", "Dziennik wysłany"),
    "s_log_failed": ("Log non inviato: %1$s", "Log not sent: %1$s", "Registro no enviado: %1$s", "Log nicht gesendet: %1$s", "Registo não enviado: %1$s", "Journal non envoyé : %1$s", "Günlük gönderilemedi: %1$s", "Dziennik niewysłany: %1$s"),
    "s_model": ("Modello: %1$s", "Model: %1$s", "Modelo: %1$s", "Modell: %1$s", "Modelo: %1$s", "Modèle : %1$s", "Model: %1$s", "Model: %1$s"),
    "s_version": ("MG4 Energia %1$s", "MG4 Energy %1$s", "MG4 Energía %1$s", "MG4 Energie %1$s", "MG4 Energia %1$s", "MG4 Énergie %1$s", "MG4 Enerji %1$s", "MG4 Energia %1$s"),
    "s_ok": ("ok", "ok", "ok", "ok", "ok", "ok", "tamam", "ok"),
    "s_no": ("non letto", "not read", "no leído", "nicht gelesen", "não lido", "non lu", "okunamadı", "nieodczytane"),
    "s_absent": ("non presente", "not fitted", "no presente", "nicht vorhanden", "não presente", "absent", "yok", "brak"),

    # ---- righe del controllo funzioni
    "k_status": ("Stato ricarica", "Charging status", "Estado de carga", "Ladestatus", "Estado de carga", "État de recharge", "Şarj durumu", "Stan ładowania"),
    "k_soc": ("Batteria", "Battery", "Batería", "Batterie", "Bateria", "Batterie", "Batarya", "Bateria"),
    "k_limit": ("Limite di ricarica", "Charge limit", "Límite de carga", "Ladelimit", "Limite de carga", "Limite de recharge", "Şarj sınırı", "Limit ładowania"),
    "k_current": ("Corrente AC", "AC current", "Corriente AC", "AC-Strom", "Corrente AC", "Courant AC", "AC akımı", "Prąd AC"),
    "k_charge": ("Avvio e stop", "Start and stop", "Inicio y parada", "Start und Stopp", "Início e paragem", "Démarrage et arrêt", "Başlat ve durdur", "Start i stop"),
    "k_schedule": ("Programmazione", "Schedule", "Programación", "Zeitplan", "Programação", "Programmation", "Program", "Harmonogram"),
    "k_heat": ("Riscaldamento batteria", "Battery heating", "Calentamiento batería", "Batterieheizung", "Aquecimento da bateria", "Chauffage batterie", "Batarya ısıtma", "Ogrzewanie baterii"),
    "k_v2l": ("V2L", "V2L", "V2L", "V2L", "V2L", "V2L", "V2L", "V2L"),
    "k_consumption": ("Consumi", "Consumption", "Consumo", "Verbrauch", "Consumo", "Consommation", "Tüketim", "Zużycie"),

    # ---- dialoghi
    "d_cancel": ("Annulla", "Cancel", "Cancelar", "Abbrechen", "Cancelar", "Annuler", "İptal", "Anuluj"),
    "d_confirm": ("Conferma", "Confirm", "Confirmar", "Bestätigen", "Confirmar", "Confirmer", "Onayla", "Potwierdź"),
    "d_save": ("Salva", "Save", "Guardar", "Speichern", "Guardar", "Enregistrer", "Kaydet", "Zapisz"),
    "d_sending": ("Invio del comando…", "Sending the command…", "Enviando la orden…", "Befehl wird gesendet…", "A enviar o comando…", "Envoi de la commande…", "Komut gönderiliyor…", "Wysyłanie polecenia…"),
    "t_start": ("Inizio della ricarica programmata", "Scheduled charging start", "Inicio de la carga programada", "Beginn des geplanten Ladens", "Início da carga programada", "Début de la recharge programmée", "Planlı şarj başlangıcı", "Początek ładowania zaplanowanego"),
    "t_end": ("Fine della ricarica programmata", "Scheduled charging end", "Fin de la carga programada", "Ende des geplanten Ladens", "Fim da carga programada", "Fin de la recharge programmée", "Planlı şarj bitişi", "Koniec ładowania zaplanowanego"),
    "q_limit": ("Impostare il limite di ricarica al %1$d %%?", "Set the charge limit to %1$d %%?", "¿Fijar el límite de carga en %1$d %%?", "Ladelimit auf %1$d %% setzen?", "Definir o limite de carga para %1$d %%?", "Régler la limite de recharge à %1$d %% ?", "Şarj sınırı %%%1$d olarak ayarlansın mı?", "Ustawić limit ładowania na %1$d %%?"),
    "q_current": ("Impostare la corrente di ricarica a %1$s?", "Set the charging current to %1$s?", "¿Fijar la corriente de carga en %1$s?", "Ladestrom auf %1$s setzen?", "Definir a corrente de carga para %1$s?", "Régler le courant de recharge sur %1$s ?", "Şarj akımı %1$s olarak ayarlansın mı?", "Ustawić prąd ładowania na %1$s?"),
    "q_start": ("Avviare la ricarica?", "Start charging?", "¿Iniciar la carga?", "Laden starten?", "Iniciar a carga?", "Démarrer la recharge ?", "Şarj başlatılsın mı?", "Rozpocząć ładowanie?"),
    "q_stop": ("Fermare la ricarica?", "Stop charging?", "¿Detener la carga?", "Laden stoppen?", "Parar a carga?", "Arrêter la recharge ?", "Şarj durdurulsun mu?", "Zatrzymać ładowanie?"),
    "q_stop_dc": (
        "Fermare la ricarica? Alla colonnina rapida per ripartire può servire riavviarla dalla colonnina.",
        "Stop charging? At a fast charger you may need to restart it from the charger.",
        "¿Detener la carga? En un cargador rápido puede que haya que reiniciarla desde el cargador.",
        "Laden stoppen? An einer Schnellladesäule muss man es eventuell an der Säule neu starten.",
        "Parar a carga? Num carregador rápido pode ser preciso reiniciá-la no carregador.",
        "Arrêter la recharge ? Sur une borne rapide, il faudra peut-être la relancer depuis la borne.",
        "Şarj durdurulsun mu? Hızlı şarj istasyonunda yeniden başlatmak için istasyonu kullanmak gerekebilir.",
        "Zatrzymać ładowanie? Na szybkiej ładowarce może być trzeba wznowić je na ładowarce."),
    "q_sched_on": ("Accendere la ricarica programmata?", "Turn on scheduled charging?", "¿Activar la carga programada?", "Geplantes Laden einschalten?", "Ligar a carga programada?", "Activer la recharge programmée ?", "Planlı şarj açılsın mı?", "Włączyć ładowanie zaplanowane?"),
    "q_sched_off": ("Spegnere la ricarica programmata?", "Turn off scheduled charging?", "¿Desactivar la carga programada?", "Geplantes Laden ausschalten?", "Desligar a carga programada?", "Désactiver la recharge programmée ?", "Planlı şarj kapatılsın mı?", "Wyłączyć ładowanie zaplanowane?"),
    "q_continue_on": ("Continuare fino al limite dopo l'ora di fine?", "Carry on to the limit after the end time?", "¿Seguir hasta el límite tras la hora de fin?", "Nach der Endzeit bis zum Limit weiterladen?", "Continuar até ao limite depois da hora de fim?", "Continuer jusqu'à la limite après l'heure de fin ?", "Bitiş saatinden sonra sınıra kadar devam edilsin mi?", "Kontynuować do limitu po godzinie końca?"),
    "q_continue_off": ("Fermare la ricarica all'ora di fine?", "Stop charging at the end time?", "¿Detener la carga a la hora de fin?", "Laden zur Endzeit stoppen?", "Parar a carga à hora de fim?", "Arrêter la recharge à l'heure de fin ?", "Şarj bitiş saatinde durdurulsun mu?", "Zatrzymać ładowanie o godzinie końca?"),
    "q_heat_on": ("Accendere il riscaldamento intelligente della batteria?", "Turn on smart battery heating?", "¿Activar el calentamiento inteligente de la batería?", "Intelligente Batterieheizung einschalten?", "Ligar o aquecimento inteligente da bateria?", "Activer le chauffage intelligent de la batterie ?", "Akıllı batarya ısıtma açılsın mı?", "Włączyć inteligentne ogrzewanie baterii?"),
    "q_heat_off": ("Spegnere il riscaldamento intelligente della batteria?", "Turn off smart battery heating?", "¿Desactivar el calentamiento inteligente de la batería?", "Intelligente Batterieheizung ausschalten?", "Desligar o aquecimento inteligente da bateria?", "Désactiver le chauffage intelligent de la batterie ?", "Akıllı batarya ısıtma kapatılsın mı?", "Wyłączyć inteligentne ogrzewanie baterii?"),
    "q_v2l_start": ("Avviare la scarica V2L?", "Start V2L discharge?", "¿Iniciar la descarga V2L?", "V2L-Entladen starten?", "Iniciar a descarga V2L?", "Démarrer la décharge V2L ?", "V2L deşarjı başlatılsın mı?", "Rozpocząć rozładowanie V2L?"),
    "q_v2l_stop": ("Fermare la scarica V2L?", "Stop V2L discharge?", "¿Detener la descarga V2L?", "V2L-Entladen stoppen?", "Parar a descarga V2L?", "Arrêter la décharge V2L ?", "V2L deşarjı durdurulsun mu?", "Zatrzymać rozładowanie V2L?"),
    "q_v2l_limit": ("Fermare la scarica al %1$d %%?", "Stop discharging at %1$d %%?", "¿Detener la descarga al %1$d %%?", "Entladen bei %1$d %% stoppen?", "Parar a descarga aos %1$d %%?", "Arrêter la décharge à %1$d %% ?", "Deşarj %%%1$d seviyesinde durdurulsun mu?", "Zatrzymać rozładowanie przy %1$d %%?"),

    # ---- esiti dei comandi
    "c_ok": ("Comando eseguito", "Command done", "Orden ejecutada", "Befehl ausgeführt", "Comando executado", "Commande exécutée", "Komut uygulandı", "Polecenie wykonane"),
    "c_fail_readback": ("L'auto non ha confermato il comando", "The car did not confirm the command", "El coche no ha confirmado la orden", "Das Auto hat den Befehl nicht bestätigt", "O carro não confirmou o comando", "La voiture n'a pas confirmé la commande", "Araç komutu onaylamadı", "Auto nie potwierdziło polecenia"),
    "c_err_send": ("Comando non inviato: %1$s", "Command not sent: %1$s", "Orden no enviada: %1$s", "Befehl nicht gesendet: %1$s", "Comando não enviado: %1$s", "Commande non envoyée : %1$s", "Komut gönderilmedi: %1$s", "Polecenie niewysłane: %1$s"),
    "c_err_service": ("Servizio dell'auto non disponibile", "Car service not available", "Servicio del coche no disponible", "Fahrzeugdienst nicht verfügbar", "Serviço do carro indisponível", "Service de la voiture indisponible", "Araç hizmeti kullanılamıyor", "Usługa auta niedostępna"),
    "c_err_moving": ("Solo ad auto ferma", "Only with the car stopped", "Solo con el coche parado", "Nur bei stehendem Auto", "Só com o carro parado", "Seulement voiture à l'arrêt", "Yalnızca araç dururken", "Tylko gdy auto stoi"),
    "c_err_unknown_state": ("Marcia e velocità non lette: comando non inviato", "Gear and speed not read: command not sent", "Marcha y velocidad no leídas: orden no enviada", "Gang und Tempo nicht gelesen: Befehl nicht gesendet", "Mudança e velocidade não lidas: comando não enviado", "Rapport et vitesse non lus : commande non envoyée", "Vites ve hız okunamadı: komut gönderilmedi", "Bieg i prędkość nieodczytane: polecenie niewysłane"),
    "c_err_not_park": ("Metti la marcia in P", "Put the car in P", "Pon la marcha en P", "Auf P schalten", "Põe a mudança em P", "Passe en P", "Vitesi P'ye al", "Ustaw bieg P"),
    "c_err_power": ("Accendi l'auto: da spenta la batteria non riceve comandi", "Switch the car on: when off the battery takes no commands", "Enciende el coche: apagado, la batería no recibe órdenes", "Auto einschalten: ausgeschaltet nimmt die Batterie keine Befehle an", "Liga o carro: desligado, a bateria não recebe comandos", "Allume la voiture : éteinte, la batterie ne reçoit pas de commandes", "Aracı çalıştır: kapalıyken batarya komut almaz", "Włącz auto: wyłączone nie przyjmuje poleceń dla baterii"),
    "c_err_same_time": ("Inizio e fine non possono essere uguali", "Start and end cannot be the same", "El inicio y el fin no pueden coincidir", "Beginn und Ende dürfen nicht gleich sein", "O início e o fim não podem ser iguais", "Le début et la fin ne peuvent pas être identiques", "Başlangıç ve bitiş aynı olamaz", "Początek i koniec nie mogą być takie same"),
    "c_err_value": ("Valore non valido", "Invalid value", "Valor no válido", "Ungültiger Wert", "Valor inválido", "Valeur non valide", "Geçersiz değer", "Nieprawidłowa wartość"),
    "c_err_limit_battery": ("Su questa batteria il limite non si cambia (come nell'app originale)", "The limit cannot be changed on this battery (as in the original app)", "En esta batería el límite no se cambia (como en la app original)", "Bei dieser Batterie lässt sich das Limit nicht ändern (wie in der Original-App)", "Nesta bateria o limite não se altera (como na app original)", "Sur cette batterie la limite ne se change pas (comme dans l'appli d'origine)", "Bu bataryada sınır değiştirilemez (orijinal uygulamadaki gibi)", "W tej baterii limitu nie da się zmienić (jak w oryginalnej aplikacji)"),
    "c_err_discharging": ("È in corso una scarica V2L", "A V2L discharge is in progress", "Hay una descarga V2L en curso", "Eine V2L-Entladung läuft", "Está a decorrer uma descarga V2L", "Une décharge V2L est en cours", "V2L deşarjı sürüyor", "Trwa rozładowanie V2L"),
    "c_err_not_plugged": ("Collega il cavo di ricarica", "Plug in the charging cable", "Conecta el cable de carga", "Ladekabel anschließen", "Liga o cabo de carga", "Branche le câble de recharge", "Şarj kablosunu tak", "Podłącz kabel ładowania"),
    "c_err_charging": ("È in corso una ricarica", "Charging is in progress", "Hay una carga en curso", "Ein Ladevorgang läuft", "Está a decorrer uma carga", "Une recharge est en cours", "Şarj sürüyor", "Trwa ładowanie"),
    "c_err_no_v2l_plug": ("Collega l'adattatore V2L", "Plug in the V2L adapter", "Conecta el adaptador V2L", "V2L-Adapter anschließen", "Liga o adaptador V2L", "Branche l'adaptateur V2L", "V2L adaptörünü tak", "Podłącz adapter V2L"),
    "c_err_v2l_soc": ("La batteria è già sotto la soglia", "The battery is already below the level", "La batería ya está por debajo del nivel", "Die Batterie liegt schon unter dem Wert", "A bateria já está abaixo do nível", "La batterie est déjà sous le seuil", "Batarya zaten eşiğin altında", "Bateria jest już poniżej progu"),

    # ---- autodiagnosi
    "dg_title": ("Autodiagnosi", "Self-check", "Autodiagnóstico", "Selbsttest", "Autodiagnóstico", "Autodiagnostic", "Otomatik kontrol", "Autodiagnostyka"),
    "dg_sub_running": ("MG4 Energia controlla da sola cosa c'è su quest'auto. In questa fase non manda comandi.",
                       "MG4 Energy checks by itself what this car has. No commands are sent at this stage.",
                       "MG4 Energía comprueba sola qué tiene este coche. En esta fase no envía órdenes.",
                       "MG4 Energie prüft selbst, was dieses Auto hat. In diesem Schritt werden keine Befehle gesendet.",
                       "O MG4 Energia verifica sozinho o que este carro tem. Nesta fase não envia comandos.",
                       "MG4 Énergie vérifie seule ce que cette voiture possède. À ce stade, aucune commande n'est envoyée.",
                       "MG4 Enerji bu araçta neler olduğunu kendisi kontrol ediyor. Bu aşamada komut göndermez.",
                       "MG4 Energia sama sprawdza, co ma to auto. Na tym etapie nie wysyła poleceń."),
    "dg_sub_testing": ("Prova dei comandi in corso: non spostare l'auto", "Command test running: do not move the car", "Prueba de órdenes en curso: no muevas el coche", "Befehlstest läuft: Auto nicht bewegen", "Teste dos comandos a decorrer: não movas o carro", "Test des commandes en cours : ne déplace pas la voiture", "Komut testi sürüyor: aracı hareket ettirme", "Trwa test poleceń: nie ruszaj autem"),
    "dg_running": ("Autodiagnosi in corso…", "Self-check running…", "Autodiagnóstico en curso…", "Selbsttest läuft…", "Autodiagnóstico a decorrer…", "Autodiagnostic en cours…", "Otomatik kontrol sürüyor…", "Trwa autodiagnostyka…"),
    "dg_busy": ("Autodiagnosi in corso: riprova tra poco", "Self-check running: try again shortly", "Autodiagnóstico en curso: inténtalo en un momento", "Selbsttest läuft: gleich noch einmal versuchen", "Autodiagnóstico a decorrer: tenta daqui a pouco", "Autodiagnostic en cours : réessaie dans un instant", "Otomatik kontrol sürüyor: birazdan tekrar dene", "Trwa autodiagnostyka: spróbuj za chwilę"),
    "dg_group_system": ("SISTEMA", "SYSTEM", "SISTEMA", "SYSTEM", "SISTEMA", "SYSTÈME", "SİSTEM", "SYSTEM"),
    "dg_group_data": ("DATI DELL'AUTO", "CAR DATA", "DATOS DEL COCHE", "FAHRZEUGDATEN", "DADOS DO CARRO", "DONNÉES DE LA VOITURE", "ARAÇ VERİLERİ", "DANE AUTA"),
    "dg_group_test": ("Prova dei comandi", "Command test", "Prueba de órdenes", "Befehlstest", "Teste dos comandos", "Test des commandes", "Komut testi", "Test poleceń"),
    "dg_model": ("Software dell'auto", "Car software", "Software del coche", "Fahrzeugsoftware", "Software do carro", "Logiciel de la voiture", "Araç yazılımı", "Oprogramowanie auta"),
    "dg_secure": ("Permesso di sistema", "System permission", "Permiso de sistema", "Systemberechtigung", "Permissão de sistema", "Autorisation système", "Sistem izni", "Uprawnienie systemowe"),
    "dg_access": ("Servizio di accessibilità", "Accessibility service", "Servicio de accesibilidad", "Bedienungshilfe-Dienst", "Serviço de acessibilidade", "Service d'accessibilité", "Erişilebilirlik hizmeti", "Usługa ułatwień dostępu"),
    "dg_car_perm": ("Permessi dell'auto", "Car permissions", "Permisos del coche", "Fahrzeugberechtigungen", "Permissões do carro", "Autorisations de la voiture", "Araç izinleri", "Uprawnienia auta"),
    "dg_original": ("App Energia originale", "Original Energy app", "App Energía original", "Original-Energie-App", "App Energia original", "Appli Énergie d'origine", "Orijinal Enerji uygulaması", "Oryginalna aplikacja Energia"),
    "dg_anim": ("Animazione di ricarica", "Charging animation", "Animación de carga", "Ladeanimation", "Animação de carga", "Animation de recharge", "Şarj animasyonu", "Animacja ładowania"),
    "dg_log": ("Invio dei log", "Log upload", "Envío de registros", "Log-Versand", "Envio de registos", "Envoi des journaux", "Günlük gönderimi", "Wysyłanie dzienników"),
    "dg_source": ("Fonte dei dati", "Data source", "Fuente de datos", "Datenquelle", "Fonte dos dados", "Source des données", "Veri kaynağı", "Źródło danych"),
    "dg_history": ("Storico dei consumi", "Consumption history", "Historial de consumo", "Verbrauchsverlauf", "Histórico de consumo", "Historique de consommation", "Tüketim geçmişi", "Historia zużycia"),
    "dg_outside": ("Temperatura esterna", "Outside temperature", "Temperatura exterior", "Außentemperatur", "Temperatura exterior", "Température extérieure", "Dış sıcaklık", "Temperatura zewnętrzna"),
    "dg_speed": ("Velocità", "Speed", "Velocidad", "Geschwindigkeit", "Velocidade", "Vitesse", "Hız", "Prędkość"),
    "dg_gear": ("Marcia", "Gear", "Marcha", "Gang", "Mudança", "Rapport", "Vites", "Bieg"),
    "dg_power": ("Auto accesa", "Car switched on", "Coche encendido", "Auto eingeschaltet", "Carro ligado", "Voiture allumée", "Araç açık", "Auto włączone"),
    "dg_t_start": ("Orario di inizio", "Start time", "Hora de inicio", "Startzeit", "Hora de início", "Heure de début", "Başlangıç saati", "Godzina rozpoczęcia"),
    "dg_t_end": ("Orario di fine", "End time", "Hora de fin", "Endzeit", "Hora de fim", "Heure de fin", "Bitiş saati", "Godzina zakończenia"),
    "dg_sched_mode": ("Programmazione accesa e spenta", "Schedule on and off", "Programación activada y desactivada", "Zeitplan an und aus", "Programação ligada e desligada", "Programmation activée et désactivée", "Program açık ve kapalı", "Harmonogram wł. i wył."),
    "dg_v2l_limit": ("Soglia V2L", "V2L limit", "Límite V2L", "V2L-Grenze", "Limite V2L", "Seuil V2L", "V2L eşiği", "Próg V2L"),
    "dg_v2l_onoff": ("Avvio e stop V2L", "V2L start and stop", "Inicio y parada V2L", "V2L Start und Stopp", "Início e paragem V2L", "Démarrage et arrêt V2L", "V2L başlat ve durdur", "Start i stop V2L"),
    "dg_e_wait": ("…", "…", "…", "…", "…", "…", "…", "…"),
    "dg_e_fixed": ("sistemato", "fixed", "arreglado", "behoben", "corrigido", "corrigé", "düzeltildi", "naprawione"),
    "dg_e_missing": ("manca", "missing", "falta", "fehlt", "falta", "manquant", "eksik", "brak"),
    "dg_e_warn": ("da guardare", "check", "revisar", "prüfen", "verificar", "à vérifier", "kontrol et", "do sprawdzenia"),
    "dg_e_skipped": ("saltato", "skipped", "omitido", "übersprungen", "ignorado", "ignoré", "atlandı", "pominięte"),
    "dg_e_failed": ("non riuscito", "failed", "fallido", "fehlgeschlagen", "falhou", "échoué", "başarısız", "nieudane"),
    "dg_e_tested": ("provato", "tested", "probado", "getestet", "testado", "testé", "denendi", "przetestowane"),
    "dg_e_unknown": ("da controllare", "not checked", "sin comprobar", "nicht geprüft", "por verificar", "non vérifié", "kontrol edilmedi", "niesprawdzone"),
    "dg_d_guess": ("non riconosciuto, scelto il più diffuso", "not recognised, using the most common", "no reconocido, se usa el más común", "nicht erkannt, das häufigste wird verwendet", "não reconhecido, usa-se o mais comum", "non reconnu, le plus courant est utilisé", "tanınmadı, en yaygını seçildi", "nie rozpoznano, wybrano najczęstsze"),
    "dg_d_not_system": ("installa MG4 Energia come app di sistema", "install MG4 Energy as a system app", "instala MG4 Energía como app de sistema", "MG4 Energie als System-App installieren", "instala o MG4 Energia como app de sistema", "installe MG4 Énergie comme appli système", "MG4 Enerji'yi sistem uygulaması olarak yükle", "zainstaluj MG4 Energia jako aplikację systemową"),
    "dg_d_perm_missing": ("%1$d non concessi", "%1$d not granted", "%1$d no concedidos", "%1$d nicht erteilt", "%1$d não concedidas", "%1$d non accordées", "%1$d izin verilmedi", "%1$d nieprzyznanych"),
    "dg_d_perm_not_needed": ("%1$d non concessi, non servono qui", "%1$d not granted, not needed here", "%1$d no concedidos, aquí no hacen falta", "%1$d nicht erteilt, hier nicht nötig", "%1$d não concedidas, aqui não são precisas", "%1$d non accordées, inutiles ici", "%1$d izin verilmedi, burada gerekmez", "%1$d nieprzyznanych, tu niepotrzebne"),
    "dg_d_verified": ("verificata", "verified", "verificada", "geprüft", "verificada", "vérifiée", "doğrulandı", "sprawdzona"),
    "dg_d_not_verified": ("non verificata: resta l'originale", "not verified: the original stays", "no verificada: se queda la original", "nicht geprüft: das Original bleibt", "não verificada: fica a original", "non vérifiée : l'originale reste", "doğrulanmadı: orijinal kalır", "niesprawdzona: zostaje oryginał"),
    "dg_d_no_source": ("né il servizio SAIC né il CarService rispondono", "neither the SAIC service nor CarService answers", "no responde ni el servicio SAIC ni CarService", "weder der SAIC-Dienst noch CarService antwortet", "nem o serviço SAIC nem o CarService respondem", "ni le service SAIC ni CarService ne répondent", "ne SAIC hizmeti ne CarService yanıt veriyor", "nie odpowiada ani usługa SAIC, ani CarService"),
    "dg_d_downloading": ("download di %1$s avviato", "downloading %1$s", "descargando %1$s", "%1$s wird geladen", "a transferir %1$s", "téléchargement de %1$s", "%1$s indiriliyor", "pobieranie %1$s"),
    "dg_d_off": ("spenta nelle impostazioni", "off in the settings", "desactivada en los ajustes", "in den Einstellungen aus", "desligada nas definições", "désactivée dans les réglages", "ayarlarda kapalı", "wyłączona w ustawieniach"),
    "dg_d_not_configured": ("non configurato in questa versione", "not set up in this version", "no configurado en esta versión", "in dieser Version nicht eingerichtet", "não configurado nesta versão", "non configuré dans cette version", "bu sürümde ayarlanmadı", "nieskonfigurowane w tej wersji"),
    "dg_d_empty": ("ancora vuoto, si riempie guidando", "still empty, fills up while driving", "aún vacío, se llena al conducir", "noch leer, füllt sich beim Fahren", "ainda vazio, enche-se a conduzir", "encore vide, se remplit en roulant", "henüz boş, sürüşte dolar", "jeszcze pusta, wypełni się podczas jazdy"),
    "dg_d_values": ("%1$d valori", "%1$d values", "%1$d valores", "%1$d Werte", "%1$d valores", "%1$d valeurs", "%1$d değer", "%1$d wartości"),
    "dg_d_v2l_limit": ("soglia %1$d %%", "limit %1$d %%", "límite %1$d %%", "Grenze %1$d %%", "limite %1$d %%", "seuil %1$d %%", "eşik %%%1$d", "próg %1$d %%"),
    "dg_d_read_only": ("solo lettura", "read only", "solo lectura", "nur lesen", "só leitura", "lecture seule", "yalnızca okuma", "tylko odczyt"),
    "dg_d_manual": ("non si prova da sola", "not tested automatically", "no se prueba sola", "wird nicht automatisch getestet", "não é testado sozinho", "pas testé automatiquement", "otomatik denenmez", "nie jest testowane automatycznie"),
    "dg_d_plugged": ("cavo collegato", "cable plugged in", "cable conectado", "Kabel angeschlossen", "cabo ligado", "câble branché", "kablo takılı", "kabel podłączony"),
    "dg_d_sched_on": ("accendo la programmazione per la prova", "turning the schedule on for the test", "activo la programación para la prueba", "Zeitplan für den Test eingeschaltet", "a ligar a programação para o teste", "j'active la programmation pour le test", "test için program açılıyor", "włączam harmonogram na czas testu"),
    "dg_d_sched_failed": ("la programmazione non si è accesa", "the schedule did not turn on", "la programación no se activó", "der Zeitplan hat sich nicht eingeschaltet", "a programação não ligou", "la programmation ne s'est pas activée", "program açılmadı", "harmonogram się nie włączył"),
    "dg_d_restored": ("risponde, rimesso com'era", "works, set back as before", "responde, se ha dejado como estaba", "funktioniert, zurückgesetzt", "responde, reposto como estava", "répond, remis comme avant", "yanıt veriyor, eski haline getirildi", "działa, przywrócone"),
    "dg_d_no_answer": ("l'auto non ha cambiato il valore", "the car did not change the value", "el coche no cambió el valor", "das Auto hat den Wert nicht geändert", "o carro não mudou o valor", "la voiture n'a pas changé la valeur", "araç değeri değiştirmedi", "auto nie zmieniło wartości"),
    "dg_d_not_restored": ("valore non rimesso: controllalo", "value not set back: check it", "valor no restablecido: revísalo", "Wert nicht zurückgesetzt: bitte prüfen", "valor não reposto: verifica-o", "valeur non remise : vérifie-la", "değer geri alınamadı: kontrol et", "wartość nie przywrócona: sprawdź ją"),
    "dg_b_test": ("Prova i comandi", "Test the commands", "Probar las órdenes", "Befehle testen", "Testar os comandos", "Tester les commandes", "Komutları dene", "Przetestuj polecenia"),
    "dg_b_rerun": ("Rifai", "Run again", "Repetir", "Wiederholen", "Repetir", "Relancer", "Yeniden", "Powtórz"),
    "dg_b_done": ("Fatto", "Done", "Hecho", "Fertig", "Feito", "Terminé", "Tamam", "Gotowe"),
    "dg_b_hide": ("Continua sotto", "Keep running", "Seguir en segundo plano", "Im Hintergrund", "Continuar em fundo", "Continuer en fond", "Arka planda sürdür", "Działaj w tle"),
    "dg_q_test": ("Provare i comandi?", "Test the commands?", "¿Probar las órdenes?", "Befehle testen?", "Testar os comandos?", "Tester les commandes ?", "Komutlar denensin mi?", "Przetestować polecenia?"),
    "dg_q_test_text": (
        "Con l'auto ferma in P, MG4 Energia cambia un valore alla volta (limite, corrente, orari, programmazione, riscaldamento e soglia V2L), controlla che l'auto lo rilegga e lo rimette subito com'era. Ci vuole circa un minuto. Avvio e stop di ricarica e V2L non vengono toccati.",
        "With the car stopped in P, MG4 Energy changes one value at a time (limit, current, times, schedule, heating and V2L limit), checks that the car reads it back and sets it straight back. It takes about a minute. Charging and V2L start and stop are not touched.",
        "Con el coche parado en P, MG4 Energía cambia un valor cada vez (límite, corriente, horas, programación, calentamiento y límite V2L), comprueba que el coche lo relee y lo deja enseguida como estaba. Tarda un minuto. El inicio y la parada de carga y V2L no se tocan.",
        "Bei stehendem Auto in P ändert MG4 Energie einen Wert nach dem anderen (Limit, Strom, Zeiten, Zeitplan, Heizung und V2L-Grenze), prüft, ob das Auto ihn zurückliest, und setzt ihn sofort zurück. Das dauert etwa eine Minute. Start und Stopp von Laden und V2L bleiben unberührt.",
        "Com o carro parado em P, o MG4 Energia muda um valor de cada vez (limite, corrente, horas, programação, aquecimento e limite V2L), verifica que o carro o relê e repõe-no logo como estava. Demora cerca de um minuto. O início e a paragem da carga e do V2L não são tocados.",
        "Voiture à l'arrêt en P, MG4 Énergie change une valeur à la fois (limite, courant, heures, programmation, chauffage et seuil V2L), vérifie que la voiture la relit et la remet aussitôt comme avant. Cela prend environ une minute. Le démarrage et l'arrêt de la recharge et du V2L ne sont pas touchés.",
        "Araç P konumunda dururken MG4 Enerji her seferinde bir değeri değiştirir (sınır, akım, saatler, program, ısıtma ve V2L eşiği), aracın bunu okuduğunu kontrol eder ve hemen eski haline getirir. Yaklaşık bir dakika sürer. Şarj ve V2L başlatma ile durdurmaya dokunulmaz.",
        "Gdy auto stoi na P, MG4 Energia zmienia po jednej wartości (limit, prąd, godziny, harmonogram, ogrzewanie i próg V2L), sprawdza, czy auto ją odczytuje, i od razu przywraca poprzednią. Trwa to około minuty. Start i stop ładowania oraz V2L nie są ruszane."),
    "dg_sum_test": ("Prova finita: %1$d riusciti, %2$d non riusciti, %3$d saltati", "Test finished: %1$d passed, %2$d failed, %3$d skipped", "Prueba terminada: %1$d correctas, %2$d fallidas, %3$d omitidas", "Test beendet: %1$d bestanden, %2$d fehlgeschlagen, %3$d übersprungen", "Teste terminado: %1$d bem-sucedidos, %2$d falhados, %3$d ignorados", "Test terminé : %1$d réussis, %2$d échoués, %3$d ignorés", "Test bitti: %1$d başarılı, %2$d başarısız, %3$d atlandı", "Test zakończony: %1$d udanych, %2$d nieudanych, %3$d pominiętych"),
    "dg_sum_stopped": ("Prova non fatta: %1$s", "Test not run: %1$s", "Prueba no realizada: %1$s", "Test nicht durchgeführt: %1$s", "Teste não feito: %1$s", "Test non effectué : %1$s", "Test yapılmadı: %1$s", "Test niewykonany: %1$s"),
    "dg_never": ("Mai fatta", "Never run", "Nunca realizado", "Noch nie ausgeführt", "Nunca feito", "Jamais lancé", "Hiç yapılmadı", "Nigdy nie wykonano"),
    "dg_last": ("Ultima: %1$s", "Last: %1$s", "Último: %1$s", "Zuletzt: %1$s", "Último: %1$s", "Dernier : %1$s", "Son: %1$s", "Ostatnio: %1$s"),
    "c_err_not_available": ("Su quest'auto questo dato non si legge: comando spento", "This value cannot be read on this car: command off", "En este coche este dato no se lee: orden desactivada", "Dieser Wert ist bei diesem Auto nicht lesbar: Befehl aus", "Neste carro este dado não se lê: comando desligado", "Sur cette voiture cette donnée ne se lit pas : commande désactivée", "Bu araçta bu veri okunamıyor: komut kapalı", "W tym aucie ta wartość nie jest odczytywana: polecenie wyłączone"),
    "c_err_test_failed": ("La prova di questo comando non è riuscita: rifalla dalle impostazioni", "The test of this command failed: run it again from the settings", "La prueba de esta orden falló: repítela desde los ajustes", "Der Test dieses Befehls ist fehlgeschlagen: in den Einstellungen wiederholen", "O teste deste comando falhou: repete-o nas definições", "Le test de cette commande a échoué : relance-le depuis les réglages", "Bu komutun testi başarısız: ayarlardan yeniden yap", "Test tego polecenia nie powiódł się: powtórz go w ustawieniach"),

    # ---- impostazioni (modello del launcher)
    "set_title": ("Impostazioni", "Settings", "Ajustes", "Einstellungen", "Definições", "Réglages", "Ayarlar", "Ustawienia"),
    "sec_charge": ("Ricarica", "Charging", "Carga", "Laden", "Carga", "Recharge", "Şarj", "Ładowanie"),
    "sec_charge_sub": ("Animazione, colore dell'auto", "Animation, car colour", "Animación, color del coche", "Animation, Autofarbe", "Animação, cor do carro", "Animation, couleur de la voiture", "Animasyon, araç rengi", "Animacja, kolor auta"),
    "sec_orig": ("App originale", "Original app", "App original", "Original-App", "App original", "Appli d'origine", "Orijinal uygulama", "Oryginalna aplikacja"),
    "sec_orig_sub": ("Sostituzione, apertura", "Replacement, opening", "Sustitución, apertura", "Ersetzen, öffnen", "Substituição, abertura", "Remplacement, ouverture", "Değiştirme, açma", "Zastępowanie, otwieranie"),
    "sec_checks": ("Controlli", "Checks", "Controles", "Prüfungen", "Verificações", "Contrôles", "Kontroller", "Kontrole"),
    "sec_checks_sub": ("Autodiagnosi, prova dei comandi", "Self-check, command test", "Autodiagnóstico, prueba de órdenes", "Selbsttest, Befehlstest", "Autodiagnóstico, teste dos comandos", "Autodiagnostic, test des commandes", "Otomatik kontrol, komut testi", "Autodiagnostyka, test poleceń"),
    "sec_look": ("Aspetto e lingua", "Look and language", "Aspecto e idioma", "Aussehen und Sprache", "Aspeto e idioma", "Apparence et langue", "Görünüm ve dil", "Wygląd i język"),
    "sec_look_sub": ("Tema, lingua", "Theme, language", "Tema, idioma", "Design, Sprache", "Tema, idioma", "Thème, langue", "Tema, dil", "Motyw, język"),
    "sec_system": ("Sistema", "System", "Sistema", "System", "Sistema", "Système", "Sistem", "System"),
    "sec_system_sub": ("Aggiornamenti, log, disinstalla", "Updates, logs, uninstall", "Actualizaciones, registros, desinstalar", "Updates, Logs, deinstallieren", "Atualizações, registos, desinstalar", "Mises à jour, journaux, désinstaller", "Güncellemeler, günlükler, kaldır", "Aktualizacje, dzienniki, odinstaluj"),
    "g_anim": ("Animazione", "Animation", "Animación", "Animation", "Animação", "Animation", "Animasyon", "Animacja"),
    "g_orig": ("App Energia originale", "Original Energy app", "App Energía original", "Original-Energie-App", "App Energia original", "Appli Énergie d'origine", "Orijinal Enerji uygulaması", "Oryginalna aplikacja Energia"),
    "g_checks": ("Autodiagnosi e prova dei comandi", "Self-check and command test", "Autodiagnóstico y prueba de órdenes", "Selbsttest und Befehlstest", "Autodiagnóstico e teste dos comandos", "Autodiagnostic et test des commandes", "Otomatik kontrol ve komut testi", "Autodiagnostyka i test poleceń"),
    "g_result": ("Risultato su quest'auto", "Result on this car", "Resultado en este coche", "Ergebnis bei diesem Auto", "Resultado neste carro", "Résultat sur cette voiture", "Bu araçtaki sonuç", "Wynik w tym aucie"),
    "g_theme": ("Tema", "Theme", "Tema", "Design", "Tema", "Thème", "Tema", "Motyw"),
    "g_lang": ("Lingua", "Language", "Idioma", "Sprache", "Idioma", "Langue", "Dil", "Język"),
    "g_updates": ("Aggiornamenti", "Updates", "Actualizaciones", "Updates", "Atualizações", "Mises à jour", "Güncellemeler", "Aktualizacje"),
    "g_log": ("Log e diagnostica", "Logs and diagnostics", "Registros y diagnóstico", "Logs und Diagnose", "Registos e diagnóstico", "Journaux et diagnostic", "Günlükler ve tanılama", "Dzienniki i diagnostyka"),
    "g_uninstall": ("Disinstalla", "Uninstall", "Desinstalar", "Deinstallieren", "Desinstalar", "Désinstaller", "Kaldır", "Odinstaluj"),
    "s_anim_sub2": ("L'auto che si collega e si carica, come nel launcher", "The car plugging in and charging, as in the launcher", "El coche que se conecta y se carga, como en el launcher", "Das Auto, das angeschlossen wird und lädt, wie im Launcher", "O carro a ligar-se e a carregar, como no launcher", "La voiture qui se branche et se recharge, comme dans le launcher", "Bağlanan ve şarj olan araç, launcher'daki gibi", "Auto, które się podłącza i ładuje, jak w launcherze"),
    "s_color": ("Colore dell'auto", "Car colour", "Color del coche", "Autofarbe", "Cor do carro", "Couleur de la voiture", "Araç rengi", "Kolor auta"),
    "s_orig_app": ("App Energia originale", "Original Energy app", "App Energía original", "Original-Energie-App", "App Energia original", "Appli Énergie d'origine", "Orijinal Enerji uygulaması", "Oryginalna aplikacja Energia"),
    "s_open": ("Apri", "Open", "Abrir", "Öffnen", "Abrir", "Ouvrir", "Aç", "Otwórz"),
    "s_autotest": ("Prova automatica dei comandi", "Automatic command test", "Prueba automática de órdenes", "Automatischer Befehlstest", "Teste automático dos comandos", "Test automatique des commandes", "Otomatik komut testi", "Automatyczny test poleceń"),
    "s_autotest_sub": ("Dopo ogni aggiornamento, ad auto ferma in P e senza cavo; ogni valore torna com'era", "After each update, with the car stopped in P and unplugged; every value is set back", "Tras cada actualización, con el coche parado en P y sin cable; cada valor vuelve a como estaba", "Nach jedem Update, Auto steht in P ohne Kabel; jeder Wert wird zurückgesetzt", "Após cada atualização, com o carro parado em P e sem cabo; cada valor volta ao que era", "Après chaque mise à jour, voiture à l'arrêt en P et sans câble ; chaque valeur est remise", "Her güncellemeden sonra, araç P'de dururken ve kablosuz; her değer eski haline döner", "Po każdej aktualizacji, gdy auto stoi na P bez kabla; każda wartość wraca do poprzedniej"),
    "s_test_never": ("Non ancora fatta", "Not run yet", "Aún no realizada", "Noch nicht durchgeführt", "Ainda não feito", "Pas encore effectué", "Henüz yapılmadı", "Jeszcze nie wykonano"),
    "s_test_result": ("%1$d comandi provati, %2$d non riusciti", "%1$d commands tested, %2$d failed", "%1$d órdenes probadas, %2$d fallidas", "%1$d Befehle getestet, %2$d fehlgeschlagen", "%1$d comandos testados, %2$d falhados", "%1$d commandes testées, %2$d échouées", "%1$d komut denendi, %2$d başarısız", "%1$d poleceń przetestowanych, %2$d nieudanych"),
    "s_theme_sub": ("Automatico: come il launcher MG4", "Automatic: like the MG4 launcher", "Automático: como el launcher MG4", "Automatisch: wie der MG4 Launcher", "Automático: como o launcher MG4", "Automatique : comme le launcher MG4", "Otomatik: MG4 launcher gibi", "Automatyczny: jak launcher MG4"),
    "s_up_to_date": ("Versione aggiornata", "Up to date", "Versión actualizada", "Aktuell", "Versão atualizada", "Version à jour", "Güncel sürüm", "Wersja aktualna"),
    "s_never_checked": ("Non ancora controllato", "Not checked yet", "Aún no comprobado", "Noch nicht geprüft", "Ainda não verificado", "Pas encore vérifié", "Henüz kontrol edilmedi", "Jeszcze nie sprawdzono"),
    "s_check_btn": ("Controlla", "Check", "Comprobar", "Prüfen", "Verificar", "Vérifier", "Kontrol et", "Sprawdź"),
    "s_install_btn": ("Installa", "Install", "Instalar", "Installieren", "Instalar", "Installer", "Yükle", "Zainstaluj"),
    "s_log_row": ("Invia i log", "Send the logs", "Enviar los registros", "Logs senden", "Enviar os registos", "Envoyer les journaux", "Günlükleri gönder", "Wyślij dzienniki"),
    "s_send_short": ("Invia", "Send", "Enviar", "Senden", "Enviar", "Envoyer", "Gönder", "Wyślij"),
    "s_uninstall": ("Disinstalla MG4 Energia", "Uninstall MG4 Energy", "Desinstalar MG4 Energía", "MG4 Energie deinstallieren", "Desinstalar o MG4 Energia", "Désinstaller MG4 Énergie", "MG4 Enerji'yi kaldır", "Odinstaluj MG4 Energia"),
    "s_uninstall_sub": ("L'app Energia originale resta e torna a funzionare come prima", "The original Energy app stays and works as before", "La app Energía original se queda y funciona como antes", "Die Original-Energie-App bleibt und funktioniert wie vorher", "A app Energia original fica e funciona como antes", "L'appli Énergie d'origine reste et fonctionne comme avant", "Orijinal Enerji uygulaması kalır ve eskisi gibi çalışır", "Oryginalna aplikacja Energia zostaje i działa jak wcześniej"),
    "s_uninstall_btn": ("Disinstalla", "Uninstall", "Desinstalar", "Deinstallieren", "Desinstalar", "Désinstaller", "Kaldır", "Odinstaluj"),
    "q_uninstall": ("Disinstallare MG4 Energia?", "Uninstall MG4 Energy?", "¿Desinstalar MG4 Energía?", "MG4 Energie deinstallieren?", "Desinstalar o MG4 Energia?", "Désinstaller MG4 Énergie ?", "MG4 Enerji kaldırılsın mı?", "Odinstalować MG4 Energia?"),
    "at_text": ("La prova automatica dei comandi parte tra %1$d s: tocca Annulla per non farla", "The automatic command test starts in %1$d s: tap Cancel to skip it", "La prueba automática de órdenes empieza en %1$d s: toca Cancelar para no hacerla", "Der automatische Befehlstest startet in %1$d s: Abbrechen tippen, um ihn auszulassen", "O teste automático dos comandos começa dentro de %1$d s: toca em Cancelar para não o fazer", "Le test automatique des commandes démarre dans %1$d s : touche Annuler pour l'éviter", "Otomatik komut testi %1$d sn içinde başlıyor: yapmamak için İptal'e dokun", "Automatyczny test poleceń zacznie się za %1$d s: dotknij Anuluj, aby go pominąć"),
    "at_now": ("Prova ora", "Test now", "Probar ahora", "Jetzt testen", "Testar agora", "Tester maintenant", "Şimdi dene", "Testuj teraz"),
    # ---- aggiornamenti (come MG4 Clima)
    "u_q_title": ("È disponibile MG4 Energia %1$s", "MG4 Energy %1$s is available", "MG4 Energía %1$s está disponible", "MG4 Energie %1$s ist verfügbar", "O MG4 Energia %1$s está disponível", "MG4 Énergie %1$s est disponible", "MG4 Enerji %1$s hazır", "Dostępna jest MG4 Energia %1$s"),
    "u_q_text": ("Vuoi aggiornarla adesso? Ci vuole meno di un minuto. Puoi farlo anche più tardi da Impostazioni.", "Update now? It takes less than a minute. You can also do it later from Settings.", "¿Actualizar ahora? Tarda menos de un minuto. También puedes hacerlo más tarde desde Ajustes.", "Jetzt aktualisieren? Das dauert weniger als eine Minute. Du kannst es auch später in den Einstellungen tun.", "Atualizar agora? Demora menos de um minuto. Também podes fazê-lo mais tarde nas Definições.", "Mettre à jour maintenant ? Cela prend moins d'une minute. Tu peux aussi le faire plus tard dans Réglages.", "Şimdi güncellensin mi? Bir dakikadan kısa sürer. Daha sonra Ayarlar'dan da yapabilirsin.", "Zaktualizować teraz? Zajmie to mniej niż minutę. Możesz to zrobić też później w Ustawieniach."),
    "u_checking": ("Controllo…", "Checking…", "Buscando…", "Prüfe…", "A verificar…", "Vérification…", "Denetleniyor…", "Sprawdzanie…"),
    "u_none": ("Nessuna versione pubblicata", "No version published", "Ninguna versión publicada", "Keine Version veröffentlicht", "Nenhuma versão publicada", "Aucune version publiée", "Yayımlanmış sürüm yok", "Brak opublikowanej wersji"),
    "u_available": ("Disponibile la %1$s", "Available: %1$s", "Disponible: %1$s", "Verfügbar: %1$s", "Disponível: %1$s", "Disponible : %1$s", "Mevcut: %1$s", "Dostępna: %1$s"),
    "u_latest": ("Hai l'ultima versione (%1$s)", "You have the latest version (%1$s)", "Tienes la última versión (%1$s)", "Du hast die neueste Version (%1$s)", "Tens a versão mais recente (%1$s)", "Tu as la dernière version (%1$s)", "En son sürüm sende (%1$s)", "Masz najnowszą wersję (%1$s)"),
    "u_check_failed": ("Controllo non riuscito: %1$s", "Check failed: %1$s", "Búsqueda fallida: %1$s", "Prüfung fehlgeschlagen: %1$s", "Verificação falhou: %1$s", "Vérification échouée : %1$s", "Denetim başarısız: %1$s", "Sprawdzanie nie powiodło się: %1$s"),
    "u_downloading": ("Download…", "Downloading…", "Descargando…", "Lade herunter…", "A transferir…", "Téléchargement…", "İndiriliyor…", "Pobieranie…"),
    "u_download_pct": ("Download %1$d%%", "Downloading %1$d%%", "Descargando %1$d%%", "Lade herunter %1$d%%", "A transferir %1$d%%", "Téléchargement %1$d%%", "İndiriliyor %%%1$d", "Pobieranie %1$d%%"),
    "u_bad_file": ("il file scaricato non è quello giusto", "the downloaded file is not the right one", "el archivo descargado no es el correcto", "die heruntergeladene Datei ist nicht die richtige", "o ficheiro transferido não é o correto", "le fichier téléchargé n'est pas le bon", "indirilen dosya doğru değil", "pobrany plik nie jest właściwy"),
    "u_not_app": ("non è MG4 Energia", "not MG4 Energy", "no es MG4 Energía", "nicht MG4 Energie", "não é o MG4 Energia", "ce n'est pas MG4 Énergie", "MG4 Enerji değil", "to nie MG4 Energia"),
    "u_installing": ("Installazione della %1$s…", "Installing %1$s…", "Instalando %1$s…", "Installiere %1$s…", "A instalar %1$s…", "Installation de la %1$s…", "%1$s yükleniyor…", "Instalowanie %1$s…"),
    "u_failed": ("Non riuscito: %1$s", "Failed: %1$s", "Fallido: %1$s", "Fehlgeschlagen: %1$s", "Falhou: %1$s", "Échec : %1$s", "Başarısız: %1$s", "Niepowodzenie: %1$s"),
    "u_apk_missing": ("APK non trovato su GitHub", "APK not found on GitHub", "APK no encontrado en GitHub", "APK auf GitHub nicht gefunden", "APK não encontrado no GitHub", "APK introuvable sur GitHub", "APK GitHub'da bulunamadı", "Nie znaleziono APK na GitHubie"),
    "u_updated": ("Aggiornata", "Updated", "Actualizada", "Aktualisiert", "Atualizada", "Mise à jour faite", "Güncellendi", "Zaktualizowano"),
    "u_install_failed": ("Installazione non riuscita: %1$s", "Install failed: %1$s", "Instalación fallida: %1$s", "Installation fehlgeschlagen: %1$s", "Instalação falhou: %1$s", "Installation échouée : %1$s", "Yükleme başarısız: %1$s", "Instalacja nie powiodła się: %1$s"),
    "u_bad_sign": ("firma diversa: non installato", "different signature: not installed", "firma distinta: no instalado", "andere Signatur: nicht installiert", "assinatura diferente: não instalado", "signature différente : non installé", "farklı imza: yüklenmedi", "inny podpis: nie zainstalowano"),
}


def esc(t):
    t = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    t = t.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"').replace("\n", "\\n")
    if t.startswith("?") or t.startswith("@"):
        t = "\\" + t
    return t


def main():
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "app", "res")
    bad = [k for k, v in S.items() if len(v) != len(LANGS)]
    if bad:
        sys.exit("voci senza %d traduzioni: %s" % (len(LANGS), bad))
    for i, lang in enumerate(LANGS):
        folder = "values" if lang == "en" else "values-" + lang
        os.makedirs(os.path.join(root, folder), exist_ok=True)
        lines = ['<?xml version="1.0" encoding="utf-8"?>',
                 '<!-- generato da i18n.py: non modificare a mano -->', '<resources>']
        for k, v in S.items():
            t = v[i]
            fmt = re.search(r"%(\d+\$)?[sd]", t)
            attr = "" if fmt else ' formatted="false"'
            lines.append('    <string name="%s"%s>%s</string>' % (k, attr, esc(t)))
        lines.append("</resources>")
        with open(os.path.join(root, folder, "strings.xml"), "w", encoding="utf-8") as f:
            f.write("\n".join(lines) + "\n")
    print("%d testi × %d lingue" % (len(S), len(LANGS)))


if __name__ == "__main__":
    main()

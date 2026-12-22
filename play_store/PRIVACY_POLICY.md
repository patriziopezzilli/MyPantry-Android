# Informativa sulla Privacy — MyPantry (Android)

**Ultimo aggiornamento:** Dicembre 2026  
**Sviluppatore:** Patrizio Pezzilli

MyPantry rispetta la tua privacy. I tuoi dati di dispensa, prodotti, scadenze e liste della spesa sono salvati localmente sul tuo dispositivo.

## 1. Dati raccolti e sincronizzazione cloud (opzionale)
- **Modalità locale**: se usi l'app offline, nessun dato alimentare o lista della spesa lascia il tuo telefono.
- **Sincronizzazione Famiglia (Firebase)**: se crei una dispensa online o ti unisci tramite codice a 6 caratteri, le categorie, i prodotti, le liste della spesa e lo streak familiare vengono archiviati su Google Firebase Firestore con trasmissione crittografata (TLS) per consentire la condivisione tra i tuoi dispositivi e familiari.
- **Classifica Globale (opzionale)**: se decidi volontariamente di partecipare alla classifica globale, vengono pubblicati solo il nome squadra scelto da te e i contatori aggregati di prodotti salvati e sprecati. I nomi dei tuoi prodotti, le liste e il codice dispensa non vengono mai pubblicati. Puoi uscire in qualsiasi momento dalle Impostazioni e i tuoi dati dalla classifica vengono rimossi.

## 2. Fotocamera e riconoscimento testo (OCR)
- La fotocamera viene utilizzata esclusivamente su tua iniziativa per inquadrare codici a barre, fotografare scontrini o leggere la data di scadenza sulle confezioni.
- L'elaborazione OCR di scontrini e date avviene **interamente sul dispositivo** tramite ML Kit: le immagini non vengono inviate né salvate su server esterni.
- Per la ricerca dei prodotti tramite codice a barre viene inviato il solo codice numerico all'API pubblica Open Food Facts per recuperare nome e categoria del prodotto.

## 3. Statistiche di utilizzo e AI sul dispositivo
- Al primo avvio ti chiediamo il consenso per statistiche anonime di utilizzo (Firebase Analytics). Puoi rifiutare o modificare la scelta in qualsiasi momento dalle **Impostazioni**. Queste statistiche non contengono mai nomi di prodotti o di liste.
- Le funzioni **"Cosa cucino?"** e **"Menu settimanale"**, ove disponibili sui dispositivi supportati con Google Gemini Nano, vengono eseguite localmente sul telefono senza inviare nomi di ingredienti a server esterni.

## 4. Eliminazione dei dati e contatti
Puoi uscire dalla sincronizzazione cloud o dalla classifica in qualsiasi momento dalle Impostazioni dell'app oppure disinstallare l'app per rimuovere tutti i dati locali. Per richieste relative alla privacy puoi contattare lo sviluppatore tramite l'indirizzo email indicato nella scheda Play Store.

---

# Privacy Policy — MyPantry (Android)

**Last updated:** December 2026  
**Developer:** Patrizio Pezzilli

MyPantry respects your privacy. Your pantry items, expiration dates, and shopping lists are stored locally on your device.

## 1. Data & Optional Cloud Sync
- **Offline mode**: when using the app locally, no pantry products or shopping list names ever leave your phone.
- **Family Sync (Firebase)**: if you enable online sync by creating or joining a pantry via a 6-character code, your pantry items, categories, lists, and streak are stored in Google Firebase Firestore over encrypted connections (TLS) so your family devices stay in sync.
- **Global Leaderboard (optional)**: if you opt in, only your chosen team nickname and aggregate saved/wasted counts are published — never your products, lists, or pantry code. You can opt out at any time in Settings to remove your team.

## 2. Camera & On-Device OCR
- Camera access is used only when you choose to scan a barcode, receipt, or expiration label.
- Receipt and expiration-date OCR run **100% on device** using Google ML Kit; photos are never uploaded.
- Barcode lookups query the Open Food Facts API using only the barcode number.

## 3. Analytics & On-Device AI
- Anonymous usage analytics (Firebase Analytics) require your explicit opt-in and can be toggled off anytime in **Settings**. Product and list names are never collected.
- On supported devices with on-device Google Gemini Nano, **"What can I cook?"** and **Weekly Menu** run locally on your phone without sending ingredient names off-device.

## 4. Data Deletion & Contact
You can leave a shared pantry or the leaderboard anytime in **Settings**, or uninstall the app to delete local data. For privacy requests, contact the developer using the email address listed on the Google Play Store page.

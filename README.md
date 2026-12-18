# EventRadar Android 0.5

Applicazione Android gratuita per consultare eventi geolocalizzati e importare post e locandine social **condivisi volontariamente** dall'utente. **Non** accede automaticamente ai feed privati dei social o alle loro API senza autorizzazione.

## Funzioni implementate

- APK Android: interfaccia locale incorporata in una WebView.
- GPS Android con richiesta autorizzazione, raggio 10–150 km, località Pesaro / Legnago.
- Ricezione di contenuti `Condividi → EventRadar` da Facebook, Instagram, TikTok, X e altre app, se Android offre l'opzione.
- OCR locale di locandine condivise oppure selezionate dalla galleria, con Google ML Kit (libreria gratuita).
- Estrazione euristica di date e località. Le segnalazioni senza entrambi restano "Da verificare".
- Eventi salvati localmente sullo smartphone, preferiti, ricerca e filtri.
- Connettore Ticketmaster Discovery API: richiede chiave developer gratuita personale. Non è obbligatorio.
- Collegamenti a ricerche pubbliche sui principali portali e social.

## Limiti importanti

- Nessuna lettura automatica illimitata dei feed Facebook / Instagram / TikTok / X: login e password non danno accesso API generale.
- URL social condivisi senza testo leggibile non sono sufficienti per estrarre tutti i dettagli. Il contenuto resta in revisione.
- L'OCR riconosce testo in italiano e latino, ma non garantisce estrazione accurata: verificare i dati.
- Alcune località sono riconosciute tramite un dizionario iniziale; è espandibile.
- Non sono presenti eventi inventati né chiavi API incorporate.
- L'APK di debug è firmato automaticamente dalla compilazione e installabile, ma non è una release destinata al Play Store.
- Non inserire chiavi API nel repository GitHub. Le chiavi si impostano dentro l'APK.

## Compilazione gratuita con GitHub Actions

1. Creare un repository GitHub (possibilmente **privato** per il progetto personale; verificare le quote Actions gratuite).
2. Caricare nel repository **il contenuto** di questa cartella, mantenendo `.github/workflows/build-apk.yml`.
3. Aprire la scheda **Actions → Compila EventRadar APK** e avviare `Run workflow`, oppure attendere il `push` su `main`.
4. Scaricare l'artifact `EventRadar-Android-APK` e aprire `app-debug.apk` sullo smartphone Android.

Per compilare in locale: Java 17, Android SDK 35, Gradle 8.11.1, Android Gradle Plugin 8.9.1; comando `gradle :app:assembleDebug`.

## Sicurezza

Il progetto non richiede username/password social. La condivisione è avviata dall'utente, e ogni link esterno apre il browser del dispositivo. La chiave Ticketmaster è salvata nelle preferenze private dell'app (non cifrata con una chiave hardware).

## Stato di verifica

Sorgenti predisposti, da compilare e collaudare su Android. Un APK già compilato non è incluso nell'archivio sorgente.

## Catalogo pubblico 0.5

Il file `catalog.json` contiene eventi verificati da fonti pubbliche indicizzate, salvati come dati brevi con link originali, data e coordinate cittadine indicative. L’app aggiorna il catalogo all’apertura e tramite il pulsante Aggiorna eventi; conserva una copia locale e mostra i risultati per GPS/località, raggio e periodo. La ricerca pubblica programmata viene svolta all’esterno dell’APK; i feed social non sono interrogabili direttamente senza permessi. Il catalogo di partenza copre le aree Pesaro e Legnago e non pretende di essere esaustivo. Gli aggiornamenti al solo catalog.json non ricompilano l’app.

# Decodifica SDOCX per Android

App Android nativa (Kotlin + Jetpack Compose) che apre le note di Samsung Notes (`.sdocx`),
ne mostra le pagine, le confronta con i PDF esportati da Samsung Notes e crea il PDF della nota.
È la versione per telefono e tablet dello strumento web «Decodifica SDOCX», con lo stesso stile
(IBM Plex, accento `#1f4fd8`, tema chiaro e scuro).

## Cosa fa

- **Aggiungi cartella / Aggiungi file**: cerca `.sdocx` e `.pdf` anche nelle sottocartelle; le cartelle restano autorizzate e vengono rilette all'avvio.
- **Apri con**: un `.sdocx` aperto da un'altra app (file manager, Drive, Telegram…) viene aperto subito.
- **Anteprima**: pagine decodificate, caricate mentre scorri.
- **Confronto con PDF**: nota e PDF di Samsung Notes affiancati, con la somiglianza per pagina e i giudizi «Accettabile» / «Da rivedere».
- **Riepilogo**: analizza tutte le note (pagine, oggetti, tratti, sfondi PDF, avvisi, somiglianza) e salva un CSV.
- **Salva PDF / Condividi**.

L'abbinamento nota–PDF segue le regole della versione web: stesso nome, ignorando il prefisso tra
parentesi quadre (`[Lezione]`…) e un eventuale `(1)` finale. Nessun file lascia il telefono.

## Come è fatta

- `native/sdocx-jni/`: piccola libreria Rust che usa il motore [twangodev/sdocx](https://github.com/twangodev/sdocx)
  1.2.0 e lo espone a Kotlin via JNI (apri nota, riepilogo, PDF delle pagine).
- L'anteprima disegna con `PdfRenderer` di Android lo stesso PDF che viene esportato: ciò che vedi è ciò che salvi.
- `app/`: interfaccia in Jetpack Compose, minSdk 26 (Android 8.0).

## Compilare

Serve Android SDK con NDK, Rust e `cargo-ndk`:

```sh
rustup target add aarch64-linux-android x86_64-linux-android
cargo install cargo-ndk
cd android
./gradlew assembleRelease      # compila anche la libreria Rust
```

L'APK firmato con la chiave di debug è in `app/build/outputs/apk/release/`.
Ad ogni push la GitHub Action «App Android» compila l'APK e lo allega all'esecuzione.

## Licenza

Il motore `sdocx` è GPL-3.0, quindi questa app (cartella `android/`) è distribuita con licenza
**GPL-3.0 o successiva** (vedi `LICENSE`). Il resto del repository resta sotto Unlicense.
I caratteri IBM Plex sono distribuiti con SIL Open Font License 1.1 (`app/src/main/assets/licenses/`).

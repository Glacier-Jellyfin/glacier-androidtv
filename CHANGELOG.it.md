# Changelog (Italiano)

The Italian release notes, shown in the app when its language is Italian.
Every version section mirrors the one in [CHANGELOG.md](CHANGELOG.md), with
these subsections in this order: `### Novità`, `### Miglioramenti`,
`### Correzioni`, `### Problemi noti`. Versions before 0.13.0 exist only in
English.

## [Unreleased]

## [0.16.0] - 2027-01-02

### Novità
- Le tue richieste Seerr in un unico posto: la nuova pagina «Richieste» mostra cosa è aperto, disponibile o rifiutato, e lì o nella pagina del titolo puoi ritirare una richiesta. Da Impostazioni › Richieste porti quelle in attesa di approvazione anche nella Home e nella ricerca

### Miglioramenti
- La sincronizzazione dei sottotitoli ora si può spostare fino a 10 minuti in entrambe le direzioni, e tenendo premuto il tasto ci si arriva più in fretta. I sottotitoli contenuti nel file video si possono anticipare solo fino a circa 2 minuti e, se posticipati, mancano per altrettanto tempo dopo un avvio o un salto

### Correzioni
- Nei film con più tracce audio o sottotitoli in formati diversi ora viene riprodotta la traccia scelta
- Saltare in avanti durante una breve interruzione di rete non termina più la riproduzione con un errore
- «Riprova» dopo un errore di riproduzione ora continua da dove si era fermata la riproduzione
- OK su «Riprova» dopo un errore di riproduzione ora funziona alla prima pressione
- La ricerca vocale ora riprende da sola quello che dici. Glacier ascolta da sé invece di usare la finestra di Google, perciò chiede una volta il microfono

## [0.15.1] - 2026-12-25

### Correzioni
- La riproduzione non si blocca più quando un ricevitore o un televisore smette di accettare l’audio come bitstream. Glacier decodifica allora l’audio da sé (#74)
- Il DTS-HD a 96 o 192 kHz non si blocca più dopo un istante quando va al ricevitore come bitstream (#74)

## [0.15.0] - 2026-12-23

### Novità
- La ricerca ha un pulsante dedicato alla ricerca vocale. Compare sulle TV con riconoscimento vocale, non su Fire TV
- Glacier chiede se stai ancora guardando dopo 3 episodi o 90 minuti senza premere tasti. Puoi modificarlo o disattivarlo in Impostazioni › Riproduzione
- Film ed episodi si possono aggiungere alle playlist dalla loro pagina e togliere di nuovo dalla pagina della playlist

### Correzioni
- Glacier non si chiude più all’avvio quando il server elenca un titolo due volte (#68)
- Quando togli un titolo da una playlist, il focus passa al successivo invece di tornare in cima alla pagina

## [0.14.0] - 2026-12-17

### Novità
- Glacier ora parla polacco, cinese (semplificato), ungherese e rumeno

### Correzioni
- Le impostazioni mostrano di nuovo la versione attuale del server invece di quella salvata all’accesso
- Un tasto ancora premuto quando inizia l’episodio successivo non fa più avanzare il nuovo episodio
- Destra sull’ultima scheda di una riga resta lì invece di saltare nella barra di navigazione
- Giù dal cast in una pagina dei dettagli porta direttamente alla riga successiva

## [0.13.0] - 2026-12-10

### Novità
- Continua a guardare nella home può mostrare le immagini degli episodi invece di quelle della serie. Attivalo in Impostazioni › Home › Immagini degli episodi (#60)
- Glacier ora parla francese, olandese, portoghese e italiano

### Correzioni
- L’anteprima della ricerca nel player mostra di nuovo l’immagine giusta invece di un taglio su più immagini
- I video in file MKV con tracce compresse con zlib si riproducono di nuovo invece di fallire subito (#65)
- Un errore di riproduzione non abbassa più la qualità del prossimo avvio (#65)
- Un titolo su due righe in evidenza non spinge più l’etichetta «Continua a guardare» nella barra di navigazione. La descrizione mostra allora due righe

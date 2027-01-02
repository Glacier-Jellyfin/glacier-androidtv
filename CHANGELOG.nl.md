# Changelog (Nederlands)

The Dutch release notes, shown in the app when its language is Dutch.
Every version section mirrors the one in [CHANGELOG.md](CHANGELOG.md), with
these subsections in this order: `### Nieuw`, `### Verbeterd`,
`### Opgelost`, `### Bekende problemen`. Versions before 0.13.0 exist
only in English.

## [Unreleased]

## [0.16.0] - 2027-01-02

### Nieuw
- Je eigen Seerr-aanvragen op één plek: de nieuwe pagina ‘Aanvragen’ toont wat open, beschikbaar of afgewezen is, en daar of op de titelpagina kun je een aanvraag intrekken. Via Instellingen › Aanvragen zet je die op goedkeuring wachten ook op het startscherm en bij het zoeken

### Verbeterd
- De timing van ondertitels kan nu tot 10 minuten in beide richtingen worden verschoven, en met de toets ingedrukt gaat het sneller. Ondertitels in het videobestand kunnen maar tot ongeveer 2 minuten eerder worden getoond en ontbreken, als ze later staan, na een start of sprong even lang

### Opgelost
- Films met meerdere audio- of ondertitelsporen in verschillende formaten spelen nu het gekozen spoor af
- Vooruitspringen tijdens een korte netwerkstoring beëindigt het afspelen niet meer met een fout
- ‘Opnieuw proberen’ na een afspeelfout gaat nu verder waar het afspelen was gestopt
- OK op ‘Opnieuw proberen’ na een afspeelfout werkt nu bij de eerste druk
- Gesproken zoeken neemt nu vanzelf over wat je zegt. Glacier luistert zelf in plaats van het venster van Google te gebruiken en vraagt daarom één keer om de microfoon

## [0.15.1] - 2026-12-25

### Opgelost
- Het afspelen loopt niet meer vast wanneer een receiver of tv het geluid niet langer als bitstream aanneemt. Glacier decodeert het geluid dan zelf (#74)
- DTS-HD met 96 of 192 kHz loopt niet meer na een moment vast wanneer het als bitstream naar de receiver gaat (#74)

## [0.15.0] - 2026-12-23

### Nieuw
- Zoeken heeft een eigen knop voor gesproken zoeken. Die verschijnt op tv’s met spraakherkenning, niet op Fire TV
- Glacier vraagt na 3 afleveringen of 90 minuten zonder toetsdruk of je nog kijkt. Via Instellingen › Afspelen kun je dit aanpassen of uitzetten
- Films en afleveringen kun je op hun pagina aan afspeellijsten toevoegen en op de pagina van de afspeellijst weer verwijderen

### Opgelost
- Glacier crasht niet meer bij het opstarten wanneer de server een titel twee keer aanlevert (#68)
- Als je een titel uit een afspeellijst verwijdert, gaat de focus naar de volgende in plaats van naar boven

## [0.14.0] - 2026-12-17

### Nieuw
- Glacier spreekt nu Pools, Chinees (vereenvoudigd), Hongaars en Roemeens

### Opgelost
- De instellingen tonen weer de huidige versie van de server in plaats van de versie die bij het aanmelden is opgeslagen
- Een toets die nog ingedrukt is als de volgende aflevering begint, spoelt niet meer in de nieuwe aflevering
- Rechts op de laatste kaart van een rij blijft daar in plaats van naar de navigatiebalk te springen
- Omlaag vanuit de cast op een detailpagina gaat direct naar de volgende rij

## [0.13.0] - 2026-12-10

### Nieuw
- Verder kijken op het startscherm kan afbeeldingen van afleveringen tonen in plaats van die van de serie. Zet het aan via Instellingen › Start › Afbeeldingen van afleveringen (#60)
- Glacier spreekt nu Frans, Nederlands, Portugees en Italiaans

### Opgelost
- De voorvertoning bij het spoelen in de speler toont weer het juiste beeld in plaats van een snede over meerdere beelden
- Video’s in MKV-bestanden met zlib-gecomprimeerde sporen spelen weer af in plaats van meteen te mislukken (#65)
- Een afspeelfout verlaagt de kwaliteit van de volgende start niet meer (#65)
- Een titel van twee regels in de spotlight duwt het label ‘Verder kijken’ niet meer tegen de navigatiebalk. De beschrijving toont dan twee regels

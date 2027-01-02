# Changelog (Română)

This file holds the Romanian release notes, shown in the app when its language is Romanian.
Every version section mirrors the one in [CHANGELOG.md](CHANGELOG.md), with
these subsections in this order: `### Noutăți`, `### Îmbunătățiri`,
`### Corecții`, `### Probleme cunoscute`. Versions before 0.14.0 exist
only in English.

## [Unreleased]

## [0.16.0] - 2027-01-02

### Noutăți
- Solicitările tale Seerr într-un singur loc: noua pagină „Solicitări” arată ce este deschis, disponibil sau respins, iar acolo sau pe pagina titlului poți retrage o solicitare. Din Setări › Solicitări le pui pe cele care așteaptă aprobarea și pe ecranul principal și în căutare

### Îmbunătățiri
- Sincronizarea subtitrărilor poate fi acum decalată cu până la 10 minute în ambele direcții, iar ținând tasta apăsată ajungi mai repede. Subtitrările din fișierul video pot fi afișate cu cel mult aproximativ 2 minute mai devreme, iar dacă sunt întârziate, lipsesc tot atâta timp după o pornire sau un salt

### Corecții
- Filmele cu mai multe piste audio sau de subtitrare în formate diferite redau acum pista aleasă
- Saltul înainte în timpul unei scurte căderi a rețelei nu mai oprește redarea cu o eroare
- „Încearcă din nou” după o eroare de redare continuă acum de unde s-a oprit redarea
- OK pe „Încearcă din nou” după o eroare de redare funcționează acum de la prima apăsare
- Căutarea vocală preia acum singură ceea ce spui. Glacier ascultă el însuși în loc să folosească fereastra Google, așa că cere o dată microfonul

## [0.15.1] - 2026-12-25

### Corecții
- Redarea nu mai îngheață când un receiver sau un televizor nu mai acceptă sunetul ca bitstream. Glacier decodează atunci sunetul singur (#74)
- DTS-HD la 96 sau 192 kHz nu mai îngheață după o clipă când ajunge la receiver ca bitstream (#74)

## [0.15.0] - 2026-12-23

### Noutăți
- Căutarea are un buton separat pentru căutarea vocală. Apare pe televizoarele cu recunoaștere vocală, nu pe Fire TV
- Glacier întreabă dacă mai urmărești după 3 episoade sau 90 de minute fără nicio apăsare de tastă. Poți schimba sau dezactiva asta în Setări › Redare
- Filmele și episoadele pot fi adăugate în liste de redare din pagina lor și scoase din nou din pagina listei de redare

### Corecții
- Glacier nu se mai închide la pornire când serverul listează un titlu de două ori (#68)
- Când scoți un titlu dintr-o listă de redare, focalizarea trece la următorul, nu în partea de sus a paginii

## [0.14.0] - 2026-12-17

### Noutăți
- Glacier vorbește acum poloneză, chineză (simplificată), maghiară și română

### Corecții
- Setările arată din nou versiunea actuală a serverului, nu pe cea salvată la conectare
- O tastă ținută apăsată când începe episodul următor nu mai derulează în episodul nou
- Dreapta pe ultimul card dintr-un rând rămâne în rând, în loc să sară în bara de navigare
- Jos din distribuție, pe o pagină de detalii, duce direct la rândul următor

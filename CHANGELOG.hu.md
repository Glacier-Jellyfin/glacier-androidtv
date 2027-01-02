# Changelog (Magyar)

This file holds the Hungarian release notes, shown in the app when its language is Hungarian.
Every version section mirrors the one in [CHANGELOG.md](CHANGELOG.md), with
these subsections in this order: `### Újdonságok`, `### Fejlesztések`,
`### Javítások`, `### Ismert problémák`. Versions before 0.14.0 exist
only in English.

## [Unreleased]

## [0.16.0] - 2027-01-02

### Újdonságok
- A saját Seerr-kérések egy helyen: az új „Kérések” oldal megmutatja, mi nyitott, elérhető vagy elutasított, és ott vagy a címoldalon vissza is vonhat egy kérést. A Beállítások › Kérések menüben a jóváhagyásra várókat a kezdőlapra és a keresésbe is kiteheti

### Fejlesztések
- A felirat időzítése most már mindkét irányban akár 10 perccel is eltolható, és a gombot nyomva tartva gyorsabban odaérsz. A videofájlban lévő feliratok legfeljebb körülbelül 2 perccel jeleníthetők meg korábban, későbbre állítva pedig indítás vagy ugrás után ugyanennyi ideig hiányoznak

### Javítások
- A több, eltérő formátumú hang- vagy feliratsávot tartalmazó filmeknél most a kiválasztott sáv szól vagy jelenik meg
- Az előreugrás rövid hálózatkimaradás közben már nem állítja le hibával a lejátszást
- Lejátszási hiba után az „Újrapróbálás” most ott folytatja, ahol a lejátszás megállt
- Lejátszási hiba után az „Újrapróbálás” gombon az OK most már elsőre működik
- A hangalapú keresés most magától átveszi, amit mond. A Glacier a Google párbeszédablaka helyett saját maga figyel, ezért egyszer engedélyt kér a mikrofonhoz

## [0.15.1] - 2026-12-25

### Javítások
- A lejátszás már nem fagy le, ha az erősítő vagy a tévé nem fogadja tovább a hangot bitstreamként. Ilyenkor a Glacier maga dekódolja a hangot (#74)
- A 96 vagy 192 kHz-es DTS-HD már nem fagy le egy pillanat után, ha bitstreamként megy az erősítőre (#74)

## [0.15.0] - 2026-12-23

### Újdonságok
- A keresés saját gombot kapott a hangalapú kereséshez. A beszédfelismerést támogató tévéken jelenik meg, Fire TV-n nem
- A Glacier 3 epizód vagy 90 perc gombnyomás nélkül eltelt idő után megkérdezi, hogy még nézed-e. Módosíthatod vagy kikapcsolhatod itt: Beállítások › Lejátszás
- A filmek és epizódok a saját oldalukról lejátszási listához adhatók, és a lista oldalán újra kivehetők belőle

### Javítások
- A Glacier már nem omlik össze induláskor, ha a szerver kétszer adja vissza ugyanazt a címet (#68)
- Ha kivesz valamit egy lejátszási listából, a fókusz a következő elemre ugrik, nem az oldal tetejére

## [0.14.0] - 2026-12-17

### Újdonságok
- A Glacier mostantól lengyel, kínai (egyszerűsített), magyar és román nyelven is elérhető

### Javítások
- A beállítások ismét a szerver aktuális verzióját mutatják a bejelentkezéskor mentett helyett
- Ha egy gomb még le van nyomva a következő epizód kezdetekor, az már nem teker az új epizódban
- A sor utolsó kártyáján a Jobbra ott marad, és nem ugrik a navigációs sávra
- A szereplőktől a Le gomb a részletek oldalán közvetlenül a következő sorra visz

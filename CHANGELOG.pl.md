# Changelog (Polski)

This file holds the Polish release notes, shown in the app when its language is Polish.
Every version section mirrors the one in [CHANGELOG.md](CHANGELOG.md), with
these subsections in this order: `### Nowości`, `### Ulepszenia`,
`### Poprawki`, `### Znane problemy`. Versions before 0.14.0 exist
only in English.

## [Unreleased]

## [0.16.0] - 2027-01-02

### Nowości
- Twoje prośby w Seerr w jednym miejscu: nowa strona „Prośby” pokazuje, co jest otwarte, dostępne lub odrzucone, a prośbę możesz wycofać tam albo na stronie tytułu. W Ustawienia › Prośby dodasz te czekające na zatwierdzenie też do ekranu głównego i wyszukiwarki

### Ulepszenia
- Napisy można teraz przesunąć w czasie nawet o 10 minut w obie strony, a przytrzymując klawisz, dojdziesz tam szybciej. Napisy zawarte w pliku wideo można wyświetlić najwyżej około 2 minuty wcześniej, a opóźnione nie pojawiają się przez taki sam czas po starcie lub przeskoku

### Poprawki
- W filmach z kilkoma ścieżkami dźwięku lub napisów w różnych formatach odtwarzana jest teraz wybrana ścieżka
- Przewinięcie do przodu podczas krótkiej przerwy w sieci nie kończy już odtwarzania błędem
- „Spróbuj ponownie” po błędzie odtwarzania wznawia teraz od miejsca, w którym odtwarzanie się zatrzymało
- Naciśnięcie OK na „Spróbuj ponownie” po błędzie odtwarzania działa teraz za pierwszym razem
- Wyszukiwanie głosowe samo przejmuje teraz to, co mówisz. Glacier słucha sam zamiast korzystać z okna Google, dlatego raz prosi o dostęp do mikrofonu

## [0.15.1] - 2026-12-25

### Poprawki
- Odtwarzanie nie zawiesza się już, gdy amplituner lub telewizor przestaje przyjmować dźwięk jako bitstream. Glacier sam wtedy dekoduje dźwięk (#74)
- DTS-HD 96 lub 192 kHz nie zawiesza się już po chwili, gdy trafia do amplitunera jako bitstream (#74)

## [0.15.0] - 2026-12-23

### Nowości
- Wyszukiwarka ma osobny przycisk wyszukiwania głosowego. Pojawia się na telewizorach z rozpoznawaniem mowy, nie na Fire TV
- Po 3 odcinkach lub 90 minutach bez naciśnięcia klawisza Glacier pyta, czy nadal oglądasz. Zmienisz to lub wyłączysz w Ustawienia › Odtwarzanie
- Filmy i odcinki można dodawać do list odtwarzania z ich stron i usuwać z powrotem na stronie listy odtwarzania

### Poprawki
- Glacier nie zamyka się już przy uruchamianiu, gdy serwer podaje ten sam tytuł dwa razy (#68)
- Po usunięciu tytułu z listy odtwarzania fokus przechodzi na następny, a nie na górę strony

## [0.14.0] - 2026-12-17

### Nowości
- Glacier mówi teraz po polsku, chińsku (uproszczonym), węgiersku i rumuńsku

### Poprawki
- Ustawienia znów pokazują aktualną wersję serwera zamiast tej zapisanej przy logowaniu
- Klawisz przytrzymany w chwili, gdy zaczyna się następny odcinek, nie przewija już nowego odcinka
- Prawo na ostatniej karcie rzędu zostaje w rzędzie zamiast przeskakiwać na pasek nawigacji
- Dół z obsady na stronie szczegółów prowadzi prosto do następnego rzędu

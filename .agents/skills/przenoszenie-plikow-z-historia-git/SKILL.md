---
name: przenoszenie-plikow-z-historia-git
description: >-
  Przenoszenie pliku lub klasy do innego pakietu oraz zmiana nazwy pliku lub
  klasy tak, aby git pokazywał to jako rename i zachował czytelną historię
  (git log --follow, blame). Use when moving or renaming source files,
  classes, packages or test sources; trigger on "przenieś plik", "przenieś
  klasę do domeny", "zmień nazwę klasy", "move file to another package",
  "rename class", "refactor package structure", "zmiana pakietu".
---

# Przenoszenie i zmiana nazwy pliku z zachowaniem historii w git

Refaktoring polegający na zmianie ścieżki pliku (pakiet, katalog, moduł),
zmianie nazwy pliku albo nazwy typu w pliku. Celem jest to, żeby w `git status`,
w zakładce Local Changes w IDE i w historii commitów para stary -> nowy była
widoczna jako przeniesienie (`R`), a nie jako usunięcie plus dodanie.

## Skrót

1. Najpierw sam move/rename z treścią 1:1 (tylko pakiet, importy, nazwa typu).
2. Zmiany treści dopiero w drugim kroku.
3. `git add -- <ścieżki tej zmiany>` - wtedy git widzi pary, bo porównuje HEAD z indeksem.
4. Sprawdź `git diff --cached -M --name-status`. Para poniżej 50% to `D` + `A`:
   albo rozdziel kroki, albo zaakceptuj `D` + `A` dla pliku faktycznie przepisanego.

## Twarde zasady gita

Ten skill korzysta z ogólnej zasady z `AGENTS.md`: nowy plik projektowy
trafia do indeksu od razu po utworzeniu, a stage'owanie nie jest
commitowaniem. W tym skillu dochodzi stage'owanie ścieżek przeniesienia:

- Dozwolone: `git add -- <ścieżki tej zmiany>` oraz `git restore --staged -- <ścieżki>`.
- Nadal zabronione: `git commit`, `git push`, `git reset`, `git stash`,
  `git clean`, `git checkout -- .`.
- Ścieżki wypisuj jawnie, pojedynczo. Nigdy `git add .`, `git add -A`,
  `git add -u` - w indeksie mogą być cudze zmiany z innej pracy.
- `git mv` nie daje przewagi (to `rm` + `add` + stage) i omija kartę
  Zatwierdź/Odrzuć, więc plik przenoś przez `copy_file` (bajt w bajt) albo
  `write_file` do nowej ścieżki, a stary usuń po zmianach.
- Plików binarnych (np. `.png`, `.jpg`, `.ttf`, `.otf`) nie odczytuj ani nie
  zapisuj przez `ReadAllText`/`WriteAllText`, konwersję tekstową lub edytor
  tekstu. Do przenoszenia używaj operacji zachowującej bajty. Przy skryptach
  rekurencyjnych sprawdzaj rozszerzenie każdego pliku jawnie; nie zakładaj, że
  `Get-ChildItem -LiteralPath <katalog> -Include *.kt` odfiltruje wszystkie
  inne pliki.
- `git add` zmienia indeks, nie tworzy commita i nie jest objęty kartą
  Zatwierdź/Odrzuć. Po stage'owaniu powiedz użytkownikowi, że zmienił się
  indeks, i jak cofnąć stage (`git restore --staged -- <ścieżki>`).

## Dlaczego samo przeniesienie nie wystarcza

Git nie zapisuje w obiekcie informacji o przeniesieniu - nie ma metadanych
"rename". Wpis `R` w `git status` i w IDE to wynik heurystyki podobieństwa
treści, liczony przy porównaniu **HEAD z indeksem** (`git diff --cached -M`).

Konsekwencje:

- Nowy plik nieśledzony (`??`) nie ma z czym się porównać - status pokazuje
  `D` na starej ścieżce i plik nieśledzony na nowej, nawet gdy treść jest
  identyczna.
- Próg domyślny to 50% (`-M` = `-M50%`). Nie da się go ustawić w `git config`;
  `-M<n>` jest opcją polecenia `diff`/`log`. Klienty IDE pytają gita o diff
  indeksu, więc stage'owanie jest jedynym sposobem, żeby zobaczyć `R`.
- Historia nie ginie od samego przeniesienia. Traci czytelność wtedy, gdy
  przeniesienie i przepisanie treści trafiają w jeden krok: podobieństwo spada
  poniżej progu i `git log --follow` przestaje prowadzić przez zmianę ścieżki.

## Procedura

### 1. Inwentaryzacja par

Ustal tabelę stary -> nowy dla każdego pliku w zakresie. Pomocniczo:

```sh
git ls-files --others --exclude-standard   # nowe, jeszcze nieśledzone
git ls-files --deleted                     # usunięte z dysku, nadal w indeksie
```

### 2. Przenieś i zmień tylko to, co konieczne

W tym kroku zmieniaj wyłącznie pakiet, importy, nazwę typu i odwołania do niej.
Żadnej zmiany logiki, żadnych porządków "przy okazji". Im wierniejsza treść, tym
wyższe podobieństwo i pewniejsze `R`.

Dla plików tekstowych i binarnych zachowaj zawartość bajt w bajt na etapie
samego przeniesienia. Jeśli wykonujesz skrypt masowy, ogranicz jego zakres
jawnym sprawdzeniem ścieżki lub rozszerzenia w ciele pętli; nie przepuszczaj
zasobów binarnych przez dekodowanie i ponowne kodowanie tekstu.

Zmiana nazwy typu w pliku, który zostaje na miejscu, nie tworzy pary do
wykrywania - git widzi tylko ścieżki, więc taka zmiana nie wymaga niczego poza
zwykłym `M`.

### Pliki binarne i kontrola bajtów

Git nie potrafi wiarygodnie wyliczyć podobieństwa zawartości binarnej tak jak
dla tekstu. Nawet mała konwersja lub uszkodzenie obrazu może sprawić, że ikona
albo font pokaże się jako `D` + `A`, mimo identycznej nazwy. Jeśli zawartość ma
pozostać bez zmian, przed stage'owaniem porównaj skrót obiektu źródłowego ze
skrótem przeniesionego pliku:

```sh
git rev-parse HEAD:<stara-ścieżka>
git hash-object <nowa-ścieżka>
```

Skróty muszą być identyczne dla przeniesienia bez zmian. Gdy się różnią,
sprawdź, czy zmiana była zamierzona. Jeśli nie, odtwórz oryginalne bajty z kopii
lub z `HEAD` - nie obniżaj progu rename i nie akceptuj `D` + `A` jako obejścia.
Jeśli zmiana zawartości jest zamierzona, najpierw stage'uj przeniesienie z
oryginalną zawartością, a dopiero potem wprowadzaj zmianę, aby przeniesienie
pozostało osobnym `R` w indeksie, a modyfikacja widoczna była oddzielnie.

### 3. Zmierz podobieństwo przed dotknięciem indeksu

Podgląd na tymczasowym indeksie - prawdziwy indeks zostaje nietknięty:

```sh
IDX=$(mktemp -u /tmp/idx.XXXXXX)
GIT_INDEX_FILE=$IDX git read-tree HEAD &&
GIT_INDEX_FILE=$IDX git add -A &&
GIT_INDEX_FILE=$IDX git diff --cached -M --name-status HEAD
rm -f $IDX
```

Powtórz z `-M1%`, gdy chcesz zobaczyć faktyczne wartości podobieństwa dla par,
które nie przeszły progu 50%. `R052` w wyniku oznacza 52% podobieństwa.

### 4. Zinterpretuj wynik

| Sytuacja | Co zrobić |
|---|---|
| Para ma `R` przy progu domyślnym | gotowe, nic nie zmieniaj |
| Plik faktycznie przepisany (nowe API, inna odpowiedzialność) | zostaw `D` + `A` - to uczciwy obraz zmiany |
| Ten sam plik logicznie, ale treść zmieniona przy okazji przeniesienia | rozdziel: najpierw sam move z treścią 1:1, potem zmiana treści; zaproponuj użytkownikowi podział na dwa commity |
| Brak pary dla pliku, który powinien się sparować | sprawdź, czy nowy plik nie jest jeszcze nieśledzony albo czy nie zgubiłeś starej ścieżki |

Nie walcz z progiem przez `-M1%` jako ustawieniem docelowym: przy tak niskim
progu git łączy w pary pliki zupełnie niezwiązane (zaobserwowane `R001`
między usuniętym archiwalnym handlerem a plikiem domenowym innego typu).
`-M1%` służy tylko do diagnozy.

### 5. Zstage'uj jawnie i sprawdź, co weszło

```sh
git add -- <ścieżki tej zmiany>
git status --short
```

W statusie mogą być cudze wpisy, np. `AD` (plik jest w indeksie, ale usunięty
z dysku) albo `M` z innej pracy - nie ruszaj ich i nie cofaj. `git add` z
jawnymi ścieżkami ich nie obejmie. Ostrzeżenia `warning: LF will be replaced by
CRLF` są nieszkodliwe (konwersja końców linii w repo).

### 6. Zweryfikuj i pokaż wynik

```sh
git diff --cached -M --name-status HEAD | grep '^R'
```

W odpowiedzi podaj tabelę, np.:

| stary plik | nowy plik | podobieństwo | wynik |
|---|---|---|---|
| `ui/common/DropPosition.kt` | `domain/model/workout/tree/DropPosition.kt` | 52% | `R052` |
| `ui/workouts/tree/WorkoutTree.kt` | `domain/model/workout/tree/TreeNode.kt` | 35% | `D` + `A` |

### 7. Cofnięcie stage

```sh
git restore --staged -- <ścieżki>
```

Punktowo. Nie `git restore --staged .`, bo zdejmie też cudze zmiany z indeksu.

## Pułapki

- `AD` w `git status` to nie błąd tego zadania - plik był już wcześniej
  dodany do indeksu i usunięty z dysku. Zostaw.
- Heurystyka działa na treści, nie na nazwie: zmiana nazwy pliku bez zmiany
  treści daje `R100`. Zmiana nazwy pliku razem z przepisaniem typu da
  `D` + `A` i to jest poprawne.
- Klasy przeniesione do innego pakietu zmieniają importy w innych plikach -
  te pliki są zwykłymi `M` i nie wpływają na wykrywanie par. Pamiętaj o
  rejestracjach w DI i odwołaniach w testach.
- `git log --follow` i `git blame` korzystają z tej samej heurystyki co
  status. Rozdzielenie kroków (commit z samym move, potem commit ze zmianą
  treści) daje `--follow` ciągłość; zlanie obu w jeden commit ją gubi.
- Stage'owanie nie jest commitowaniem. Commit i jego treść pozostają po stronie
  użytkownika.

## Zapis w rejestrze

W journalu zmiany LEKKIEJ albo w `verification.md` zapisz listę par z wynikiem
(`R` z procentem albo `D` + `A` z uzasadnieniem) oraz to, czy indeks jest
zstage'owany. Nie kopiuj pełnych diffów.

## Klasyfikacja toru

Refaktoring przeniesienia bez zmiany zachowania zwykle jest LEKKI. Nie omijaj
klasyfikacji z `workflow-developera`: przeniesienie do nowego modułu, zmiana
publicznego API albo nazwy publicznego typu używanego poza repo to już zmiana
kontraktu, czyli tor PEŁNY.

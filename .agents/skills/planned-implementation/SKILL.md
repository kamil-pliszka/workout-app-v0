---
name: planned-implementation
description: >-
  Structured plan-review-implement-test-review workflow for non-trivial tasks
  in this repository. Use when implementing a new feature, significant refactor,
  multi-file change, database/schema change, or any task where the user asks to
  plan first in a Markdown file, review the plan before coding, avoid git
  commits, and run automated tests plus code review before manual verification.
---

# Planned Implementation

Proces realizacji nietrywialnych zadań z jawną bramką akceptacji planu przez
użytkownika, kontrolowaną pętlą testów i code review oraz bez modyfikacji historii git.

## Twarde zasady

- **Nie pisz kodu przed akceptacją planu** (chyba że użytkownik wprost zaznaczył, że plan jest już zatwierdzony).
- **Kontrola nad gitem po stronie użytkownika**: nigdy nie uruchamiaj `git commit`, `git push`, `git reset`, `git restore` bez `--staged`, `git checkout --`, `git stash` ani `git clean` - commit i jego treść zostają po stronie użytkownika. `git add -- <ścieżka>` jest dozwolone w dwóch przypadkach: nowy plik projektowy utworzony w ramach zadania (dodawaj go od razu do indeksu po utworzeniu) oraz przeniesienie lub zmiana nazwy pliku czy klasy (`git add -- <ścieżki>`, cofnięcie `git restore --staged -- <ścieżki>`) według skilla `przenoszenie-plikow-z-historia-git`, bo tylko porównanie HEAD z indeksem pokazuje parę jako `R`. Ścieżki podawaj jawnie, nigdy `git add .`, `git add -A` ani `git add -u`; nie stage'uj zmodyfikowanych istniejących plików ani plików spoza zakresu zmiany. `git add` nie jest objęty kartą Zatwierdź/Odrzuć, więc po stage'owaniu powiedz użytkownikowi, że zmienił się indeks, i podaj komendę cofnięcia. Pozostałe komendy gita tylko do odczytu (`git status`, `git diff`, `git log`, `git show`).
- **Trzymaj się zakresu planu**: nie rób niepowiązanych refaktoryzacji ani zmian „przy okazji".
- **Przestrzegaj [AGENTS.md](../../../AGENTS.md)**: konwencji KMP/Compose, `com.pl.myworkoutapp.core.Log`, przepuszczania `CancellationException`, zasobów EN+PL oraz architektury projektu.
- **Limit iteracji**: maksymalnie **3 pełne pętle** poprawki → testy → code review. Jeśli po 3. iteracji nadal są błędy lub blokery, zatrzymaj się i opisz użytkownikowi przyczynę oraz opcje rozwiązania.

## Przebieg krok po kroku

### Faza 1: Rozeznanie i plan (`.md`)

1. **Rozeznanie (tylko odczyt):**
   - Przeczytaj istotne pliki źródłowe, testy i ewentualne pokrewne dokumenty w `docs/`.
   - Sprawdź (read-only) `git status`, aby wiedzieć, czy w drzewie roboczym istnieją już niecommitowane zmiany użytkownika.
   - Zidentyfikuj, czy zadanie dotyka: Room/schematu/migracji, `expect`/`actual` (Android/iOS/JVM), `ExecutionReducer`, drzewa treningów (`WorkoutFlatteningMapper` / `WorkoutEntityTreeBuilder`), Koin lub stringów EN/PL.
2. **Wygeneruj plik planu** według szablonu [plan-template.md](./references/plan-template.md):
   - Ścieżka: `docs/plans/YYYY-MM-DD-<krotki-slug>.md` (jeśli użytkownik nie wskazał innej).
   - W planie odwołuj się do realnych, zweryfikowanych ścieżek plików i symboli — bez zgadywania.
   - Uwzględnij sekcję **Poza zakresem** oraz **Otwarte pytania / ryzyka** (z rekomendacją, gdy są decyzje projektowe).
3. **BRAMKA STOP — przegląd użytkownika:**
   - Przekaż użytkownikowi link do pliku planu, krótkie podsumowanie (2–4 zdania) i ewentualne pytania wymagające decyzji.
   - **Zakończ turę.** Nie przechodź do implementacji, dopóki użytkownik nie przejrzy pliku, nie wprowadzi ewentualnych zmian i nie da sygnału do startu.

### Faza 2: Implementacja (wyłącznie zmiany w plikach)

4. **Wczytaj aktualną wersję pliku planu** z dysku (użytkownik mógł go zmodyfikować między turami!). Jeśli w planie pojawiły się niejasności lub sprzeczności, dopytaj przed kodowaniem.
5. **Zaimplementuj zmiany** ściśle według zatwierdzonego planu:
   - Nie commituj zmian w git. Nowy plik projektowy (kod, test, zasób, dokumentacja) dodawaj od razu do indeksu (`git add -- <ścieżka>`); przy przeniesieniu lub zmianie nazwy pliku czy klasy stage'uj ścieżki tej zmiany według skilla `przenoszenie-plikow-z-historia-git`. Zmodyfikowanych istniejących plików nie stage'uj.
   - Nową logikę czystą (`domain/usecase`, `ExecutionReducer`, `ui/workouts/tree`, mappery) pokryj testami jednostkowymi w `composeApp/src/commonTest` z użyciem `kotlin.test`.
   - Pamiętaj o obu językach w `composeResources` (`values` i `values-pl`), jeśli dodajesz/zmieniasz teksty UI.

### Faza 3: Testy i kompilacja

6. **Uruchom walidację** odpowiednią dla zakresu zmian:
   - Testy wspólne: `./gradlew :composeApp:jvmTest`
   - Build Android: `./gradlew :androidApp:assembleDebug` (nie `:composeApp:assembleDebug`)
   - Jeśli zmieniałeś kod `commonMain` wpływający na `expect`/`actual` lub sygnatury współdzielone, zaznacz w raporcie, że iOS wymaga weryfikacji na macOS (jeśli hostem jest Windows).
7. **Jeśli build lub testy nie przejdą:**
   - Przeanalizuj błędy, popraw implementację (nie wyłączaj i nie osłabiaj testów) i uruchom walidację ponownie.
   - Zwiększ licznik iteracji (patrz limit: max 3 pełne pętle naprawcze).

### Faza 4: Code review

8. **Wykonaj krytyczne code review** na podstawie aktualnego `git status` i `git diff` oraz zatwierdzonego pliku planu:
   - Jeśli masz dostęp do subagenta badawczego (read-only), deleguj mu przegląd `git diff` względem planu i `AGENTS.md`, aby uniknąć uprzedzenia z własnej implementacji. W przeciwnym razie przeprowadź przegląd samodzielnie jako osobny, krytyczny krok.
   - Sprawdź checklistę:
     - **Zgodność z planem i zakresem**: czy wszystko z planu zostało zrobione i nie ma zbędnych zmian poza zakresem?
     - **Poprawność i przypadki brzegowe**: null-safety, obsługa błędów, race conditions, stany puste/błędów, przepuszczanie `CancellationException`.
     - **Konwencje projektu**: MVI (`StateFlow`, `onAction`, `Channel`), `ExecutionReducer`, spójność drzewa z Room/mapperami, Koin (`factoryOf`/`viewModelOf`), `Log` zamiast `println`, `UiText` + EN/PL.
     - **Platformy i dane**: czy zmiana nie łamie JVM/iOS/Android; przy zmianach Room — migracja i schemat.
     - **Jakość testów**: czy testy faktycznie weryfikują zachowanie i edge-case'y (a nie tylko „czy nie rzuca wyjątku").
     - **Bezpieczeństwo i czystość**: brak tymczasowych hacków, martwego kodu, sekretów, nadmiarowych zależności (np. HTTP/API).
9. **Sklasyfikuj uwagi z review:**
   - **Bloker / Wymagane** (błąd logiczny, regresja, złamana zasada z `AGENTS.md`, brak realizacji punktu planu, brak istotnego testu) → **wróć do Fazy 2 (krok 5)**, popraw implementację, ponownie uruchom **Fazę 3 (testy + build)** i **Fazę 4 (ponowne review)**.
   - **Sugestia / Nice-to-have** (drobne stylistyczne lub opcjonalne ulepszenia) → **nie wprowadzaj ich na siłę**; wypisz je w podsumowaniu dla użytkownika.

### Faza 5: Przekazanie do ręcznej weryfikacji i commita

10. Gdy build/testy są zielone i nie ma blokerów z review, **zatrzymaj się** i przedstaw użytkownikowi zwięzły raport:
    - Co zostało zaimplementowane (lista kluczowych zmienionych plików).
    - Wyniki testów i buildu (dokładne uruchomione komendy i status) oraz ewentualne ograniczenia hosta (np. brak weryfikacji iOS na Windows).
    - Krótki wynik code review (brak blokerów + ewentualne sugestie nice-to-have).
    - **Checklista testów manualnych** (konkretne kroki do sprawdzenia po uruchomieniu aplikacji).
    - Przypomnienie, że **nie wykonano żadnego commita**, a w indeksie znalazły się wyłącznie nowe pliki projektowe oraz ścieżki przeniesienia lub zmiany nazwy (zgodnie z `Twardymi zasadami`) - użytkownik ręcznie uruchamia aplikację, weryfikuje zmiany i decyduje o commicie (oraz czy zostawić/usunąć plik planu `docs/plans/...md`).

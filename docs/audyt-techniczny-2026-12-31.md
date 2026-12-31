# Audyt techniczny MyWorkoutApplication

**Data:** 2026-12-31  
**Zakres:** `:composeApp`, `:core`, `:domain`, `:data`, `:presentation`, `:androidApp`, `iosApp`  
**Ograniczenie:** audyt pierwotny nie wprowadzał zmian w kodzie ani w istniejących oznaczeniach `TODO()`; poniższe znaczniki pokazują bieżący status realizacji.

## 1. Podsumowanie audytu

Projekt ma zasadniczo spójny podział na moduły, a testowane reguły domenowe mają dobre pokrycie. Audyt pierwotnie wykazał **3 problemy P1 i 5 P2** oraz **7 niezaimplementowanych wywołań `TODO(…)`**. Najpilniejsze obszary obejmują ryzyko utraty danych przy migracji Room, brak deklaracji dostępu do biblioteki zdjęć w iOS oraz niedokończone akcje aplikacji.

**Priorytety w chwili audytu:** P0 — 0, P1 — 6, P2 — 6, P3 — 3 (problemy techniczne oraz pozycje `TODO()`).

**Bieżący status:** ✅ rozwiązane — TECH-002, TECH-004, TECH-005, TECH-006, TECH-007, TECH-008 i TODO-001. ❌ nierozwiązane lub częściowe — pozostałe 2 problemy techniczne oraz 6 pozycji `TODO()`.

**Legenda:** ✅ — rozwiązane; ❌ — nierozwiązane. Częściowo wykonane zadania nadal oznaczam jako ❌.

**Weryfikacja:** build Android/JVM zakończył się sukcesem; `:domain:jvmTest` — 61/61, `:presentation:jvmTest` — 25/25. `:data:jvmTest` zakończył się bez błędu, ale moduł nie ma testów. Build iOS nie był uruchamiany: wymaga macOS/Xcode.

## 2. Problemy techniczne

### ❌ TECH-001 — P1, persystencja: destrukcyjny fallback migracji Room

- **Lokalizacja:** [`Modules.kt`](../composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/di/Modules.kt#L79-L84), [`WorkoutDatabase.kt`](../data/src/commonMain/kotlin/com/pl/myworkoutapp/data/database/WorkoutDatabase.kt).
- **Problem i przyczyna:** baza ma wersję 1 i jest budowana z `fallbackToDestructiveMigration(true)`. Przy przyszłej zmianie schematu bez pasującej migracji Room usunie bazę i utworzy ją ponownie.
- **Konsekwencje:** utrata lokalnych treningów oraz historii podczas aktualizacji aplikacji.
- **Rekomendacja:** przed zwiększeniem wersji wdrożyć migrację zachowującą dane i zweryfikować ją na zapisanym schemacie.
- **Zależności:** zależy od planowanej ewolucji schematu.

### ✅ TECH-002 — P1, iOS/UI: brak klucza prywatności dla biblioteki zdjęć

- **Lokalizacja:** [`rememberImagePicker.ios.kt`](../presentation/src/iosMain/kotlin/com/pl/myworkoutapp/ui/common/rememberImagePicker.ios.kt#L20-L43), [`Info.plist`](../iosApp/iosApp/Info.plist#L7-L9).
- **Problem i przyczyna:** picker używa `UIImagePickerControllerSourceTypePhotoLibrary`, a `Info.plist` deklaruje tylko `NSCameraUsageDescription`; brakuje `NSPhotoLibraryUsageDescription`.
- **Konsekwencje:** próba otwarcia biblioteki zdjęć na iOS może zakończyć aplikację.
- **Rekomendacja:** dodać właściwy opis użycia biblioteki do plist używanego przez target iOS.
- **Zależności:** niezależne od pozostałych zmian.
- **Stan:** ✅ rozwiązane — dodano `NSPhotoLibraryUsageDescription` do `iosApp/iosApp/Info.plist` z opisem użycia biblioteki podczas wyboru zdjęcia ćwiczenia. XML plist został zweryfikowany; build iOS wymaga macOS/Xcode.

### ❌ TECH-003 — P1, logika aplikacji/UI: przycisk rozpoczęcia planu jest bezczynny

- **Status:** ❌ częściowo wykonane — akcja `OnStartPlan` przekazuje teraz `planId` i `dayIndex` do handlera, ale rozpoczęcie planu nadal nie jest obsłużone.
- **Lokalizacja:** [`PlansScreen.kt`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/plans/PlansScreen.kt#L39-L46), [`PlansViewModel.kt`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/plans/PlansViewModel.kt#L28-L37).
- **Problem i przyczyna:** kliknięcie dnia przekazuje `planId` i `dayIndex`, ale `onAction` nie realizuje rozpoczęcia planu.
- **Konsekwencje:** użytkownik nie może rozpocząć planu.
- **Pozostało:** obsłużyć akcję rozpoczęcia planu, w tym nawigację i przygotowanie treningu.
- **Zależności:** wymaga uzgodnienia przepływu nawigacji i identyfikacji dnia planu.

### ✅ TECH-004 — P2, przepływ danych: metryki treningów nie reagują na zmianę wagi

- **Lokalizacja:** [`WorkoutsViewModel.kt`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/workouts/WorkoutsViewModel.kt#L31-L38), [`GetMainWorkoutsUseCase.kt`](../domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/usecase/GetMainWorkoutsUseCase.kt#L19-L42).
- **Problem i przyczyna:** ViewModel pobiera `weightFlow.first()` raz, po czym przekazuje stałą wagę do obserwacji treningów.
- **Konsekwencje:** zmiana profilu nie przeliczy kalorii, dopóki ViewModel nie zostanie ponownie utworzony.
- **Rekomendacja:** uwzględnić `weightFlow` w przepływie, który wylicza metryki.
- **Zależności:** zmiana przepływu w `WorkoutsViewModel`/use case.
- **Stan:** ✅ rozwiązane — `GetMainWorkoutsUseCase.execute(...)` przyjmuje teraz `weightFlow` i łączy go z obserwacją treningów; `WorkoutsViewModel` przekazuje ciągły przepływ bez jednorazowego `first()`. Dodano test domenowy zmiany wagi i ponownego przeliczenia kalorii.

### ✅ TECH-005 — P2, logika: parametry przerw z modelu ustawień nie sterują wykonaniem

- **Lokalizacja:** [`Settings.kt`](../domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/model/user/Settings.kt#L5-L14), [`ExecutionPlanBuilder.kt`](../domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution/ExecutionPlanBuilder.kt#L144-L173), [`WorkoutExecutionRuntimeFactory.kt`](../domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution/WorkoutExecutionRuntimeFactory.kt#L22-L34).
- **Problem i przyczyna:** model definiuje `exerciseRest = 30` i `circuitRest = 60`, ale builder zawsze wstawia przerwę 30 s; licznik wejściowy jest osobno zaszyty jako 5/10 s.
- **Konsekwencje:** `circuitRest` nie jest respektowane, a ustawienia nie wpływają na runtime.
- **Rekomendacja:** przekazać ustawienia do budowania planu/runtime albo usunąć nieużywane opcje, jeśli nie są wspierane.
- **Zależności:** wymaga ustalenia, skąd runtime ma pobierać ustawienia.
- **Stan:** ✅ rozwiązane — `AppSettingRepository` i DataStore zapisują oba czasy, ustawienia są edytowalne w ekranie ustawień, a `WorkoutExecutionViewModel` przekazuje je do budowy runtime. Builder rozróżnia przerwy między ćwiczeniami i granice obwodów/rund; Tabata i EMOM zachowują własne interwały. Dodano testy niestandardowych przerw i walidacji pól.

### ✅ TECH-006 — P2, logika wykonania: postęp może cofać się w pętli AMRAP

- **Lokalizacja:** [`WorkoutExecutionRuntime.kt`](../domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution/WorkoutExecutionRuntime.kt#L35-L51), [`ExecutionPlanBuilder.kt`](../domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution/ExecutionPlanBuilder.kt).
- **Problem i przyczyna:** `calculateProgress()` liczy ćwiczenia wyłącznie przed bieżącym indeksem w pojedynczym planie. AMRAP zapętla te same kroki, więc przy kolejnym obiegu indeks wraca do początku, a wskaźnik postępu spada.
- **Konsekwencje:** postęp widoczny w UI i zapisywany przy zmianach sesji nie odzwierciedla przebiegu pętli.
- **Rekomendacja:** zdefiniować postęp dla pętli czasowej i testować kolejne obiegi oraz wyjście z pętli.
- **Zależności:** wymaga ustalenia semantyki postępu dla AMRAP.
- **Stan:** ✅ rozwiązane — `WorkoutExecutionRuntime` przechowuje monotoniczny postęp, a `ExecutionStateMachine` aktualizuje go przy zakończeniu ćwiczenia, także przy powrocie na początek AMRAP. Postęp sesji jest inicjalizowany przy wznowieniu z `WorkoutSession.progress`. Dodano test regresyjny restartu rundy AMRAP; `:domain:jvmTest` zakończył się sukcesem.

### ✅ TECH-007 — P2, dane/obsługa błędów: stary obraz ćwiczenia jest usuwany przed zapisem rekordu

- **Lokalizacja:** [`ExerciseEditorViewModel.kt`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorViewModel.kt#L291-L314), helper `persistExerciseImageUpdate(...)` w tym samym pliku.
- **Problem i przyczyna (przed poprawką):** przy podmianie zdjęcia nowy plik był kopiowany, stary usuwany, a dopiero potem aktualizowany rekord Room.
- **Konsekwencje:** błąd zapisu rekordu mógł pozostawić bazę ze ścieżką do usuniętego pliku, a nowy plik jako osierocony.
- **Rekomendacja:** najpierw zapisać nową ścieżkę, a poprzedni plik usuwać po udanym zapisie; sprzątać nowy plik przy niepowodzeniu.
- **Zależności:** dotyczy kolejności operacji na `StorageSupport` i repozytorium.
- **Stan:** ✅ rozwiązane — rekord jest zapisywany przed usunięciem poprzedniego obrazu; w razie błędu zapisu nowy plik jest sprzątany. Dodano testy regresyjne dla podmiany i usuwania obrazu.

### ✅ TECH-008 — P2, UI/lokalizacja: ekran wykonania prezentuje teksty zastępcze i nieprzetłumaczone

- **Lokalizacja:** [`ExecutionUiMapper.kt`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/ExecutionUiMapper.kt#L47-L105), [`FinishedView.kt`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/components/FinishedView.kt#L17-L39), zasoby [`strings.xml`](../presentation/src/commonMain/composeResources/values/strings.xml) i [`strings.xml` PL](../presentation/src/commonMain/composeResources/values-pl/strings.xml).
- **Problem i przyczyna:** ekran końcowy wyświetlał m.in. `XXX` zamiast rzeczywistej liczby kalorii, a teksty były bezpośrednimi polskimi stringami opakowanymi jako dynamiczne, więc nie podążały za wybranym językiem.
- **Konsekwencje:** użytkownik dostawał nieprawdziwą lub nieodpowiednią treść niezależnie od języka.
- **Rekomendacja:** mapować teksty przez zasoby EN/PL, a wartości liczbowe pobierać ze stanu sesji.
- **Zależności:** wymaga powiązania danych końcowych sesji z modelem UI.
- **Stan:** ✅ rozwiązane — `ExecutionUiMapper` mapuje stany wykonania przez zasoby EN/PL, `FinishedView` renderuje komunikat kalorii z zasobu parametryzowanego, a `WorkoutSession.toFinishedUiState()` przekazuje `calories.roundToInt()`. Regresję pokrywa [`ExecutionUiMapperTest.kt`](../presentation/src/commonTest/kotlin/com/pl/myworkoutapp/ui/execution/ExecutionUiMapperTest.kt).

## 3. Niezaimplementowane funkcjonalności — `TODO()`

Audyt pierwotnie ujął **7 wywołań `TODO(…)`**; po rozwiązaniu TODO-001 w kodzie pozostaje 6 niezaimplementowanych ścieżek. Rekomendacje nie obejmują łapania ani ukrywania rzucanych przez nie wyjątków.

### ✅ TODO-001 — P1

- **Lokalizacja:** [`SettingsViewModel.kt`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/settings/SettingsViewModel.kt), `SettingsViewModel.processDeleteAllData`.
- **Funkcjonalność:** usunięcie wszystkich danych aplikacji.
- **Warunek dotarcia:** użytkownik wybiera w ustawieniach „usuń wszystkie dane” i potwierdza ([`SettingsScreen.kt`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/settings/SettingsScreen.kt#L170-L190)).
- **Wpływ:** rozwiązany — akcja czyści dane Room i DataStore, usuwa zdjęcie profilu oraz tymczasowe pliki obrazów, a wynik przekazuje przez `MessageCoordinator`.
- **Stan:** ✅ rozwiązane. Dodano `WorkoutRepository.clearAllData()` z bezpieczną kolejnością usuwania tabel, obsługę błędu i `CancellationException`, komunikat sukcesu EN/PL oraz testy DAO i ViewModelu.

### ❌ TODO-002 — P1

- **Lokalizacja:** [`ExerciseEditorViewModel.kt:224`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorViewModel.kt#L224), akcja `ExerciseEditorAction.RemoveImage`.
- **Funkcjonalność:** usunięcie obrazu ze stanu edytora.
- **Warunek dotarcia:** ćwiczenie ma `imagePath != null`, a użytkownik klika ikonę kosza ([`ExerciseEditorScreen.kt`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorScreen.kt#L225-L245)).
- **Wpływ:** wyjątek podczas normalnej interakcji; nie można usunąć zdjęcia.
- **Rekomendacja:** zaimplementować przejście stanu zgodne z istniejącą logiką zapisu/usuwania plików.

### ❌ TODO-003 — P1

- **Lokalizacja:** [`WorkoutViewReducer.kt:157`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/workouts/details/WorkoutViewReducer.kt#L157), `WorkoutViewReducer.reduce`, akcja `TuneRequest`.
- **Funkcjonalność:** przepływ „Tune”.
- **Warunek dotarcia:** użytkownik wybiera akcję Tune w nagłówku szczegółów treningu; callback jest przekazywany przez [`WorkoutWithExercisesComponent.kt`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/workouts/components/WorkoutWithExercisesComponent.kt#L54-L68).
- **Wpływ:** wyjątek po wybraniu akcji.
- **Rekomendacja:** wdrożyć przepływ i dodać test akcji.

### ❌ TODO-004 — P2

- **Lokalizacja:** [`WorkoutRepositoryImpl.kt:76`](../data/src/commonMain/kotlin/com/pl/myworkoutapp/data/repository/WorkoutRepositoryImpl.kt#L72-L77), `getHistory()`.
- **Funkcjonalność:** pobieranie historii z persystencji.
- **Warunek dotarcia:** bezpośrednie wywołanie repozytorium; obecnie nie znaleziono produkcyjnego call site.
- **Wpływ:** historia nie jest dostępna dla przyszłego raportowania; bezpośrednie wywołanie rzuci wyjątek.
- **Rekomendacja:** po określeniu zakresu raportów zaimplementować query DAO i mapowanie.

### ❌ TODO-005 — P3

- **Lokalizacja:** [`WorkoutRepositoryImpl.kt:53`](../data/src/commonMain/kotlin/com/pl/myworkoutapp/data/repository/WorkoutRepositoryImpl.kt#L50-L55), `savePlan(TrainingPlan)`.
- **Funkcjonalność:** zapis planu.
- **Warunek dotarcia:** bezpośrednie wywołanie metody; obecnie plany są wbudowane i nie znaleziono call site.
- **Wpływ:** brak bieżącej awarii w UI; caller otrzyma wyjątek.
- **Rekomendacja:** wdrożyć, jeśli aplikacja ma wspierać tworzenie lub edycję planów.

### ❌ TODO-006 — P3

- **Lokalizacja:** [`WorkoutRepositoryImpl.kt:31`](../data/src/commonMain/kotlin/com/pl/myworkoutapp/data/repository/WorkoutRepositoryImpl.kt#L28-L34), `observeExercises()`.
- **Funkcjonalność:** obserwowanie wszystkich ćwiczeń.
- **Warunek dotarcia:** bezpośrednie wywołanie; nie znaleziono aktywnego produkcyjnego call site. Odwołanie w `App.kt` jest zakomentowane.
- **Wpływ:** metoda kontraktu jest nieużywalna i rzuci wyjątek po wywołaniu.
- **Rekomendacja:** zaimplementować przepływ albo usunąć nieużywany kontrakt.

### ✅ TODO-007 — P3

- **Lokalizacja:** [`ExerciseEditorViewModel.kt:133`](../presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorViewModel.kt#L131-L134), akcja `ExerciseEditorAction.OnDeleteAction`.
- **Funkcjonalność:** usunięcie ćwiczenia.
- **Status:** zrealizowane. Dodano metodę `deleteCustomExercise` w `WorkoutRepository`, powiązaną obsługę akcji w `ExerciseEditorViewModel` z usuwaniem pliku obrazu z dysku i emitowaniem eventów `ShowMessage` oraz `Deleted`, okno potwierdzenia w `ExerciseEditorScreen` widoczne dla zapisanych własnych ćwiczeń, oraz zestaw unit testów.

## 4. Braki w testach

- **`:core` i `:data`:** ✅ dodano testy helpera kolekcji, mappera drzewa, ustawień DataStore, transakcji DAO i adaptera plików JVM. Migracje Room pozostają bez testów, bo projekt nie ma jeszcze migracji.
- **Use case’y domenowe:** ✅ dodano testy `SaveWorkoutUseCase`, `ValidateAndEstimateWorkoutUseCase` i `PrepareWorkoutExecutionUseCase`, w tym walidacji i wznowienia sesji. `GetMainWorkoutsUseCase` miał już test zmiany wagi, więc nie dublowano pokrycia.
- **ViewModele:** ✅ dodano testy `WorkoutDetailsViewModel`, `WorkoutExecutionViewModel`, `ExerciseEditorViewModel` i `SettingsViewModel`, obejmujące stan, eventy, błędy zależności i anulowanie.
- **Compose/UI:** ✅ trzy nowe testy instrumentacyjne weryfikują edycję ćwiczenia, potwierdzenie ustawień i start treningu wraz z semantyką kliknięć; wszystkie trzy przeszły na emulatorze Pixel 7a. Pełny `connectedDebugAndroidTest` nadal zgłasza istniejący błąd `ExampleInstrumentedTest.useAppContext`: test oczekuje pakietu `com.pl.myworkoutapp.test`, a aplikacja ma pakiet `com.pl.myworkoutapp.androidapp`. Nie zmieniano tego niezwiązanego testu.
- **Implementacje platformowe:** ✅ dodano testy wybranych adapterów JVM w `:core` i `:data`. Androidowe i iOS-owe implementacje `expect/actual` nie mają dedykowanych testów zachowania; iOS nie można uruchomić na Windows.

## 5. Plan realizacji i status

### Naprawy istniejącego kodu

1. ❌ Zabezpieczyć dane Room przez ustalenie strategii migracji przed kolejną zmianą schematu.
2. ✅ Uzupełnić `NSPhotoLibraryUsageDescription` w konfiguracji iOS.
3. ❌ Podłączyć start planu i przekazać wybrany dzień do obsługi akcji.
4. ✅ Przeliczać metryki po zmianie wagi oraz przekazać ustawienia przerw do budowania planu.
5. ✅ Naprawić postęp pętli AMRAP; ✅ zastąpić teksty wykonania lokalizowanymi danymi sesji.
6. ✅ Zmienić kolejność obsługi plików zdjęć, aby błąd zapisu w Room nie usuwał obrazu nadal wskazywanego przez bazę.

### Implementacje `TODO(…)`

1. ✅ Obsłużyć usuwanie danych; ❌ pozostają ścieżki usuwania zdjęcia i akcja „Tune”; dodać testy każdej ścieżki.
2. ❌ Zdefiniować zakres historii i raportów, po czym wdrożyć `getHistory()` i powiązany widok.
3. ❌ Zdecydować, czy aplikacja obsługuje zapisywalne plany; jeśli tak, wdrożyć `savePlan()`.
4. ❌ Wdrożyć albo usunąć nieużywany kontrakt `observeExercises()`; akcję usuwania ćwiczenia realizować dopiero wraz z udostępnieniem jej w UI.

## 6. Obszary bez zastrzeżeń

- Kierunek zależności modułów jest zgodny z dokumentacją: `:domain` nie zależy od `:data` ani UI, a composition root agreguje warstwy.
- Wspólny kod platformowy korzysta z `expect/actual`; host iOS pozostaje cienką warstwą SwiftUI, a Koin jest inicjalizowany przy starcie hostów.
- Zapis i aktualizacja treningu oraz jego elementów są objęte transakcjami DAO; istniejące mapowanie drzewa ma testy round-trip i mutacji.
- Logika maszyny wykonania, plan buildera i silnika ma istniejące testy domenowe; testy JVM i build Android przechodzą. Trzy nowe testy Compose przechodzą, natomiast pełny zestaw instrumentacyjny ma istniejący błąd `ExampleInstrumentedTest.useAppContext` opisany w sekcji 4.
- Zbieranie stanu ekranów w nawigacji uwzględnia lifecycle, a kluczowe bloki `catch` w ścieżkach wykonania przepuszczają `CancellationException`.

## Weryfikacja i stan repozytorium

Uruchomiono zadania `:androidApp:assembleDebug`, `:composeApp:jvmJar`, `:domain:jvmTest`, `:presentation:jvmTest` i `:data:jvmTest` — zakończyły się sukcesem. Build iOS pominięto, ponieważ środowisko Windows nie zapewnia wymaganych narzędzi Xcode/macOS. Po poprawce TECH-007 ponownie uruchomiono `:presentation:jvmTest` — 30/30 testów zakończonych sukcesem. Po poprawce TECH-008 `:presentation:jvmTest` zakończył się wynikiem 31/31, a `:androidApp:assembleDebug` zakończył się sukcesem.

Audyt pierwotny nie zmieniał kodu ani istniejących oznaczeń `TODO()`. Zastany status repozytorium zawierał staged deletions `docs/clean-arch-audit.md` i `docs/technical-audit.md`; nie zostały zmienione. Raport zapisano pod nową nazwą, aby nie nadpisać usuniętego pliku.

Po uzupełnieniu testów `:core:jvmTest`, `:data:jvmTest`, `:domain:jvmTest` i `:presentation:jvmTest` zakończyły się sukcesem. Po poprawce TECH-006 `:domain:jvmTest` ponownie zakończył się sukcesem. `:androidApp:assembleDebug` oraz `:androidApp:compileDebugAndroidTestKotlin` również przeszły. `:androidApp:connectedDebugAndroidTest` uruchomił trzy nowe testy `WorkoutFlowsUiTest` (wszystkie przeszły), ale pełne zadanie zakończyło się niepowodzeniem przez wcześniej istniejący `ExampleInstrumentedTest.useAppContext`. Testów iOS nie uruchomiono na Windows.

Po realizacji TODO-001 `:data:jvmTest` i `:presentation:jvmTest` zakończyły się sukcesem, a `:androidApp:assembleDebug` również przeszedł. Testy obejmują czyszczenie tabel Room, preferencji, zdjęcia profilu, plików tymczasowych oraz obsługę błędu w `SettingsViewModel`.

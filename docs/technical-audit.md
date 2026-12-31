# Raport audytu technicznego — MyWorkoutApplication

Data weryfikacji: `2026-12-31`

Zakres: konfiguracja Gradle/KMP, warstwa danych (Room/DataStore/Storage), DI (Koin), silnik treningu, ViewModele, UI/Compose, zasoby i testy. Audyt zaktualizowano po refaktorze Clean Architecture.

Aktualny podział źródeł: `:composeApp` (composition root i hosty), `:core`, `:domain`, `:data`, `:presentation`, `:androidApp`. Ścieżki w punktach odnoszą się do aktualnego modułu.

> Dokument służy jako lista robocza do stopniowego usuwania problemów.

---

## Krytyczne (crashe, utrata danych, blokady platform)

- [x] **K1. Konfiguracja KSP Room KMP i generowanie `AppConfig`**
  - Pliki: `data/build.gradle.kts`, `composeApp/build.gradle.kts`
  - Weryfikacja: KSP jest skonfigurowane dla Androida, JVM, iOS Arm64 i iOS Simulator; `generateAppConfig` zależy od wszystkich zadań `KotlinCompilationTask`, a odczyt Git ma fallback przy błędzie/pustym wyniku.
  - Status: poprzednia luka dla targetów iOS i kompilacji Kotlin/Native jest usunięta.

- [ ] **K2. Destrukcyjna migracja bazy danych**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/di/Modules.kt` (L74–L78)
  - Problem: `.fallbackToDestructiveMigration(true)` usunie wszystkie dane użytkownika (treningi, ćwiczenia, historię sesji) przy każdej zmianie wersji bazy bez zdefiniowanej migracji.
  - Sugerowany kierunek: usunąć destrukcyjną migrację (przynajmniej poza trybem dev) i wprowadzić właściwe migracje Room oraz pilnować wyeksportowanych schematów w `data/schemas/`.

- [ ] **K3. Niezaimplementowane `TODO()` osiągalne z UI i warstwy repozytorium**
  - Pliki:
    - `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorViewModel.kt` (L127 `OnDeleteAction`, L218 `RemoveImage`)
    - `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/settings/SettingsViewModel.kt` (L155–L156 `processDeleteAllData()`)
    - `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/workouts/details/WorkoutViewReducer.kt` (L157 `TuneRequest`)
    - `data/src/commonMain/kotlin/com/pl/myworkoutapp/data/repository/WorkoutRepositoryImpl.kt` (L31 `observeExercises`, L53 `savePlan`, L76 `getHistory`)
  - Sugerowany kierunek: zaimplementować brakującą obsługę lub tymczasowo ukryć/wyłączyć niegotowe akcje w UI i usunąć osiągalne `TODO()`.

- [x] **K4. Crash przy ponownej zmianie zdjęcia profilowego na iOS**
  - Plik: `data/src/iosMain/kotlin/com/pl/myworkoutapp/data/IosStorageSupport.kt` (L82–L86)
  - Problem: `NSFileManager.copyItemAtPath(fromPath, finalPath, null)` zwraca `false`, gdy plik docelowy już istnieje. Dla stałej nazwy `PROFILE_PHOTO_FILENAME` druga zmiana awatara na iOS rzuci `IllegalStateException`.
  - Sugerowany kierunek: przed kopiowaniem usunąć istniejący plik docelowy (jeśli `fromPath != finalPath`) lub użyć atomowej podmiany (`replaceItemAtURL`), a także przekazać wskaźnik `NSError` do logowania przyczyny błędu.

- [x] **K5. Nieobsłużony `throw e` w `SettingsViewModel` oraz ryzykowne `substring(0, 3)`**
  - Plik: `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/settings/SettingsViewModel.kt` (L51, L174–L177, L226–L229)
  - Problem:
    - `setLanguage()` i `saveProfile()` robią `catch (e: Exception)` -> `e.printStackTrace()` -> `throw e` wewnątrz `viewModelScope.launch` (crash zamiast komunikatu błędu przez `MessageCoordinator`).
    - `versionHash.substring(0, 3)` rzuci `StringIndexOutOfBoundsException`, jeśli `AppBuildInfo.VERSION_HASH` ma mniej niż 3 znaki.
  - Sugerowany kierunek: przepuszczać `CancellationException`, pozostałe błędy logować przez `com.pl.myworkoutapp.core.Log` i przekazywać przez `MessageCoordinator` / event UI; zamienić `substring(0, 3)` na `take(3)`.

- [x] **K6. Błąd `startIndex` zamiast `safeStartIndex` w `ExecutionReducer`**
  - Plik: `domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution/ExecutionReducer.kt` (L180–L194)
  - Problem: `startWorkout()` oblicza `safeStartIndex`, ale do `createStateForStep(...)` przekazuje surowy `startIndex`. Gdy indeks z zapisanej sesji wyjdzie poza zakres planu (np. po edycji treningu), `currentExecutionStepOrNull()` zwróci `null`, a `requireNotNull` w `ExecutionUiMapper.kt` (obecnie L28) spowoduje crash.
  - Sugerowany kierunek: przekazać `safeStartIndex` do `createStateForStep(...)` oraz dodać test jednostkowy dla indeksu spoza zakresu.

---

## Wysokie (błędy logiki, korutyn i stanu)

- [x] **W1. Błędna walidacja `metersPerSecond` w `ExerciseEditorViewModel`**
  - Plik: `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorViewModel.kt` (L313–L318)
  - Problem: dla `QuantityType.DISTANCE` błędy przypisywane są do klucza `ExeEditorField.SECONDS_PER_REP` zamiast `ExeEditorField.METERS_PER_SECOND`, dodatkowo z literówką `"Invalid NetersPerSecond"`. Pole `metersPerSecond` w UI nie wyświetli błędu walidacji.

- [x] **W2. Połykanie `CancellationException` w `ExerciseEditorViewModel`**
  - Plik: `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorViewModel.kt` (L367, L403)
  - Problem: bloki `catch (e: Throwable)` (w `onSaveExercise`) i `catch (e: Exception)` (w `prepareFiles`) nie przepuszczają `CancellationException` (niezgodne z korutynami i `AGENTS.md`).

- [ ] **W3. Błędy i duplikacja logiki silnika treningu**
  - Pliki:
    - `domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution/ExecutionEventResolver.kt`
    - `domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution/ExecutionReducer.kt` i `ExecutionStateMachine.kt`
    - `domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution/ExecutionPlanBuilder.kt`, `WorkoutExecutionEngine.kt`
    - `domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/usecase/ExerciseCompletedUseCase.kt`
    - `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/WorkoutExecutionViewModel.kt`
  - Problemy:
    - Przy `Skip` z aktywnego ćwiczenia resolver emituje `ExerciseCompleted`; use case zapisuje pełną zaplanowaną ilość (`actualQuantityValue = quantity.value`), jakby ćwiczenie zostało wykonane.
    - Czas ćwiczenia jest liczony jako `endTime - startTime`, więc obejmuje pauzy i nie jest ograniczony od dołu do zera.
    - `Skip` na `EntryState` rozpoczyna trening bez `state.startStepIndex`, przez co wznowienie może cofnąć się do kroku `0`.
    - Zarówno `ExecutionReducer`, jak i używany przez silnik `ExecutionStateMachine` duplikują przejścia stanów i wywołują `Clock.System.now()` wewnątrz logiki przejść, co utrudnia deterministyczne testy i zwiększa ryzyko rozjazdu implementacji.
    - `ExecutionPlanBuilder` spłaszcza elementy `Circuit`, ale nie rozwija `Standard.rounds`, struktur `EMOM`/`AMRAP`/`Tabata` ani nie dodaje przerwy na granicy obwodu i kolejnego elementu nadrzędnego.
    - Kolektor zdarzeń persystencji działa w `viewModelScope`; zamknięcie ekranu anuluje scope, więc zdarzenia już wysłane do bufora mogą nie zostać zapisane w Room.

- [ ] **W4. Błędy i uproszczenia w `EstimateWorkoutMetricsUseCase`**
  - Plik: `domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/usecase/EstimateWorkoutMetricsUseCase.kt` (L60–L79, L96–L115)
  - Problemy:
    - Używa `exercise.quantityType` zamiast `item.quantity.type`.
    - Brak ochrony przed `metersPerSecond == 0.0` (dzielenie przez zero -> `Infinity`).
    - `CircuitStructure.EMOM` liczone jest identycznie jak `AMRAP`.
    - `CircuitStructure.Tabata` używa zahardkodowanego MET `10.0` również na czas przerwy (`restSec`).

- [x] **W5. Utrata nazwy obwodu (`Circuit.name`) przy mapowaniu drzewa do domeny**
  - Plik: `domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/model/workout/tree/WorkoutTreeDomainMapper.kt`
  - Problem: `CircuitNode` jest mapowany do `Circuit(..., name = null, ...)`, co kasuje nazwę obwodu przy zapisie.

- [x] **W6. Pominięte `birthYear` i brak walidacji profilu w `SettingsViewModel`**
  - Plik: `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/settings/SettingsViewModel.kt` (L70–L81, L210–L212)
  - Problem: `observeProfile()` nie mapuje `profile.birthYear` do UI state, a `saveProfile()` bez walidacji zamienia niepoprawny tekst w `weightKg`/`birthYear` na `null`, nadpisując poprzednie zapisane wartości w DataStore.

- [x] **W7. Brak resetu `workoutEditorActive` w `WorkoutDetailsViewModel.onCleared()` i brak `try/catch` w `commitEditorChanges()`**
  - Plik: `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/workouts/details/WorkoutDetailsViewModel.kt`
  - Problem: zamknięcie ekranu w trybie edycji gestem/przyciskiem wstecz nie wywoła `appStateHolder.setWorkoutEditorActive(false)` (ryzyko ukrytego bottom nav bar). `commitEditorChanges()` nie zabezpiecza wywołania `validateAndEstimateWorkoutUseCase.execute(...)`.

---

## Średnie (konfiguracja, bezpieczeństwo, współbieżność, architektura)

- [ ] **S1. Braki w konfiguracji Androida i obsłudze zdjęć**
  - Pliki:
    - `androidApp/build.gradle.kts` (L11–L26): brak `applicationId`, `targetSdk`, `versionCode`, `versionName` w `defaultConfig`; `isMinifyEnabled = false` w `release`.
    - `androidApp/src/main/res/xml/file_paths.xml` (L2–L5): `FileProvider` udostępnia całe katalogi `filesDir` i `cacheDir` (`path="."`) zamiast dedykowanych podkatalogów.
    - `presentation/src/androidMain/kotlin/com/pl/myworkoutapp/ui/common/CameraScreenContent.android.kt` (L17–L50): tymczasowe zdjęcia zapisywane w `filesDir` bez usuwania po anulowaniu; brak ochrony przed `ActivityNotFoundException`.

- [ ] **S2. Wielowątkowość i zarządzanie zasobami w `AndroidPlatformEffects`**
  - Pliki:
    - `presentation/src/androidMain/kotlin/com/pl/myworkoutapp/ui/effects/AndroidPlatformEffects.kt` (L17–L68)
    - `composeApp/src/androidMain/kotlin/com/pl/myworkoutapp/di/Modules.android.kt` (L22–L26)
    - `presentation/src/iosMain/kotlin/com/pl/myworkoutapp/ui/effects/IOSPlatformEffects.kt` (L30–L33)
  - Problemy:
    - `ttsReady` i `pendingTexts` (`mutableListOf`) bez synchronizacji i bez limitu rozmiaru kolejki.
    - `close()` (zamykające `TextToSpeech`) nie jest podpięte przez `onClose` w Koinie.
    - `playSound()` jest pustym stubem na Androidzie i iOS.

- [ ] **S3. Blokujące `delete()` na wątku wywołującego oraz zły `Log` w `StorageSupport`**
  - Pliki:
    - `data/src/androidMain/kotlin/com/pl/myworkoutapp/data/AndroidStorageSupport.kt` (L4, L58)
    - `data/src/jvmMain/kotlin/com/pl/myworkoutapp/data/JvmStorageSupport.kt` (L55)
  - Problemy: `delete()` nie jest opakowane w `withContext(Dispatchers.IO)` (w przeciwieństwie do `IosStorageSupport` i pozostałych metod). `AndroidStorageSupport` importuje `android.util.Log` zamiast `com.pl.myworkoutapp.core.Log`.

- [ ] **S4. `replay = 1` w `MessageCoordinator`**
  - Plik: `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/common/MessageCoordinator.kt` (L16–L19)
  - Problem: `MutableSharedFlow(extraBufferCapacity = 10, replay = 1)` dla jednorazowych komunikatów może spowodować ponowne wyświetlenie ostatniego błędu/sukcesu po ponownej subskrypcji.

- [ ] **S5. Nieatomowy `dispatch` i nieidempotentny `stop()` w `WorkoutExecutionEngine`**
  - Plik: `domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution/WorkoutExecutionEngine.kt`
  - Problem: read-modify-write na `_state.value` nie jest atomowe; `stop()` bez sprawdzenia aktualnego stanu może wielokrotnie emitować `KeepScreenOn(false)`.

- [ ] **S6. Niespójności schematu Room i `DataStore`**
  - Pliki:
    - `data/src/commonMain/kotlin/com/pl/myworkoutapp/data/database/CustomWorkoutEntity.kt` (L14) (`planId: Long?`) vs `WorkoutSessionEntity.kt` (L16) (`planId: String?`).
    - `data/src/commonMain/kotlin/com/pl/myworkoutapp/data/database/PerformedExerciseEntity.kt` (L23): brak jawnej relacji lub udokumentowanej polityki retencji dla `customExerciseId`.
    - `data/src/commonMain/kotlin/com/pl/myworkoutapp/data/mappers/WorkoutEntityTreeBuilder.kt` (L19–L43): brak ochrony przed cyklem w `parentId` (`StackOverflowError`) i osieroconymi węzłami (`getValue`).
    - `data/src/commonMain/kotlin/com/pl/myworkoutapp/data/repository/AppSettingRepositoryImpl.kt` (L42): domyślna waga `100.0` kg zawyża szacowane kalorie; brak `.catch { ... }` na `dataStore.data` dla `IOException`.
    - `data/src/androidMain/kotlin/com/pl/myworkoutapp/data/database/DatabaseFactory.android.kt` i `data/src/jvmMain/kotlin/com/pl/myworkoutapp/data/database/DatabaseFactory.jvm.kt`: `DELETE_DB_ON_STARTUP` usuwa tylko główny plik bazy bez plików `-wal`/`-shm` (a na iOS usuwanie jest zakomentowane).

- [ ] **S7. Przypadki brzegowe w UI i `runBlocking` w `commonMain`**
  - Pliki:
    - `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/plans/PlansScreen.kt` (L28–L38): brak ochrony przed pustą listą `state.plans` i `currentPage` poza zakresem.
    - `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseInfoComponent.kt` (L174): publiczna funkcja `loadExerciseMarkdownForPreview()` używa `runBlocking(Dispatchers.IO)` w produkcyjnym `commonMain`.

---

## Niskie (jakość kodu, lokalizacja, testy, porządek)

- [ ] **N1. Zahardkodowane i nieprofesjonalne teksty zamiast `UiText` / `Res.string`**
  - Pliki:
    - `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/ExecutionUiMapper.kt` (L46–L86): hardcoded polskie stringi, literówki (`"Odpoczyszasz..."`, `"kaloriii"`), nieprofesjonalny placeholder w L80.
    - `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorViewModel.kt` (L295–L318): hardcoded angielskie komunikaty błędów walidacji.

- [ ] **N2. Niepełne tłumaczenia PL**
  - Pliki: `presentation/src/commonMain/composeResources/values/strings.xml` (224 unikalne klucze) vs `values-pl/strings.xml` (170 unikalnych kluczy).
  - Problem: brakuje **54 kluczy** w PL (m.in. nazw ćwiczeń i innych etykiet); w EN nadal znajduje się testowy klucz `test_string_2_param`.

- [ ] **N3. Użycie `println(...)` zamiast `com.pl.myworkoutapp.core.Log`**
  - W wielu plikach produkcyjnych po podziale modułów (m.in. `data/.../WorkoutDao.kt`, `data/.../WorkoutRepositoryImpl.kt`, `domain/.../WorkoutExecutionEngine.kt`, `presentation/.../ExerciseEditorViewModel.kt`, `presentation/.../Navigation.kt`, `data/.../IosStorageSupport.kt`, `presentation/.../AndroidPlatformEffects.kt`, `data/.../DatabaseFactory.*`).

- [ ] **N4. Martwy kod i skrypt narzędziowy w `jvmMain`**
  - Pliki:
    - `composeApp/src/jvmMain/kotlin/com/pl/myworkoutapp/createExeStructure.kt` (L8–L57): jednorazowy skrypt z zahardkodowaną ścieżką `C:\work\prj\szkolenia\...` i dodatkowym `fun main()` w pakiecie produkcyjnym desktopu; skrypt odwołuje się też do dawnej lokalizacji zasobów ćwiczeń.
    - `data/src/commonMain/kotlin/com/pl/myworkoutapp/data/mappers/WorkoutMappers.kt` (L123–L137): nieużywana funkcja `deserializeStructureNoCrash` z `!!`.
    - `androidApp/src/main/kotlin/com/pl/myworkoutapp/androidapp/MainActivity.kt`: nieużywane importy `Composable`, `Preview`.

- [ ] **N5. Ograniczone pokrycie testami w modułach KMP**
  - Po refaktorze jest 10 plików `*Test.kt`: 6 w `domain/src/commonTest` i 4 w `presentation/src/commonTest`; nie znaleziono `data/src/commonTest`.
  - Nadal brakuje testów dla m.in. `ExecutionEventResolver`, `ExecutionPlanBuilder`, `EstimateWorkoutMetricsUseCase`, `ExerciseCompletedUseCase`, `PrepareWorkoutExecutionUseCase` oraz mapperów i repozytoriów w `data`.

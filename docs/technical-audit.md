# Raport audytu technicznego — MyWorkoutApplication

Data analizy: `2026-12-28`  
Zakres: konfiguracja Gradle/KMP, warstwa danych (Room/DataStore/Storage), DI (Koin), silnik treningu, ViewModele, UI/Compose, zasoby i testy.

> Dokument służy jako lista robocza do stopniowego usuwania problemów.

---

## Krytyczne (crashe, utrata danych, blokady platform)

- [ ] **K1. Brak KSP dla targetów iOS w Room KMP oraz niepełna zależność `generateAppConfig`**
  - Plik: `composeApp/build.gradle.kts` (L112–L115, L193–L211)
  - Problem:
    - Skonfigurowano wyłącznie `kspAndroid` i `kspJvm` — brakuje `kspIosArm64` i `kspIosSimulatorArm64`, więc Room nie wygeneruje implementacji bazy dla iOS.
    - `tasks.withType<KotlinCompile>().configureEach { dependsOn(generateAppConfig) }` nie obejmuje zadań kompilacji Kotlin/Native dla iOS (czysty build iOS może nie mieć wygenerowanego `AppConfig.kt`).
    - `providers.exec { commandLine("git", ...) }` nie ma `ignoreExitValue = true` — przy braku `git` lub błędzie komendy konfiguracja Gradle zakończy się wyjątkiem zamiast użyć `orElse`.
  - Sugerowany kierunek: dodać `kspIosArm64` i `kspIosSimulatorArm64`, podpiąć `generateAppConfig` pod odpowiednie zadania kompilacji KMP oraz dodać `ignoreExitValue = true` + obsługę pustego/błędnego wyniku.

- [ ] **K2. Destrukcyjna migracja bazy danych**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/di/Modules.kt` (L74–L78)
  - Problem: `.fallbackToDestructiveMigration(true)` usunie wszystkie dane użytkownika (treningi, ćwiczenia, historię sesji) przy każdej zmianie wersji bazy bez zdefiniowanej migracji.
  - Sugerowany kierunek: usunąć destrukcyjną migrację (przynajmniej poza trybem dev) i wprowadzić właściwe migracje Room oraz pilnować schematów w `composeApp/schemas/`.

- [ ] **K3. Niezaimplementowane `TODO()` osiągalne z UI i warstwy repozytorium**
  - Pliki:
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorViewModel.kt` (L127 `OnDeleteAction`, L218 `RemoveImage`)
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/settings/SettingsViewModel.kt` (L155–L156 `processDeleteAllData()`)
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/workouts/details/WorkoutViewReducer.kt` (L157 `TuneRequest`)
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/data/repository/WorkoutRepositoryImpl.kt` (L31 `observeExercises`, L53 `savePlan`, L76 `getHistory`)
  - Sugerowany kierunek: zaimplementować brakującą obsługę lub tymczasowo ukryć/wyłączyć niegotowe akcje w UI i usunąć osiągalne `TODO()`.

- [ ] **K4. Crash przy ponownej zmianie zdjęcia profilowego na iOS**
  - Plik: `composeApp/src/iosMain/kotlin/com/pl/myworkoutapp/data/IosStorageSupport.kt` (L82–L86)
  - Problem: `NSFileManager.copyItemAtPath(fromPath, finalPath, null)` zwraca `false`, gdy plik docelowy już istnieje. Dla stałej nazwy `PROFILE_PHOTO_FILENAME` druga zmiana awatara na iOS rzuci `IllegalStateException`.
  - Sugerowany kierunek: przed kopiowaniem usunąć istniejący plik docelowy (jeśli `fromPath != finalPath`) lub użyć atomowej podmiany (`replaceItemAtURL`), a także przekazać wskaźnik `NSError` do logowania przyczyny błędu.

- [ ] **K5. Nieobsłużony `throw e` w `SettingsViewModel` oraz ryzykowne `substring(0, 3)`**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/settings/SettingsViewModel.kt` (L51, L174–L177, L226–L229)
  - Problem:
    - `setLanguage()` i `saveProfile()` robią `catch (e: Exception)` -> `e.printStackTrace()` -> `throw e` wewnątrz `viewModelScope.launch` (crash zamiast komunikatu błędu przez `MessageCoordinator`).
    - `versionHash.substring(0, 3)` rzuci `StringIndexOutOfBoundsException`, jeśli `AppConfig.VERSION_HASH` ma mniej niż 3 znaki.
  - Sugerowany kierunek: przepuszczać `CancellationException`, pozostałe błędy logować przez `com.pl.myworkoutapp.core.Log` i przekazywać przez `MessageCoordinator` / event UI; zamienić `substring(0, 3)` na `take(3)`.

- [ ] **K6. Błąd `startIndex` zamiast `safeStartIndex` w `ExecutionReducer`**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/engine/ExecutionReducer.kt` (L180–L194)
  - Problem: `startWorkout()` oblicza `safeStartIndex`, ale do `createStateForStep(...)` przekazuje surowy `startIndex`. Gdy indeks z zapisanej sesji wyjdzie poza zakres planu (np. po edycji treningu), `currentExecutionStepOrNull()` zwróci `null`, a `requireNotNull` w `ExecutionUiMapper.kt` (L58) spowoduje crash.
  - Sugerowany kierunek: przekazać `safeStartIndex` do `createStateForStep(...)` oraz dodać test jednostkowy dla indeksu spoza zakresu.

---

## Wysokie (błędy logiki, korutyn i stanu)

- [ ] **W1. Błędna walidacja `metersPerSecond` w `ExerciseEditorViewModel`**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorViewModel.kt` (L313–L318)
  - Problem: dla `QuantityType.DISTANCE` błędy przypisywane są do klucza `ExeEditorField.SECONDS_PER_REP` zamiast `ExeEditorField.METERS_PER_SECOND`, dodatkowo z literówką `"Invalid NetersPerSecond"`. Pole `metersPerSecond` w UI nie wyświetli błędu walidacji.

- [ ] **W2. Połykanie `CancellationException` w `ExerciseEditorViewModel`**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorViewModel.kt` (L367, L403)
  - Problem: bloki `catch (e: Throwable)` (w `onSaveExercise`) i `catch (e: Exception)` (w `prepareFiles`) nie przepuszczają `CancellationException` (niezgodne z korutynami i `AGENTS.md`).

- [ ] **W3. Błędy w logice silnika wykonywania treningu**
  - Pliki:
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/engine/ExecutionEventResolver.kt` (L18–L32)
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/domain/usecase/ExerciseCompletedUseCase.kt` (L23, L40)
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/engine/ExecutionReducer.kt` (L141, L249)
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/engine/ExecutionPlanBuilder.kt` (L64–L70)
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/WorkoutExecutionViewModel.kt` (L83–L90)
  - Problemy:
    - Przy akcji `ExecutionAction.Skip` emitowany jest event `ExerciseCompleted` i zapisywana pełna zaplanowana ilość (`actualQuantityValue = quantity.value`), jakby ćwiczenie zostało wykonane.
    - `ExerciseCompletedUseCase` liczy czas jako `endTime - startTime` (wliczając czas spędzony w `PausedState` i bez ochrony `coerceAtLeast(0.0)`).
    - `onSkip` na `EntryState` wywołuje `startWorkout(runtime)` bez `state.startStepIndex` (przy wznowieniu treningu `Skip` na ekranie intro cofa na krok `0`).
    - `ExecutionReducer` używa `Clock.System.now()` bezpośrednio w `createStateForStep` (narusza własny kontrakt czystego i deterministycznego reducera).
    - `ExecutionPlanBuilder` dla `Circuit` spłaszcza tylko `item.items` raz — ignoruje `Standard.rounds`, `EMOM`, `AMRAP`, `Tabata` oraz nie wstawia przerwy po ostatnim ćwiczeniu obwodu przed kolejnym elementem nadrzędnym.
    - `onCleared()` w `WorkoutExecutionViewModel` zatrzymuje engine, a `viewModelScope` jest anulowany — ostatnie zdarzenia zapisu w `persistenceHandler` mogą zostać przerwane przed zapisem do Room.

- [ ] **W4. Błędy i uproszczenia w `EstimateWorkoutMetricsUseCase`**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/domain/usecase/EstimateWorkoutMetricsUseCase.kt` (L60–L79, L96–L115)
  - Problemy:
    - Używa `exercise.quantityType` zamiast `item.quantity.type`.
    - Brak ochrony przed `metersPerSecond == 0.0` (dzielenie przez zero -> `Infinity`).
    - `CircuitStructure.EMOM` liczone jest identycznie jak `AMRAP`.
    - `CircuitStructure.Tabata` używa zahardkodowanego MET `10.0` również na czas przerwy (`restSec`).

- [ ] **W5. Utrata nazwy obwodu (`Circuit.name`) przy mapowaniu drzewa do domeny**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/workouts/tree/WorkoutTreeDomainMapper.kt` (L74)
  - Problem: `CircuitNode` jest mapowany do `Circuit(..., name = null, ...)`, co kasuje nazwę obwodu przy zapisie.

- [ ] **W6. Pominięte `birthYear` i brak walidacji profilu w `SettingsViewModel`**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/settings/SettingsViewModel.kt` (L70–L81, L210–L212)
  - Problem: `observeProfile()` nie mapuje `profile.birthYear` do UI state, a `saveProfile()` bez walidacji zamienia niepoprawny tekst w `weightKg`/`birthYear` na `null`, nadpisując poprzednie zapisane wartości w DataStore.

- [ ] **W7. Brak resetu `workoutEditorActive` w `WorkoutDetailsViewModel.onCleared()` i brak `try/catch` w `commitEditorChanges()`**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/workouts/details/WorkoutDetailsViewModel.kt`
  - Problem: zamknięcie ekranu w trybie edycji gestem/przyciskiem wstecz nie wywoła `appStateHolder.setWorkoutEditorActive(false)` (ryzyko ukrytego bottom nav bar). `commitEditorChanges()` nie zabezpiecza wywołania `validateAndEstimateWorkoutUseCase.execute(...)`.

---

## Średnie (konfiguracja, bezpieczeństwo, współbieżność, architektura)

- [ ] **S1. Braki w konfiguracji `androidApp` i `composeApp`**
  - Pliki:
    - `androidApp/build.gradle.kts` (L11–L26): brak `applicationId`, `targetSdk`, `versionCode`, `versionName` w `defaultConfig`; `isMinifyEnabled = false` w `release`.
    - `composeApp/build.gradle.kts` (L43): `libs.compose.uiTooling` zadeklarowane jako `implementation` w `androidMain`.
    - `androidApp/src/main/res/xml/file_paths.xml` (L2–L5): `FileProvider` udostępnia całe katalogi `filesDir` i `cacheDir` (`path="."`) zamiast dedykowanych podkatalogów.
    - `composeApp/src/androidMain/kotlin/com/pl/myworkoutapp/ui/common/CameraScreenContent.android.kt` (L17–L50): tymczasowe zdjęcia zapisywane w `filesDir` bez usuwania po anulowaniu; brak ochrony przed `ActivityNotFoundException`.

- [ ] **S2. Wielowątkowość i zarządzanie zasobami w `AndroidPlatformEffects`**
  - Pliki:
    - `composeApp/src/androidMain/kotlin/com/pl/myworkoutapp/ui/effects/AndroidPlatformEffects.kt` (L17–L68)
    - `composeApp/src/androidMain/kotlin/com/pl/myworkoutapp/di/Modules.android.kt` (L22–L26)
    - `composeApp/src/iosMain/kotlin/com/pl/myworkoutapp/ui/effects/IOSPlatformEffects.kt` (L30–L33)
  - Problemy:
    - `ttsReady` i `pendingTexts` (`mutableListOf`) bez synchronizacji i bez limitu rozmiaru kolejki.
    - `close()` (zamykające `TextToSpeech`) nie jest podpięte przez `onClose` w Koinie.
    - `activityProvider = { (androidContext() as? Activity) }` zawsze zwraca `null`.
    - `playSound()` jest pustym stubem na Androidzie i iOS.

- [ ] **S3. Blokujące `delete()` na wątku wywołującego oraz zły `Log` w `StorageSupport`**
  - Pliki:
    - `composeApp/src/androidMain/kotlin/com/pl/myworkoutapp/data/AndroidStorageSupport.kt` (L4, L58)
    - `composeApp/src/jvmMain/kotlin/com/pl/myworkoutapp/data/JvmStorageSupport.kt` (L55)
  - Problemy: `delete()` nie jest opakowane w `withContext(Dispatchers.IO)` (w przeciwieństwie do `IosStorageSupport` i pozostałych metod). `AndroidStorageSupport` importuje `android.util.Log` zamiast `com.pl.myworkoutapp.core.Log`.

- [ ] **S4. `replay = 1` w `MessageCoordinator`**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/common/MessageCoordinator.kt` (L16–L19)
  - Problem: `MutableSharedFlow(extraBufferCapacity = 10, replay = 1)` dla jednorazowych komunikatów może spowodować ponowne wyświetlenie ostatniego błędu/sukcesu po ponownej subskrypcji.

- [ ] **S5. Nieatomowy `dispatch` i nieidempotentny `stop()` w `WorkoutExecutionEngine`**
  - Plik: `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/engine/WorkoutExecutionEngine.kt` (L58–L70)
  - Problem: read-modify-write na `_state.value` nie jest atomowe; `stop()` bez sprawdzenia aktualnego stanu może wielokrotnie emitować `KeepScreenOn(false)`.

- [ ] **S6. Niespójności schematu Room i `DataStore`**
  - Pliki:
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/data/database/CustomWorkoutEntity.kt` (L14) (`planId: Long?`) vs `WorkoutSessionEntity.kt` (L16) (`planId: String?`).
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/data/database/PerformedExerciseEntity.kt` (L23): brak klucza obcego dla `customExerciseId`.
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/data/mappers/WorkoutEntityTreeBuilder.kt` (L19–L43): brak ochrony przed cyklem w `parentId` (`StackOverflowError`) i osieroconymi węzłami (`getValue`).
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/data/repository/AppSettingRepositoryImpl.kt` (L42): domyślna waga `100.0` kg zawyża szacowane kalorie; brak `.catch { ... }` na `dataStore.data` dla `IOException`.
    - `composeApp/src/androidMain/kotlin/com/pl/myworkoutapp/data/database/DatabaseFactory.android.kt` (L15–L19) i `composeApp/src/jvmMain/kotlin/com/pl/myworkoutapp/data/database/DatabaseFactory.jvm.kt` (L17–L22): `DELETE_DB_ON_STARTUP` usuwa tylko `workout.db` bez plików `-wal`/`-shm` (a na iOS jest zakomentowany).

- [ ] **S7. Przypadki brzegowe w UI i `runBlocking` w `commonMain`**
  - Pliki:
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/plans/PlansScreen.kt` (L28–L38): brak ochrony przed pustą listą `state.plans` i `currentPage` poza zakresem.
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseInfoComponent.kt` (L174): publiczna funkcja `loadExerciseMarkdownForPreview()` używa `runBlocking(Dispatchers.IO)` w produkcyjnym `commonMain`.

---

## Niskie (jakość kodu, lokalizacja, testy, porządek)

- [ ] **N1. Zahardkodowane i nieprofesjonalne teksty zamiast `UiText` / `Res.string`**
  - Pliki:
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/ExecutionUiMapper.kt` (L46–L86): hardcoded polskie stringi, literówki (`"Odpoczyszasz..."`, `"kaloriii"`), nieprofesjonalny placeholder w L80.
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/exercises/ExerciseEditorViewModel.kt` (L295–L318): hardcoded angielskie komunikaty błędów walidacji.

- [ ] **N2. Niepełne tłumaczenia PL**
  - Pliki: `composeApp/src/commonMain/composeResources/values/strings.xml` (222 klucze) vs `values-pl/strings.xml` (168 kluczy).
  - Problem: brakuje **54 kluczy** w PL (m.in. nazw treningów, formatowania czasu/kalorii, `qty_value_reps*`, ponad 20 nazw ćwiczeń). W EN znajduje się też testowy klucz `test_string_2_param`.

- [ ] **N3. Masowe użycie `println(...)` zamiast `com.pl.myworkoutapp.core.Log`**
  - Dotyczy ponad 20 plików produkcyjnych (m.in. `WorkoutDao`, `WorkoutRepositoryImpl`, `WorkoutExecutionEngine`, `ExecutionEffectHandler`, `ExerciseEditorViewModel`, `ExercisePickerViewModel`, `SettingsViewModel`, `Navigation`, `IosStorageSupport`, `AndroidPlatformEffects`, `KeepScreenOnEffect.android`, `DatabaseFactory.*`).

- [ ] **N4. Martwy kod i skrypt narzędziowy w `jvmMain`**
  - Pliki:
    - `composeApp/src/jvmMain/kotlin/com/pl/myworkoutapp/createExeStructure.kt` (L8–L57): jednorazowy skrypt z zahardkodowaną ścieżką `C:\work\prj\szkolenia\...` i dodatkowym `fun main()` w pakiecie produkcyjnym desktopu.
    - `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/data/mappers/WorkoutMappers.kt` (L123–L137): nieużywana funkcja `deserializeStructureNoCrash` z `!!`.
    - `androidApp/src/main/kotlin/com/pl/myworkoutapp/androidapp/MainActivity.kt`: nieużywane importy `Composable`, `Preview`.

- [ ] **N5. Niskie pokrycie testami w `composeApp/src/commonTest`**
  - Obecnie w `commonTest` jest 5 plików testowych (wszystkie w `ui/workouts`, w tym `WorkoutDropHandlerTest.kt` oznaczony jako dummy test).
  - Brakuje testów dla:
    - `ExecutionReducer`, `ExecutionEventResolver`, `ExecutionEffectResolver`, `ExecutionPlanBuilder`
    - `EstimateWorkoutMetricsUseCase`, `ValidateWorkoutUseCase`, `ExerciseCompletedUseCase`, `PrepareWorkoutExecutionUseCase`
    - `WorkoutMappers`, `SessionMappers`, `WorkoutEntityTreeBuilder`, `WorkoutFlatteningMapper`

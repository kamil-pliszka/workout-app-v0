# AGENTS.md — MyWorkoutApplication

## Przegląd i moduły
- Projekt Kotlin Multiplatform + Compose Multiplatform (Android, iOS, Desktop JVM).
- `:composeApp` (`androidKmpLibrary`): cała logika, domena, dane, UI, DI i zasoby.
- `:androidApp` (`android.application`): wyłącznie `WorkoutApplication`, `MainActivity`, manifest i ikony.
- `iosApp/`: cienki host SwiftUI dla statycznego frameworka `ComposeApp`.

## Komendy
- Android build: `./gradlew :androidApp:assembleDebug` (NIE `:composeApp:assembleDebug`).
- Desktop uruchomienie: `./gradlew :composeApp:run`.
- Testy wspólne: `./gradlew :composeApp:jvmTest` (lub odpowiednie zadanie testowe KMP dla hosta).

## Architektura i konwencje
- Warstwy w `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/`: `core`, `data`, `domain`, `di`, `ui`.
- UI: Compose Multiplatform + Material 3, zasoby w `commonMain/composeResources` (`values` i `values-pl`).
- Wzorzec prezentacji: UDF/MVI — `StateFlow<*UiState>`, `onAction(*Action)`, jednorazowe zdarzenia przez `Channel<*Event>` (`ObserveAsEvents`).
- Silnik treningu (`ui/execution/engine/`): nie przenosić logiki kroków/timera do `WorkoutExecutionViewModel` — cała logika przejść należy do czystego `ExecutionReducer`.
- Struktura treningów: w Room przechowywana płasko (`CustomWorkoutItemEntity` z `parentId`, `position`), w UI jako drzewo (`ui/workouts/tree/`). Zmiany w drzewie utrzymywać spójne z `WorkoutFlatteningMapper` i `WorkoutEntityTreeBuilder`.
- DI: Koin (`sharedModule` + `expect/actual platformModule`). Obiekty stanowe rejestrować przez `factoryOf` (np. `WorkoutExecutionEngine`), ViewModele przez `viewModelOf`.
- Zależności platformowe dodawać przez `expect`/`actual` lub interfejsy w `commonMain` bindowane w `platformModule` (Android / iOS / JVM).

## Przechowywanie danych i zasoby
- Baza danych: Room KMP + `BundledSQLiteDriver` (`WorkoutDatabase`, `schemas/`). Przy zmianie encji pamiętaj o migracji i schemacie oraz o kompilatorze KSP dla wszystkich wspieranych targetów.
- Ustawienia i profil: DataStore Preferences (`AppSettingRepositoryImpl`).
- Brak aktywnej warstwy HTTP/API — nie wprowadzać Ktor/Retrofit bez wyraźnego polecenia.

## Logowanie, błędy i język
- Używać `com.pl.myworkoutapp.core.Log`, nie dodawać nowych `println(...)`.
- W blokach `try/catch` w korutynach zawsze przepuszczać `CancellationException`.
- Komunikaty dla użytkownika modelować przez `UiText` i zasoby stringów (EN + PL), a błędy/sukcesy globalne przekazywać przez `MessageCoordinator`.

## Testy
- Nową logikę czystą (`domain/usecase`, `ExecutionReducer`, `ui/workouts/tree`, mappery) testować w `composeApp/src/commonTest` z użyciem `kotlin.test`.
- Ignorować pliki zrzutów `*.txt` i `modellisting.bat` w `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/`.
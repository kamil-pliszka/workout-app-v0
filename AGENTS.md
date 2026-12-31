# AGENTS.md — MyWorkoutApplication

## Przegląd i moduły
- Projekt Kotlin Multiplatform + Compose Multiplatform (Android, iOS, Desktop JVM).
- `:composeApp` (`androidKmpLibrary`): host KMP i composition root; zawiera `App()`, konfigurację platform, agregację Koin i framework `ComposeApp`.
- `:core`: neutralne helpery i abstrakcje współdzielone przez warstwy.
- `:domain`: modele, kontrakty, use case'y i logika domenowa.
- `:data`: implementacje kontraktów i adaptery persystencji.
- `:presentation`: Compose UI, ViewModele, nawigacja i zasoby UI.
- `:androidApp` (`android.application`): wyłącznie `WorkoutApplication`, `MainActivity`, manifest i ikony.
- `iosApp/`: cienki host SwiftUI dla statycznego frameworka `ComposeApp`.
- Szczegóły struktury, wzorców i testów są w `core/AGENTS.md`, `domain/AGENTS.md`, `data/AGENTS.md` i `presentation/AGENTS.md`; pliki modułowe uzupełniają, a nie zastępują reguły projektu.

## Komendy
- Android build: `./gradlew :androidApp:assembleDebug` (NIE `:composeApp:assembleDebug`).
- Desktop uruchomienie: `./gradlew :composeApp:run`.
- Testy wspólne: `./gradlew :domain:jvmTest :presentation:jvmTest`; dodaj `:data:jvmTest`, gdy pojawią się testy warstwy danych.
- Pełny build wszystkich targetów: `./gradlew build` (iOS wymaga macOS).

## Architektura i konwencje
- Kierunek zależności: `:domain` ← `:data`, `:presentation`; `:core` zawiera neutralne API; `:composeApp` łączy warstwy i platformy. Nie uzależniaj `:presentation` od `:data` ani `:domain` od UI/persystencji.
- `:composeApp` jest composition root (`sharedModule` + `expect/actual platformModule`); rejestruj obiekty stanowe przez `factoryOf`, ViewModele przez `viewModelOf`.
- Logika przejść treningu należy do `ExecutionStateMachine` w `:domain`; `WorkoutExecutionViewModel` odpowiada za integrację i prezentację, nie logikę kroków ani timera. Szczegóły opisują `domain/AGENTS.md` i `presentation/AGENTS.md`.
- Zmiany struktury treningu utrzymuj spójne między modelem domenowym, płaskim zapisem w Room i drzewem prezentacji; szczegóły mapowania opisują przewodniki `domain`, `data` i `presentation`.
- Zależności platformowe dodawaj przez `expect`/`actual` lub interfejsy w `commonMain` bindowane w `platformModule` (Android / iOS / JVM).
- Nowy plik projektowy (kod, test, zasób, dokumentację) dodawaj jawnie do indeksu przez `git add -- <ścieżka>`. Nigdy nie commituj samodzielnie. Nie stage'uj zmodyfikowanych istniejących plików ani plików spoza zakresu; nie używaj `git add .`, `git add -A` ani `git add -u`. Po stage'owaniu podaj sposób cofnięcia: `git restore --staged -- <ścieżki>`.
- Przenoszenie pliku lub klasy do innego pakietu oraz zmiana nazwy pliku lub klasy: stosuj skill `przenoszenie-plikow-z-historia-git`. W takim refaktorze stage'uj wyłącznie ścieżki tej zmiany, aby Git wykazał rename; cofnięcie: `git restore --staged -- <ścieżki>`. Nie obejmuje to commita ani plików spoza zakresu.

## Przechowywanie danych i zasoby
- Room KMP używa `BundledSQLiteDriver`; przy zmianie encji aktualizuj schemat, migracje i konfigurację KSP dla wspieranych targetów. Szczegóły persystencji są w `data/AGENTS.md`.
- Opisy ćwiczeń EN/PL należą do `:data`, zasoby UI do `:presentation`; nie wprowadzaj zależności `:domain` → Compose Resources.
- Brak aktywnej warstwy HTTP/API — nie wprowadzaj Ktor/Retrofit bez wyraźnego polecenia.

## Logowanie, błędy i język
- Używaj `com.pl.myworkoutapp.core.Log`, nie dodawaj nowych `println(...)`.
- W blokach `try/catch` w korutynach zawsze przepuszczaj `CancellationException`.
- `TODO()` jest celowo używane do oznaczania niezaimplementowanych funkcjonalności w tej wersji developerskiej. Nie łap i nie ukrywaj rzucanych przez nie wyjątków — docelowo mają one natychmiast zatrzymać aplikację po dojściu do niezaimplementowanej ścieżki, zamiast maskować brak implementacji przez logowanie lub zastępcze zachowanie.
- Komunikaty dla użytkownika modeluj przez `UiText` i zasoby stringów EN/PL, a globalne błędy/sukcesy przekazuj przez `MessageCoordinator`.

## Testy
- Testy logiki umieszczaj w `commonTest` modułu, którego dotyczy zmiana, i używaj `kotlin.test`; szczegóły i przykłady są w przewodnikach modułowych.
- Ignoruj pliki zrzutów `*.txt` i `modellisting.bat` w `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/`; reguła nie dotyczy plików zasobów w `composeResources`.

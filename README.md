# MyWorkoutApplication

Aplikacja treningowa zbudowana w **Kotlin Multiplatform** i **Compose Multiplatform**, celująca w platformy **Android**, **iOS** oraz **Desktop (JVM)**.

> Konwencje architektoniczne, zasady pracy z kodem i wytyczne dla agentów AI znajdują się w [AGENTS.md](./AGENTS.md).

## Struktura projektu

Projekt składa się z dwóch modułów Gradle oraz hosta iOS:

- [:composeApp](./composeApp) (`androidKmpLibrary`) — cała logika współdzielona: domena, dane, UI (Compose Multiplatform + Material 3), DI (Koin), testy i zasoby.
  - [commonMain](./composeApp/src/commonMain/kotlin/com/pl/myworkoutapp) — kod wspólny dla wszystkich platform (`core`, `data`, `domain`, `di`, `ui`).
  - [composeResources](./composeApp/src/commonMain/composeResources) — zasoby UI, grafiki, fonty, opisy i tłumaczenia (`values` — EN, `values-pl` — PL).
  - [androidMain](./composeApp/src/androidMain/kotlin), [iosMain](./composeApp/src/iosMain/kotlin), [jvmMain](./composeApp/src/jvmMain/kotlin) — implementacje specyficzne dla platform.
  - [commonTest](./composeApp/src/commonTest/kotlin) — testy wspólne (`kotlin.test`).
  - [schemas](./composeApp/schemas) — wyeksportowane schematy bazy danych Room.
- [:androidApp](./androidApp) (`android.application`) — cienki host Androida zawierający `WorkoutApplication`, `MainActivity`, `AndroidManifest.xml` i ikony aplikacji.
- [iosApp](./iosApp/iosApp) — cienki host SwiftUI uruchamiający statyczny framework `ComposeApp`.

## Architektura i kluczowe elementy

- **Warstwy** (`composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/`): `core`, `data`, `domain`, `di`, `ui`.
- **Wzorzec prezentacji**: UDF/MVI — `StateFlow<*UiState>`, obsługa akcji przez `onAction(*Action)` oraz jednorazowe zdarzenia przez `Channel<*Event>` (`ObserveAsEvents`).
- **Nawigacja**: dwa grafy — główny z dolnym paskiem nawigacji (`Plans`, `Workouts`, `Reports`, `Settings`, plus szczegóły treningu i edytor ćwiczeń) oraz pełnoekranowy `WorkoutExecution`.
- **Silnik treningu** ([ui/execution/engine](./composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/execution/engine)): przejścia stanów i logika kroków realizowane przez czystego `ExecutionReducer` i stanowy `WorkoutExecutionEngine`.
- **Struktura treningów**: przechowywana płasko w bazie (`CustomWorkoutItemEntity` z `parentId` i `position`), a w UI reprezentowana jako drzewo ([ui/workouts/tree](./composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/ui/workouts/tree)). Konwersję zapewniają `WorkoutFlatteningMapper` oraz `WorkoutEntityTreeBuilder`.
- **Dependency Injection**: Koin (`sharedModule` + `expect`/`actual platformModule`).
- **Przechowywanie danych**:
  - Baza lokalna: Room KMP + `BundledSQLiteDriver` (`WorkoutDatabase`).
  - Ustawienia i profil: DataStore Preferences (`AppSettingRepositoryImpl`).
  - Brak aktywnej warstwy HTTP/API.
- **Komunikaty i logowanie**: teksty użytkownika przez `UiText` (EN + PL), globalne komunikaty przez `MessageCoordinator`, logowanie przez `com.pl.myworkoutapp.core.Log`.

## Technologie

Wybrane zależności (wersje w [gradle/libs.versions.toml](./gradle/libs.versions.toml)):

- Kotlin `2.5.0`, AGP `9.5.3`, KSP `2.3.6`
- Compose Multiplatform `1.13.0`, Material 3 `1.13.0`, Navigation Compose `2.10.0`
- Koin `4.2.2`
- Room KMP `2.8.5`, `sqlite-bundled` `2.7.1` (KSP skonfigurowane obecnie dla `kspAndroid` i `kspJvm`)
- DataStore Preferences `1.3.0`
- `kotlinx-serialization-json` `1.13.0`, `kotlinx-datetime` `0.9.1`, `multiplatform-markdown-renderer` `0.47.0`
- Android: `minSdk = 26`, `compileSdk = 37.2`, Java 11
- Desktop (JVM): `webcam-capture` `0.3.12`, `slf4j-simple` `2.0.20`

## Budowanie i uruchamianie

### Android

Budowanie aplikacji odbywa się na module `:androidApp` (nie `:composeApp`):

- macOS/Linux:
  ```shell
  ./gradlew :androidApp:assembleDebug
  ```
- Windows:
  ```shell
  .\gradlew.bat :androidApp:assembleDebug
  ```

Możesz też użyć konfiguracji uruchomieniowej w Android Studio.

### Desktop (JVM)

- macOS/Linux:
  ```shell
  ./gradlew :composeApp:run
  ```
- Windows:
  ```shell
  .\gradlew.bat :composeApp:run
  ```

### iOS

Otwórz katalog [iosApp](./iosApp) w Xcode i uruchom aplikację lub skorzystaj z konfiguracji uruchomieniowej w IDE.

## Testy

Wspólne testy jednostkowe w `composeApp/src/commonTest` (m.in. obsługa i mutacje drzewa treningów: `WorkoutTreeBuilderTest`, `WorkoutTreeFlattenTest`, `WorkoutTreeMutationTest`, `WorkoutDropHandlerTest`):

- macOS/Linux:
  ```shell
  ./gradlew :composeApp:jvmTest
  ```
- Windows:
  ```shell
  .\gradlew.bat :composeApp:jvmTest
  ```

## Dodatkowe uwagi

- Zadanie Gradle `generateAppConfig` w [composeApp/build.gradle.kts](./composeApp/build.gradle.kts) generuje `AppConfig.kt` z hashem i znacznikiem czasu ostatniego commita Git.
- Pliki zrzutów `*.txt` oraz `modellisting.bat` w `composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/` są robocze i należy je ignorować.

---

Więcej o [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html).

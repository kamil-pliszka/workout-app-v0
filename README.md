# MyWorkoutApplication

Aplikacja treningowa zbudowana w **Kotlin Multiplatform** i **Compose Multiplatform**, celująca w platformy **Android**, **iOS** oraz **Desktop (JVM)**.

> Konwencje architektoniczne, zasady pracy z kodem i wytyczne dla agentów AI znajdują się w [AGENTS.md](./AGENTS.md).

## Struktura projektu

Kod jest podzielony na moduły hosta, warstwy Clean Architecture i cienkie hosty platformowe:

- [:composeApp](./composeApp) (`androidKmpLibrary`) — host KMP, `App()`, composition root Koin, konfiguracja platform i statyczny framework `ComposeApp`.
- [:core](./core) — neutralne helpery, logowanie i współdzielone abstrakcje platformowe.
- [:domain](./domain) — modele, kontrakty repozytoriów, use case'y, reguły biznesowe i silnik wykonania.
- [:data](./data) — Room, DataStore, implementacje repozytoriów, mappery, adaptery oraz opisy ćwiczeń EN/PL (adapter obecnie korzysta z Compose Resources).
  - [schemas](./data/schemas) — wyeksportowane schematy bazy Room.
- [:presentation](./presentation) — Compose UI + Material 3, ViewModele, MVI, nawigacja ekranów i zasoby UI.
  - [composeResources](./presentation/src/commonMain/composeResources) — grafiki, fonty, stringi oraz tłumaczenia (`values` — EN, `values-pl` — PL).
  - [commonTest](./presentation/src/commonTest/kotlin) — testy wspólne UI/prezentacji (`kotlin.test`).
- [:androidApp](./androidApp) (`android.application`) — cienki host Androida zawierający `WorkoutApplication`, `MainActivity`, `AndroidManifest.xml` i ikony aplikacji.
- [iosApp](./iosApp/iosApp) — cienki host SwiftUI uruchamiający statyczny framework `ComposeApp`.

## Architektura i kluczowe elementy

- **Kierunek zależności**: `:data` i `:presentation` zależą od `:domain`; `:domain` nie zależy od frameworków ani implementacji danych. `:core` zawiera wyłącznie neutralne API, a `:composeApp` składa moduły i platformy.
- **Wzorzec prezentacji**: UDF/MVI — `StateFlow<*UiState>`, obsługa akcji przez `onAction(*Action)` oraz jednorazowe zdarzenia przez `Channel<*Event>` (`ObserveAsEvents`).
- **Nawigacja**: grafy ekranów znajdują się w `:presentation`; przepływ aplikacji jest składany przez host `:composeApp`.
- **Silnik treningu** ([domain/execution](./domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution)): przejścia stanów i logika kroków realizowane przez czysty `ExecutionStateMachine` oraz stanowy `WorkoutExecutionEngine`.
- **Struktura treningów**: przechowywana płasko w bazie (`CustomWorkoutItemEntity` z `parentId` i `position`), a w UI reprezentowana jako drzewo ([ui/workouts/tree](./presentation/src/commonMain/kotlin/com/pl/myworkoutapp/ui/workouts/tree)). Mapowanie do/z bazy należy do `:data`.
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
- Room KMP `2.8.5`, `sqlite-bundled` `2.7.1` (KSP skonfigurowane dla Android, JVM i iOS)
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

Testy wspólne znajdują się w `domain/src/commonTest` i `presentation/src/commonTest` (m.in. testy silnika wykonania i drzewa treningów). `data/src/commonTest` jest docelowym miejscem na testy mapperów i adapterów danych, ale obecnie nie zawiera testów.

- macOS/Linux:
  ```shell
  ./gradlew :domain:jvmTest :presentation:jvmTest
  ```
- Windows:
  ```shell
  .\gradlew.bat :domain:jvmTest :presentation:jvmTest
  ```

## Dodatkowe uwagi

- Zadanie Gradle `generateAppConfig` w [composeApp/build.gradle.kts](./composeApp/build.gradle.kts) generuje `AppConfig.kt` z hashem i znacznikiem czasu ostatniego commita Git.
- Pliki zrzutów `*.txt` oraz `modellisting.bat` w `presentation/src/commonMain/kotlin/com/pl/myworkoutapp/` są robocze i należy je ignorować; ta reguła nie obejmuje plików zasobów w `composeResources`.

---

Więcej o [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html).

# Instrukcje dla modułu `:presentation`

## Rola modułu

`:presentation` zawiera Compose Multiplatform UI, ViewModele, modele stanu i prezentacji, nawigację oraz obsługę interakcji z użytkownikiem. Moduł zależy od `:domain` i `:core`, nie od `:data`; implementacje danych i composition root pozostają w innych modułach zgodnie z nadrzędnym `AGENTS.md`.

## Struktura i konfiguracja

- `src/commonMain/kotlin/com/pl/myworkoutapp/ui/` — wspólne ekrany, ViewModele, nawigacja, komponenty, motyw, obsługa wiadomości i mapowanie do UI.
- Główne obszary UI obejmują `exercises/`, `workouts/`, `plans/`, `settings/`, `execution/`, `reports/`, `navigation/`, `common/`, `components/`, `effects/` i `theme/`.
- `src/commonMain/composeResources/` — zasoby Compose, w tym teksty w `values/` i `values-pl/`, grafiki oraz fonty.
- `src/androidMain`, `src/iosMain`, `src/jvmMain` — implementacje platformowe m.in. lokalnego języka UI, wyboru obrazu, obsługi utrzymywania ekranu, widoku kamery i efektów wykonania treningu.
- `src/commonTest/` — testy `kotlin.test` logiki walidacji i mapperów/modeli UI. Aktualnie nie ma tu testów ViewModeli ani testów Compose z `ComposeTestRule`.
- `build.gradle.kts` konfiguruje Android, iOS (`iosArm64`, `iosSimulatorArm64`) i JVM. Wspólny kod zależy od `:core`, `:domain`, Compose, lifecycle Compose, Koin Compose, nawigacji Compose, Kotlin Serialization JSON, Markdown i Kotlinx DateTime. Testy wspólne deklarują `kotlin.test`; zależności Android/JVM są dodatkowo w swoich source setach.

## Architektura i zależności

- Zachowuj kierunek zależności opisany w nadrzędnym `AGENTS.md`: prezentacja korzysta z kontraktów i modeli `:domain`, nie z implementacji `:data`.
- ViewModele są w `commonMain`; dostęp do nich przez Koin oraz składanie aplikacji konfiguruje `:composeApp`. Wspólny `Navigation.kt` tworzy graf, pobiera ViewModele przez `koinViewModel()`, zbiera ich stan i przekazuje dane/akcje do ekranów.
- API zależne od platformy deklaruj według istniejących wzorców `expect`/`actual` lub kontraktu współdzielonego. Nie używaj Android API w `commonMain`; zachowaj implementacje we wszystkich odpowiednich targetach.
- Dla efektów treningu kontrakt `PlatformEffects` pochodzi z `:domain`, a implementacje `AndroidPlatformEffects`, `IOSPlatformEffects` i `DesktopPlatformEffects` są w odpowiednich source setach. Nie umieszczaj platformowej obsługi urządzeń w reducerach ani logice UI wspólnej.

## Wzorzec prezentacji i zarządzanie stanem

- Projekt stosuje UDF/MVI: typy akcji są zwykle zamkniętymi `*Action`, stan jest udostępniany jako `StateFlow<*UiState>`, a ViewModel obsługuje `onAction(...)`. Zdarzenia jednorazowe, takie jak nawigacja lub wiadomość, są zwykle osobnym `*Event` emitowanym przez `Channel` i `receiveAsFlow()`.
- Przy częściowej zmianie stanu używaj `_state.update { it.copy(...) }`; w ViewModelach występuje też przypisanie całego nowego, kompletnego obiektu stanu po mapowaniu listy. Nie zastępuj obiektu `StateFlow` po jego wystawieniu.
- Zbieraj stan ViewModelu z uwzględnieniem lifecycle (`collectAsStateWithLifecycle()`), tak jak w `Navigation.kt`. Przekazuj ekranowi wartości stanu i callbacki zamiast udostępniać mu repozytoria lub reguły domenowe.
- W bieżącej strukturze to centralna kompozycja nawigacji pobiera ViewModel i przekazuje stan/akcje do `*Screen`; nie zakładaj, że każdy ekran ma osobny `*Root` composable. `WorkoutsScreen` i `PlansScreen` są przykładami ekranów renderujących otrzymany stan i przekazujących akcje.
- Oddzielaj stan aplikacyjny od tymczasowego stanu kompozycji. `AppStateHolder` przechowuje współdzielone flagi i wartości UI; `remember` jest stosowane m.in. do stanu pagera, scrolla lub lokalnego menu. Nie przenoś trwałego stanu formularza do lokalnych zmiennych composable.
- Nie wszystkie istniejące ekrany realizują kompletny zestaw MVI. `WorkoutDetailsViewModel` rozdziela akcje trybu podglądu, edycji i edytora obwodu oraz deleguje przejścia do reducerów; `ExercisePickerScreen` sam pobiera ViewModel, a jego `ExercisePickerContent` przyjmuje stan i callbacki. Traktuj te elementy jako istniejące wyjątki, a nie powód do mieszania logiki w nowych ekranach.
- Dla złożonego ekranu trzymaj przejścia stanu w reducerze lub ViewModelu zgodnie z istniejącym wzorcem, a efekty asynchroniczne i wywołania use case'ów/repozytoriów poza czystą kompozycją. `WorkoutDetailsViewModel` i `WorkoutViewReducer`/`WorkoutEditReducer` pokazują rozdzielenie reducerów i wykonania efektów.
- Nie przenoś logiki kroków, timera ani przejść treningu do `WorkoutExecutionViewModel`; nadrzędny `AGENTS.md` wskazuje domenowy `ExecutionStateMachine` jako właściciela przejść. ViewModel integruje silnik, mapuje stan do UI, obsługuje lifecycle i przekazuje zdarzenia/efekty.

## Composable i komponenty UI

- Stosuj Compose Material 3 i motyw aplikacji z `theme/AppTheme`. Wspólne komponenty oraz konfiguracje UI znajdują się w `components/` i `common/`; przed dodaniem nowego komponentu sprawdź istniejące implementacje.
- Composable powinny renderować dane i przekazywać akcje. Nie wykonuj w nich logiki domenowej, blokujących operacji ani mapowania, które należy do ViewModelu lub mappera UI.
- Używaj `LaunchedEffect`/`DisposableEffect` tylko do pracy związanej z cyklem kompozycji lub platformą. Istniejące `KeepScreenOnEffect` i `rememberImagePicker` są przykładami platformowych API osłoniętych wspólnym interfejsem.
- `remember` służy do stanu UI należącego do Compose, np. `rememberPagerState`, `rememberScrollState` i stan lokalnego menu; stan formularzy i stan aplikacji trzymaj w ViewModelu/`StateFlow`.
- Podawaj stabilny `key` w elementach lazy list, jeśli model ma oczywisty unikalny identyfikator; `WorkoutsScreen` używa stringowej reprezentacji ID treningu.
- Dodawaj sensowne `contentDescription` do ikon informacyjnych i interaktywnych, używając zasobów stringów dla tekstu widocznego dla użytkownika; dla elementów dekoracyjnych ustawiaj `null`.
- Dodawaj przydatne `@Preview` ekranu lub komponentu z realistycznym stanem. Wzorce przykładowych podglądów są w `WorkoutsScreen`, `PlansScreen` i `SettingsScreen`; dla wariantów językowych używaj istniejących `@Preview(locale = ...)`.
- Wartości tekstowe lokalizuj w Compose Resources EN/PL. Używaj `UiText` dla tekstów, które pochodzą z zasobu lub mogą wymagać lokalizacji; `DynamicString` stosuj dla rzeczywiście dynamicznego tekstu. `UiImage` rozróżnia ścieżkę lokalnego obrazu, `DrawableResource` i pusty obraz — zachowuj to rozróżnienie w UI mapperach.
- W `AppRoot` układ nawigacji zależy od rozmiaru okna i platformy: na urządzeniu mobilnym w orientacji poziomej pojawia się rail, a w pozostałych przypadkach dolny pasek. Zachowaj zachowanie adaptacyjne przy zmianach nawigacji lub scaffolda.

## Zdarzenia, nawigacja i komunikaty

- Jednorazowe zdarzenia ViewModelu obserwuj przez `ObserveAsEvents`, który zbiera przepływ tylko w aktywnym lifecycle (`STARTED`). Nie zbieraj eventów jako zwykłego stanu UI.
- Bieżąca nawigacja używa stringowych tras z `ScreenRoutes` i centralnego grafu `NavHost`/`composable` w `Navigation.kt`; argumenty ID konwertowane są przy użyciu funkcji domenowych takich jak `asString()` i `toWorkoutIdOrNull()`. Nowa trasa powinna być zgodna z tym mechanizmem, a zmiana argumentu powinna uwzględniać zarówno definicję trasy, jak i odczyt w destination ViewModelu.
- `AppNavigator` emituje typowane `AppNavigatorEvent` przez `SharedFlow`, a `Navigation` mapuje je na operacje `NavController`. Zdarzenia ekranów (np. `WorkoutDetailsEvent`, `WorkoutExecutionEvent`) są odrębnym kanałem. Używaj istniejącej ścieżki zdarzeń zamiast przekazywać `NavController` do domeny.
- Trasy aktualnie są reprezentowane jako stringi (`ScreenRoutes`), a nie jako serializowane obiekty tras. Nie migruj na inny system nawigacji ani nie dodawaj nowych konwencji tras bez osobnego wymagania.
- Błędy, sukcesy i informacje globalne przekazuj jako `UiMessage`/`UiText` przez `MessageCoordinator`; centralne wyświetlanie obsługują `MessageConsumer` i `MessageHost`.

## Błędy i asynchroniczność

- Modeluj oczekiwane komunikaty użytkownika jako `UiText` i zasoby EN/PL. Dla wyjątków stosuj nadrzędne instrukcje dotyczące `core.Log`, `CancellationException` i globalnego `MessageCoordinator`.
- W każdym nowym `catch` wewnątrz korutyny przepuść `CancellationException`. `WorkoutExecutionViewModel` pokazuje wzorzec rethrow przed obsługą pozostałych wyjątków.
- Operacje asynchroniczne uruchamiaj w `viewModelScope`, a obserwowane przepływy buduj na bazie `Flow`/`StateFlow`. Do zbierania UI stosuj lifecycle-aware API. Nie uruchamiaj `runBlocking` w ścieżce interaktywnego UI; w pliku `ExerciseInfoComponent.kt` istnieje blokujący helper używany przez podglądy i nie należy traktować go jako wzorca dla runtime UI.
- Nie kopiuj `println` z istniejących ViewModeli lub composable; nowe logowanie powinno korzystać z `com.pl.myworkoutapp.core.Log` zgodnie z głównym `AGENTS.md`.
- Część istniejących akcji/metod zawiera `TODO()` lub niedokończone przepływy (np. akcje edytora ćwiczeń i żądanie Tune). Sprawdź rzeczywistą implementację przed uznaniem zachowania za dostępne; nie zastępuj placeholdera cichym sukcesem.

## Testowanie

- Testy logiki prezentacji umieszczaj w `presentation/src/commonTest` i używaj `kotlin.test`, zgodnie z nadrzędnym `AGENTS.md`.
- Obecne testy obejmują walidację edytora ćwiczeń (`ExerciseEditorValidationTest`), walidację profilu (`SettingsProfileValidationTest`) oraz mapowanie/spłaszczanie drzewa UI (`WorkoutTreeUiMapperTest`, `WorkoutTreeFlattenTest`). Są to testy logiki, nie testy Compose z urządzeniem.
- Dla walidatorów i mapperów testuj granice i niepoprawne dane; dla drzewa sprawdzaj kolejność, klucze, głębokość, strukturę rodzic–dziecko oraz konwersje do/z domeny.
- `presentation/build.gradle.kts` deklaruje `kotlin.test` w `commonTest`; nie zakładaj, że Turbine, JUnit5, AssertK ani `ComposeTestRule` są skonfigurowane w module. Dodawaj zależności lub testy UI tylko w zakresie wymaganym przez zmianę i istniejącą konfigurację.

## Zasady dodawania nowego kodu

1. Sprawdź, czy element jest modelem UI, akcją, eventem, ViewModelem, reducerem, composable czy mapperem; umieść go w istniejącym obszarze funkcji i pakiecie.
2. Dla nowej logiki ekranowej zachowaj jednokierunkowy przepływ: UI wysyła akcję, ViewModel/reducer aktualizuje stan lub emituje event, a composable renderuje stan.
3. Nową zależność danych wprowadzaj przez kontrakt/use case z `:domain`, nie importuj implementacji z `:data`.
4. Używaj wspólnych helperów zasobów, `UiText`, `UiImage`, event consumerów, nawigacji i motywu zamiast duplikować ich obsługę.
5. Dla API platformowego uzupełnij wspólny kontrakt oraz implementacje w wymaganych source setach Android/iOS/JVM.
6. Dodaj test regresyjny dla nowej logiki mappera lub walidacji; testuj UI tylko przy zmianie wymagającej weryfikacji interakcji/renderowania.

## Czego nie robić

- Nie uzależniaj `:presentation` od `:data` i nie umieszczaj logiki biznesowej lub persistencji w composable.
- Nie używaj Android API, `runBlocking` ani blokujących operacji w kodzie interaktywnego `commonMain`.
- Nie używaj `NavController` w `:domain` ani nie przekazuj złożonych modeli domenowych przez argument trasy; obecne trasy przekazują identyfikatory.
- Nie traktuj eventów jednorazowych jako pól stanu, ani stanu UI jako kanału nawigacji/komunikatów.
- Nie omijaj zasobów EN/PL dla tekstu użytkownika ani nie dodawaj nieuzasadnionych `CompositionLocal`/mechanizmów globalnego stanu.
- Nie przenoś logiki timerów i przejść stanu treningu do `WorkoutExecutionViewModel`.
- Nie traktuj kodu `TODO()` ani diagnostycznego `println` jako docelowego wzorca.

## Przykłady istniejących implementacji

- `WorkoutsViewModel` + `WorkoutsScreen` + `WorkoutsAction`/`WorkoutsEvent`/`WorkoutsUiState` — prosty przepływ stanu, akcji i zdarzeń; ekran otrzymuje stan i callback.
- `SettingsViewModel` + `SettingsScreen` + `SettingsEvent` — obserwacja repozytorium, aktualizacja stanu przez `update`, walidacja profilu i zdarzenia błędów.
- `WorkoutDetailsViewModel`, `WorkoutViewReducer` i `WorkoutEditReducer` — rozdzielenie obsługi podglądu/edycji oraz efektów od zmian stanu.
- `WorkoutExecutionViewModel` i `WorkoutExecutionUiState` — adapter stanu silnika domenowego do płaskich wariantów UI; logika przejść pozostaje w `:domain`.
- `Navigation.kt`, `ScreenRoutes.kt` i `AppNavigator.kt` — centralny graf tras stringowych i typowane zdarzenia nawigacyjne.
- `UiText.kt`, `ObserveAsEvents.kt`, `MessageCoordinator.kt` i `MessageHost.kt` — lokalizowane teksty, zbieranie eventów i globalne komunikaty.
- `WorkoutTreeUiMapper.kt` oraz `WorkoutTreeMutationHandler.kt` — mapowanie między UI a domenowym drzewem i delegowanie walidacji/mutacji do `:domain`.

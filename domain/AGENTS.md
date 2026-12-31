# Instrukcje dla modułu `:domain`

## Rola modułu

`:domain` zawiera modele pojęć aplikacji, kontrakty używane przez inne warstwy, przypadki użycia i logikę treningu niezależną od UI oraz persystencji. Kierunek zależności i ogólne zasady modułów opisuje nadrzędny `AGENTS.md`; ten plik doprecyzowuje wzorce obecne w `:domain`.

## Struktura i konfiguracja

- `src/commonMain/kotlin/com/pl/myworkoutapp/domain/model/` — modele ćwiczeń, treningów, planów, ustawień użytkownika i ich identyfikatory; dane wbudowane są w podkatalogach `builtin/`.
- `src/commonMain/kotlin/com/pl/myworkoutapp/domain/usecase/` — operacje aplikacyjne, m.in. walidacja i zapis treningu, rozwiązywanie ćwiczeń, estymacja metryk i pobieranie danych.
- `src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution/` — plan wykonania, stan runtime, przejścia stanu, timer, zdarzenia i sygnały silnika treningu.
- Kontrakty `WorkoutRepository`, `AppSettingRepository`, `ExerciseDescriptionProvider` i `StorageSupport` są w głównym pakiecie `domain`.
- `src/commonTest/` zawiera testy modeli drzewa treningu, wybranych przypadków użycia oraz logiki silnika.
- `build.gradle.kts` konfiguruje Android, iOS (`iosArm64`, `iosSimulatorArm64`) i JVM. Zależności `commonMain` to `:core` i `kotlinx.coroutines`; `commonTest` używa `kotlin.test`. Moduł nie ma source setów implementacji platformowych.

## Architektura i zależności

- `:domain` nie zależy od `:data` ani `:presentation`. Zachowuj modele i kontrakty niezależne od UI, Room, DataStore, Compose i API platformowych.
- `:core` jest jedyną zależnością modułową. Używaj go do neutralnych helperów, które już tam istnieją, np. `associateByUnique`; nie wprowadzaj zależności wstecznej z `:core`.
- `:data` implementuje kontrakty persystencji, a `:presentation` i `:composeApp` konsumują domenę; rejestracja implementacji i obiektów aplikacyjnych należy do composition root opisanego w głównym `AGENTS.md`.
- Gdy domena potrzebuje danych lub operacji zależnych od źródła/platformy, definiuj kontrakt w domenie, a szczegóły implementacji pozostaw warstwie zewnętrznej. Istniejące przykłady to repozytoria oraz `ExerciseDescriptionProvider` i `StorageSupport`.

## Konwencje implementacyjne i wzorce

- Używaj pakietów pod `com.pl.myworkoutapp.domain` zgodnie z obszarem (`model/exercise`, `model/workout`, `model/plan`, `model/user`, `usecase`, `execution`). Wspólna logika trafia do `commonMain`.
- Modele są zwykle `data class`, zamknięte warianty modelowane są przez `sealed interface`/`sealed class`, a kategorie skończone przez `enum class`. Identyfikatory `ExerciseId`, `WorkoutId` i `PlanId` rozdzielają typy wbudowane i własne jako warianty `BuiltIn`/`Custom`; zachowuj te typy zamiast zastępować je nieoznaczonym `Long` lub `String` w API domenowym.
- Identyfikatory mają istniejące funkcje konwersji (`asWorkoutId`, `asString`, `toWorkoutIdOrNull` itd.) i prefiksy tekstowe. Przy zmianie reprezentacji sprawdź wszystkie konwertery i konsumentów, nie koduj formatu niezależnie w nowym miejscu.
- Niektóre modele weryfikują niezmienniki w konstruktorze przez `require`, np. `WorkoutExercise` wymaga dodatniej ilości, `Settings` nieujemnych czasów przerw, a `WorkoutSession` wymaga daty końca dla ukończonej sesji i nie dopuszcza końca przed startem. Zachowuj te wymagania przy dodawaniu pól lub alternatywnych fabryk.
- Rejestry wbudowanych ćwiczeń, treningów i planów udostępniają wyszukiwanie po ID; inicjalizacja sprawdza kompletność względem enumów, a duplikaty kluczy są wykrywane przez `core.associateByUnique`. Dodając wpis wbudowany, uwzględnij odpowiadający mu identyfikator i rejestr.
- Przypadki użycia są zwykle klasami nazwanymi `*UseCase` z metodą `execute(...)`, składającymi logikę domenową i korzystającymi z kontraktów zamiast implementacji. Złożone reguły walidacji i obliczeń trzymaj w domenie, a nie w ViewModelu.
- `WorkoutTreePolicy` określa, czy `WorkoutTreeMutation` jest dozwolona; `WorkoutTreeMutator` wykonuje mutację, a `WorkoutTreeNormalizer` tworzy spłaszczony opis drzewa do prezentacji. `WorkoutTreeDomainMapper` konwertuje pomiędzy `List<WorkoutItem>` a węzłami domenowymi. Przed mutacją sprawdzaj `policy.canApply(...)`; sam mutator nie zastępuje walidacji. Zachowuj spójność `parent`, `children` i kluczy lokalnych dla drzewa.
- Typy `TreeNode` są domenowym modelem drzewa edycji, niezależnym od modeli UI. Przy zmianach drzewa sprawdź oba kierunki `toTree()`/`toDomain()` i testy round-trip; nie przenoś modeli prezentacji do `WorkoutTreeMutation`.

## Wzorce logiki wykonania treningu

- `ExecutionPlanBuilder` przekształca `Workout` i rozwiązane `Exercise` w `ExecutionPlan`; `RuntimeState` opisuje stan wykonania, a `ExecutionStateMachine.transition(...)` wykonuje synchroniczne przejścia na podstawie `ExecutionCommand`.
- Główny `AGENTS.md` wskazuje `ExecutionStateMachine` jako miejsce logiki przejść. Nie przenoś kroków ani logiki timera do `WorkoutExecutionViewModel`.
- W module istnieje również `ExecutionReducer` z podobną logiką przejść i osobnym testem. Nie dodawaj trzeciej implementacji ani nie zakładaj bez sprawdzenia, że reducer i state machine można dowolnie zamieniać; przy zmianie sprawdź istniejące testy i nadrzędne wskazanie kanonicznego miejsca.
- `WorkoutExecutionEngine` zarządza runtime state jako `StateFlow`, pobiera ticki z `ExecutionTimer` i emituje `ExecutionEvent` oraz `ExecutionSignal` przez kanały. `ExecutionEventResolver` i `ExecutionSignalResolver` wyprowadzają zdarzenia/sygnały ze zmiany stanu; efekty platformowe opisuje kontrakt `PlatformEffects`. Zachowuj oddzielenie czystych przejść od schedulingu i efektów.
- Obecne implementacje zawierają niedokończone miejsca/TODO, m.in. stałą przerwę w `ExecutionPlanBuilder` i placeholder reguł zagnieżdżania w `WorkoutTreePolicy`. Traktuj je jako ograniczenia aktualnego zachowania, nie jako zatwierdzoną, kompletną regułę domenową.

## Błędy i wyniki operacji

- Kontrakty repozytoriów nie używają ogólnego `Result<T, E>`. Dla przewidywalnej walidacji część przypadków użycia zwraca zamknięte typy wynikowe, np. `SaveWorkoutResult` oraz `SaveWorkoutEditorResult`, a walidator zbiera `WorkoutValidationError` zamiast rzucać wyjątkiem dla każdego błędu wejściowego.
- `require` i `error` występują przy naruszeniu niezmienników lub brakującym wymaganym wpisie rejestru. Używaj ich tylko dla analogicznych warunków; nie zamieniaj nieoczekiwanych awarii na pustą listę, wartość domyślną ani sukces.
- `ExerciseDescriptionProvider.loadDescription` zwraca nullable opis, więc brak opisu jest reprezentowany przez `null`, a nie wyjątek. Zachowuj semantykę istniejących kontraktów.
- W nowych blokach `try/catch` w korutynach przestrzegaj nadrzędnej reguły przepuszczania `CancellationException`. Nowy kod logujący powinien używać `com.pl.myworkoutapp.core.Log` zgodnie z głównym `AGENTS.md`; nie kopiuj istniejących śladów `println`.

## Asynchroniczność i zarządzanie stanem

- Kontrakty repozytoriów zawierają `suspend` dla operacji jednorazowych i `Flow` dla obserwacji. `GetMainWorkoutsUseCase` łączy obserwowane repozytoria przez `combine`; zachowuj przepływ zmian zamiast zamieniać go na jednorazowy odczyt bez wymagania.
- `ResolveWorkoutExercisesUseCase` pobiera ćwiczenia współbieżnie w `coroutineScope` przez `async`/`awaitAll`; błędy i anulowanie powinny pozostać widoczne wywołującemu.
- `ExecutionTimer` emituje ticki jako `Flow`; `WorkoutExecutionEngine.start` otrzymuje `CoroutineScope` od wywołującego i uruchamia w nim timer. Nie twórz globalnego scope ani nie ukrywaj cyklu życia zadania w modelu stanu.
- Walidacja, estymacja metryk, mutacje drzewa i przejścia `ExecutionStateMachine` są synchroniczne. Nie umieszczaj ich w ViewModelach ani nie dodawaj asynchroniczności do czystych funkcji bez potrzeby dostępu do kontraktu I/O.

## Testowanie

- Testy logiki domenowej umieszczaj w `domain/src/commonTest` i pisz z użyciem `kotlin.test`, zgodnie z głównym `AGENTS.md`. Bieżąca konfiguracja `commonTest` zawiera `kotlin.test`.
- Dla przejść maszyny sprawdzaj stan i indeks/krok wyniku po komendzie, jak w `ExecutionStateMachineTest`; testuj granice planu i stany początkowe, nie tylko typową ścieżkę.
- Dla drzewa sprawdzaj relacje rodzic–dziecko, dopuszczalność mutacji, kolejność i round-trip domena–drzewo–domena. Wzorce znajdują się w `WorkoutTreeBuilderTest`, `WorkoutTreeMutationTest` i `WorkoutTreeDomainMapperTest`.
- Dla przypadków użycia stosuj lokalne fake'i kontraktów, jak w `GetExerciseInfoUseCaseTest`, i asercje `kotlin.test`. Dla funkcji `suspend` używaj testowego wywołania zgodnego z istniejącą konfiguracją; obecny test use case używa `runBlocking`.
- Testy wspólne uruchamiaj poleceniem `./gradlew :domain:jvmTest` (zgodnie z nadrzędnym `AGENTS.md`). Nie dodawaj zależności testowych ani frameworków bez potrzeby.

## Zasady dodawania nowego kodu

1. Ustal, czy zmiana jest modelem, kontraktem, czystą regułą czy operacją aplikacyjną; umieść ją w odpowiednim istniejącym pakiecie domenowym.
2. Dla zależności od persystencji, plików lub platformy definiuj jedynie wymagany kontrakt w domenie; implementację pozostaw `:data` lub warstwie platformowej.
3. Dla zmian w treningach uwzględnij hierarchię `WorkoutItem`, reguły `WorkoutTreePolicy`, mutację, mapowania oraz spójność z płaskim zapisem Room opisaną w nadrzędnym `AGENTS.md`.
4. Dla zmian silnika wykonania utrzymuj przejścia w `ExecutionStateMachine`, a timery, sygnały i zdarzenia w odpowiednich elementach `execution`; aktualizuj testy regresyjne w `commonTest`.
5. Dodaj test dla nowego lub zmienionego zachowania i zachowaj granice modułów.

## Czego nie robić

- Nie dodawaj importów Compose, Android UI, Room, DataStore ani API platformowego do `:domain`.
- Nie uzależniaj `:domain` od `:data` ani `:presentation`; nie umieszczaj tu adapterów bazodanowych, plikowych ani zasobów UI.
- Nie przenoś walidacji treningu, estymacji metryk, mutacji drzewa ani logiki przejść execution do ViewModeli.
- Nie omijaj walidacji `WorkoutTreePolicy` przed wywołaniem mutatora i nie utożsamiaj drzewa domenowego z modelem prezentacji.
- Nie dodawaj ogólnego wrappera błędów, zmieniając jednostronnie istniejące kontrakty; dopasuj typ wyniku do zachowania i wymagania konkretnego przypadku.
- Nie traktuj istniejących TODO ani `println` jako docelowych wzorców.

## Przykłady istniejących implementacji

- `WorkoutRepository`, `AppSettingRepository`, `ExerciseDescriptionProvider` i `StorageSupport` — kontrakty bez zależności od implementacji warstwy danych.
- `ExerciseId`, `WorkoutId` i `PlanId` — typowane identyfikatory wariantów wbudowanych i własnych.
- `ValidateWorkoutUseCase` i `SaveWorkoutUseCase` — gromadzenie błędów walidacji i zwracanie zamkniętego wyniku operacji.
- `WorkoutTreePolicy`, `WorkoutTreeMutator`, `WorkoutTreeNormalizer` i `WorkoutTreeDomainMapper` — oddzielne reguły, mutacja, normalizacja i mapowanie drzewa.
- `ExecutionPlanBuilder`, `ExecutionStateMachine`, `ExecutionEventResolver`, `ExecutionSignalResolver` i `WorkoutExecutionEngine` — planowanie i wykonanie treningu z rozdzielonymi przejściami, efektami i przepływem runtime.
- `GetExerciseInfoUseCaseTest` i `WorkoutTreeDomainMapperTest` — fake'i kontraktów, testowanie przypadków użycia oraz round-trip mapowania przy użyciu `kotlin.test`.

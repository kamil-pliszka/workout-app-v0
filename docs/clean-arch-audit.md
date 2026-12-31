# Audyt Architektury Czystej (Clean Architecture) — MyWorkoutApplication

Data analizy: `2026-12-31`  
Projekt: **MyWorkoutApplication** (Kotlin Multiplatform + Compose Multiplatform)  
Główne moduły kodu: `core/`, `domain/`, `data/`, `presentation/`; host aplikacji: `composeApp/`.

---

## 1. Podsumowanie Wykonawcze (Executive Summary)

Kod aplikacji jest obecnie rozdzielony na moduły Gradle `:core`, `:domain`, `:data` i `:presentation`; `:composeApp` pozostał hostem KMP i composition root, a `:androidApp` cienkim entry pointem Androida. Host iOS konsumuje wygenerowany framework `ComposeApp`.

Po refaktorze trzy główne problemy architektoniczne z poprzedniej wersji audytu są rozwiązane:

1. `GetExerciseInfoUseCase` zależy od domenowego `ExerciseDescriptionProvider`; domena nie importuje `ui`, Compose ani Android API.
2. Silnik wykonania treningu oraz modele i mutacje drzewa znajdują się w `:domain` i operują na typach domenowych, niezależnie od UI.
3. Warstwy mają osobne granice Gradle oraz jednokierunkowe zależności: `:presentation` → `:domain`/`:core`, `:data` → `:domain`/`:core`, a host składa wszystkie moduły.

Pozostałe zastrzeżenia: implementacja dostawcy opisów ćwiczeń w `:data` korzysta z Compose Resources; `WorkoutRepositoryImpl` nadal jest szerokie i zawiera niezaimplementowane metody. Szczegóły oraz zakres ponownej weryfikacji są opisane niżej.

---

## 2. Architektura Modułowa i Projektowa

### 2.1 Podział modułów Gradle
Obecny podział obejmuje sześć projektów Gradle:
- `:androidApp` — cienki runner Androida (`MainActivity`, `WorkoutApplication`, manifest i ikony), zależy od `:composeApp`.
- `:composeApp` — host KMP, framework `ComposeApp`, `App()` i composition root z agregacją Koin oraz kodem platformowym.
- `:core` — neutralne helpery i abstrakcje platformowe współdzielone między warstwami.
- `:domain` — modele, reguły biznesowe, kontrakty repozytoriów, use case'y, silnik wykonania i domenowe drzewo treningu.
- `:data` — Room, DataStore, repozytoria, mappery i adaptery danych.
- `:presentation` — Compose UI, ViewModele, MVI, nawigacja ekranów i zasoby używane przez UI.
- `iosApp/` — host SwiftUI, który podpina statyczny framework `ComposeApp`; nie jest projektem Gradle.

### 2.2 Zależności i egzekwowanie granic
Osobne moduły Gradle wymuszają granice widoczności i zależności na etapie kompilacji; sam podział na pakiety już nie jest jedyną ochroną. Bieżący graf jest warstwowy: `:domain` → `:core`; `:data` → `:domain`, `:core`; `:presentation` → `:domain`, `:core`; `:composeApp` agreguje warstwy i DI. `:androidApp` zależy od hosta. Nie stwierdzono zależności `:presentation` → `:data` ani importów `data`/Compose w źródłach `domain`.

---

## 3. Audyt Warstw Architektonicznych

```mermaid
graph TD
    AndroidApp[":androidApp"] --> Host[":composeApp host / composition root"]
    Host --> Domain[":domain"]
    Host --> Data[":data"]
    Host --> Presentation[":presentation"]
    Host --> Core[":core"]
    Data --> Domain
    Data --> Core
    Presentation --> Domain
    Presentation --> Core
    Domain --> Core
    IOS["iosApp SwiftUI host"] --> Host
    Data -. "Compose Resources adapter" .-> Resources["Compose Resources API"]
```

---

### 3.1 Warstwa Domeny (`:domain`)

#### Obowiązki:
- Modele i reguły biznesowe, rejestry treningów/ćwiczeń, kontrakty repozytoriów oraz use case'y.
- Silnik wykonania treningu w `domain/execution`.
- Domenowe modele i operacje drzewa treningu w `domain/model/workout/tree`.

#### Wynik ponownej weryfikacji:
- **Rozwiązane:** `GetExerciseInfoUseCase` przyjmuje język jako dane wejściowe/ustawienie domenowe i korzysta z interfejsu `ExerciseDescriptionProvider`. Nie importuje Compose ani `ui`.
- **Rozwiązane:** silnik, reducer i builder planu wykonania są w module `:domain`; testy silnika znajdują się w `domain/src/commonTest`.
- **Rozwiązane:** `TreeNode`, `WorkoutTreeMutator`, polityki, normalizacja i mapper domenowy są w module `:domain`. Węzły przechowują `ExerciseId`, `Quantity`, `Phase` i `CircuitStructure`, a nie modele UI.
- **Potwierdzona granica:** `domain/build.gradle.kts` zależy tylko od `:core` oraz kotlinx.coroutines; wyszukiwanie źródeł domeny nie wykazało importów Compose, Androida, `data` ani `ui`.

W tym zakresie nie znaleziono obecnie naruszeń kierunku zależności domeny.

---

### 3.2 Warstwa Danych (`:data`)

#### Obowiązki:
- Implementacje repozytoriów (`WorkoutRepositoryImpl`, `AppSettingRepositoryImpl`), Room, DataStore, mappery i adaptery danych.

#### Ocena:
- Nie znaleziono zależności ani importów `:data` → `:presentation`/`ui`; encje i DAO pozostają w module danych, a kontrakty repozytoriów są w domenie.
- **Pozostały coupling frameworka:** `ResourceExerciseDescriptionProvider` w `data` odczytuje opisy przez Compose Resources (`Res.readBytes`), a `data/build.gradle.kts` stosuje plugin Compose i zależności Compose. Nie jest to zależność od UI/presentation ani domena nie zależy od tego adaptera, ale warstwa danych nie jest w pełni niezależna od frameworka Compose. Rozważyć przeniesienie adaptera oraz zasobów do hosta/warstwy aplikacyjnej, jeśli celem jest czyste `:data` bez Compose.
- Encje Room (`CustomWorkoutEntity`, `CustomExerciseEntity`, `PerformedExerciseEntity`) są mapowane do domeny przez mappery i nie są używane w kontraktach repozytoriów.
- `WorkoutRepositoryImpl.kt` nadal ma 231 linii, obejmuje ćwiczenia, treningi, plany i sesje oraz zawiera komentarz `TODO - rozdzielić na 2 repo`.
- W repozytorium nadal są osiągalne implementacje `TODO()` w `observeExercises()`, `savePlan()` i `getHistory()`; metoda `observeExercises()` również jest niezaimplementowana.

---

### 3.3 Warstwa Prezentacji (`:presentation`)

Warstwa zawiera Compose UI, ViewModele, MVI i nawigację. Weryfikacja granic potwierdziła, że `presentation/build.gradle.kts` zależy od `:domain` i `:core`, a wyszukiwanie źródeł nie wykazało importów `:data`.

Wcześniejsze obserwacje dotyczące reducerów UI, użycia `println(...)` oraz martwego kodu nie zostały ponownie sprawdzone w ramach tej weryfikacji modularizacji. Nie należy traktować ich jako potwierdzonych usterek bieżącego stanu. Pliki `WorkoutDropHandlerArchived.kt` i `WorkoutDropPolicyArchived.kt` nie występują już w projekcie.

---

### 3.4 Composition Root i DI (`:composeApp`)

Moduł hosta zawiera `di/Modules.kt` i platformowe `platformModule`, agreguje rejestracje Koin oraz wiąże implementacje `:data` z kontraktami `:domain`. Silnik ze stanem (`WorkoutExecutionEngine`) jest rejestrowany przez `factoryOf`, ViewModele przez `viewModelOf`. Wcześniejsza uwaga, że silnik i logika drzewa są wstrzykiwane z pakietu `ui`, jest nieaktualna: te klasy należą teraz do `:domain`.

---

## 4. Macierz Zależności Modułów Gradle

Tabela poniżej przedstawia zweryfikowane zależności między modułami:

| Moduł źródłowy | Dozwolone zależności | Stan zweryfikowany | Uwagi |
| :--- | :--- | :--- | :--- |
| `:core` | brak warstw aplikacyjnych | ✅ | Moduł neutralnych helperów i abstrakcji. |
| `:domain` | `:core` | ✅ | Brak zależności/importów UI, Compose, Android i data. |
| `:data` | `:domain`, `:core` | ⚠️ | Brak zależności od presentation; adapter zasobów korzysta z Compose Resources. |
| `:presentation` | `:domain`, `:core` | ✅ | Nie zależy od `:data`. |
| `:composeApp` | `:core`, `:domain`, `:data`, `:presentation` | ✅ | Host i composition root Koin. |
| `:androidApp` | `:composeApp` | ✅ | Cienki entry point Androida. |

---

## 5. Zgodność z Wzorcem UDF / MVI

Poniższy opis MVI pochodzi z poprzedniego audytu; modularizacja nie miała go zmieniać, ale te szczegóły nie zostały ponownie sprawdzone w tej weryfikacji. Traktować je jako wcześniejsze obserwacje, nie jako potwierdzone ustalenia na 2026-12-31.

Rozwiązanie architektury prezentacji w `MyWorkoutApplication` opiera się na spójnym schemacie:

```
[User Action] ---> Screen Component ---> ViewModel.onAction(Action)
                                               |
                                        Reducer / UseCase
                                               |
                                    MutableStateFlow<UiState>
                                               |
[UI Recomposition] <--- StateFlow <------------+
                                               |
[One-off Side Effect] <--- Channel<Event> <----+ (ObserveAsEvents)
```

### Mocne strony prezentacji:
- Spójne interfejsy akcji (`WorkoutsAction`, `WorkoutExecutionAction`, `SettingsAction`).
- Przejrzysty model zdarzeń jednorazowych przez `ObserveAsEvents` (nawigacja, toasty, komunikaty).
- Wykorzystanie `UiText` do bezpiecznej obsługi napisów statycznych i zasobowych.

### Słabe strony prezentacji:
- `MessageCoordinator` używa `replay = 1` w `SharedFlow`, co może powodować ponowne odtworzenie dawno obsłużonego błędu po powrocie na ekran.
- Zdarzenie zamknięcia ViewModelu (`onCleared`) w `WorkoutExecutionViewModel` zatrzymuje silnik, ale operacje zapisu w korutynie mogą zostać anulowane bez dokończenia transakcji w bazie.

---

## 6. Plan Naprawczy i Rekomendacje Refaktoryzacji

### Krok 1: Usunięcie zależności UI z `domain` (Status: ✅ WYKONANE)
1. Usunięto importy Compose UI i `ui.common` z [`GetExerciseInfoUseCase.kt`](file:///C:/work/prj/szkolenia/szkolenie-kotlin-2024/MyWorkoutApplication/domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/usecase/GetExerciseInfoUseCase.kt).
2. Wprowadzono interfejs [`ExerciseDescriptionProvider.kt`](file:///C:/work/prj/szkolenia/szkolenie-kotlin-2024/MyWorkoutApplication/domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/ExerciseDescriptionProvider.kt) w module `:domain`.
3. Implementację Compose Resources umieszczono w [`ResourceExerciseDescriptionProvider.kt`](file:///C:/work/prj/szkolenia/szkolenie-kotlin-2024/MyWorkoutApplication/data/src/commonMain/kotlin/com/pl/myworkoutapp/data/provider/ResourceExerciseDescriptionProvider.kt) w module `:data` i związano z DI w hoście.
4. Test znajduje się w `domain/src/commonTest/kotlin/com/pl/myworkoutapp/domain/usecase/GetExerciseInfoUseCaseTest.kt`.

### Krok 2: Przeniesienie silnika wykonania do `:domain` (Status: ✅ WYKONANE)
1. Przeniesiono logikę z pakietu `ui.execution.engine` do `domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/execution/`.
2. Zaktualizowano importy w ViewModelach i hoście Koin (`composeApp/src/commonMain/kotlin/com/pl/myworkoutapp/di/Modules.kt`).
3. Testy silnika znajdują się w `domain/src/commonTest/kotlin/com/pl/myworkoutapp/domain/execution/`.

### Krok 3: Wyseparowanie modeli drzewa treningu od interfejsu (Status: ✅ WYKONANE)
1. Utworzono czyste modele drzewa w `domain/src/commonMain/kotlin/com/pl/myworkoutapp/domain/model/workout/tree/`.
2. Przeniesiono mutator, normalizer i policy do `:domain`; modele nie zawierają typów UI.
3. Warstwa presentation mapuje domenowe drzewo do modeli prezentacyjnych.

### Krok 4: Dalsze prace po modularizacji
1. Ocenić podział `WorkoutRepositoryImpl` (obecnie 231 linii) na obszary ćwiczeń, treningów i sesji; decyzję oprzeć na portach domenowych i ich konsumentach, a nie na samym rozmiarze pliku.
2. Uzupełnić lub jawnie ograniczyć osiągalne `TODO()` w `WorkoutRepositoryImpl` (`observeExercises()`, `savePlan()`, `getHistory()`).
3. Zdecydować, czy adapter `ResourceExerciseDescriptionProvider` i jego zasoby powinny pozostać w `:data`, czy zostać przeniesione do warstwy hosta, aby usunąć zależność danych od Compose Resources.
4. Wcześniejsze uwagi o `println(...)` i reducerach UI wymagają osobnego sprawdzenia; pliki archiwalne wymienione w poprzedniej wersji audytu zostały usunięte.

---

## 7. Podsumowanie i Weryfikacja

Po wykonanym refaktorze główne granice Clean Architecture są już materializowane przez moduły Gradle: domena jest niezależna od UI i danych, a logika silnika oraz drzewa znajduje się w `:domain`. Audyt nie uzasadnia deklaracji „100% zgodności”: `:data` nadal używa Compose Resources, repozytorium pozostaje szerokie i zawiera `TODO()`, a wcześniejsze uwagi o reducerach/UI/logowaniu wymagają osobnej ponownej weryfikacji.

# Instrukcje dla modułu `:data`

## Rola modułu

`:data` dostarcza implementacje kontraktów z `:domain` oraz adaptery do przechowywania danych. Aktualnie obejmuje Room (baza treningów i ćwiczeń), DataStore Preferences (ustawienia), mapowanie encji i modeli domenowych, opisy ćwiczeń z Compose Resources oraz platformowe operacje na plikach. Moduł nie zawiera aktywnej warstwy HTTP/API.

## Struktura

- `src/commonMain/kotlin/com/pl/myworkoutapp/data/database/` — `WorkoutDatabase`, DAO, encje, konwertery i fabryka bazy deklarowana przez `expect`.
- `src/commonMain/kotlin/com/pl/myworkoutapp/data/mappers/` — mapowania encja–domena oraz konwersja płaskich elementów treningu na drzewo i z powrotem.
- `src/commonMain/kotlin/com/pl/myworkoutapp/data/repository/` — implementacje kontraktów z `:domain`.
- `src/commonMain/kotlin/com/pl/myworkoutapp/data/prefs/` — deklaracja `expect` dostawcy DataStore; `provider/` zawiera dostawcę opisów ćwiczeń.
- `src/androidMain`, `src/iosMain`, `src/jvmMain` — implementacje platformowe fabryk bazy i DataStore oraz adaptery operacji na plikach.
- `schemas/` — eksportowane schematy Room; konfiguracja katalogu i procesory KSP dla targetów modułu są w `build.gradle.kts`.
- Opisy ćwiczeń EN/PL są w `src/commonMain/composeResources/files/exercises/`.

## Architektura i zależności

- Kierunek zależności i granice warstw opisuje główny `AGENTS.md`; zachowuj kontrakty w `:domain`, a ich implementacje i typy persystencji w `:data`.
- `:data` zależy od `:core` i `:domain`. Konfiguracja modułu używa także Compose Resources/Runtime, Room, `sqlite-bundled`, DataStore Preferences i Kotlin Serialization JSON. Nie dodawaj zależności ani platformowych API do `commonMain`, jeśli wymagają implementacji specyficznej dla platformy.
- Publiczne kontrakty repozytoriów, dostawcy opisów i obsługi plików są zadeklarowane w `:domain`. Implementacje z `:data` są wiązane przez Koin w composition root `:composeApp`; nie przenoś konfiguracji aplikacji do tego modułu.
- Wspólne deklaracje fabryk używają `expect`, a implementacje znajdują się w `androidMain`, `iosMain` i `jvmMain`. Zachowaj ich zgodność dla wszystkich targetów z `data/build.gradle.kts`.
- Obecna konfiguracja budowania `WorkoutDatabase` w `:composeApp` używa `BundledSQLiteDriver` i `fallbackToDestructiveMigration(true)`. Nie traktuj tego jako migracji zachowującej dane ani nie zmieniaj tej konfiguracji w ramach zmian modułu bez odrębnego wymagania.

## Konwencje implementacyjne i wzorce

- Umieszczaj kod w pakietach odpowiadających katalogom pod `com.pl.myworkoutapp.data`; kod niezależny od platformy domyślnie trafia do `commonMain`.
- DAO deklarują operacje Room. Przepływy obserwacyjne zwracaj jako `Flow`; operacje pojedyncze są `suspend`. Zmiany obejmujące kilka zapisów wykonuj transakcyjnie, zgodnie z wzorcem `WorkoutDao.insertWorkout`, `updateWorkout` i `completeExercise`.
- Encje Room są osobnymi typami persystencji; konwersje do/z modeli domenowych utrzymuj w mapperach. Stosuj istniejące rozszerzenia, np. `CustomWorkoutEntity.toDomain()` i `WorkoutSession.toEntity()` w `WorkoutMappers.kt` oraz `SessionMappers.kt`, zamiast umieszczać konwersję w UI lub modelach domenowych.
- Room przechowuje elementy treningu płasko (`CustomWorkoutItemEntity.parentId`, `position`), natomiast domena używa drzewa. Utrzymuj spójność `WorkoutFlatteningMapper` i `WorkoutEntityTreeBuilder`; nie zmieniaj jednego kierunku konwersji bez sprawdzenia drugiego oraz DAO odczytującego posortowane elementy.
- Konwertery Room są zebrane w `DbTypeConverters`. Przy dodawaniu enumów lub innych typów persystowanych sprawdź, czy potrzebny jest jawny konwerter i czy format serializacji jest zgodny z istniejącymi danymi.
- Preferencje są mapowane w `AppSettingRepositoryImpl`; klucze DataStore są zdefiniowane w jego `companion object`, a zmiany profilu zapisują lub usuwają opcjonalne wartości. Domyślny język pochodzi z `core.getSystemLanguage()`.
- Wspólne interfejsy `DatabaseFactory` i `DataStoreProvider` mają implementacje platformowe. Dla nowych operacji zależnych od systemu stosuj istniejący podział `commonMain`/`*Main` i kontrakt z `:domain` tam, gdzie korzystają z niego inne warstwy.
- `ResourceExerciseDescriptionProvider` szuka zasobu dla żądanego języka, a następnie próbuje angielskiego; ścieżki zasobów powinny zachować układ `files/exercises/<id>/<lang>.md`.
- Istniejące klasy repozytoriów nazywają się `WorkoutRepositoryImpl` i `AppSettingRepositoryImpl`. Zachowuj nazewnictwo zgodne z rolą i otaczającym kodem; nie zakładaj nieużywanego w module wzorca dodatkowego repozytorium lub źródła danych.

## Błędy i wyjątki

- Kontrakty `WorkoutRepository` i `AppSettingRepository` obecnie nie zwracają `Result`; nie wprowadzaj opakowywania błędów ani zmiany semantyki kontraktu jednostronnie. Operacje Room/DataStore mogą propagować wyjątki.
- Istniejące implementacje używają `require`/`error` dla naruszeń niezmienników i brakujących wymaganych rekordów, np. przy aktualizacji sesji lub mapowaniu niepoprawnych danych. Zachowaj czytelny kontekst błędu i nie zamieniaj błędu persystencji na pozorny sukces albo pustą wartość.
- W nowym kodzie postępuj zgodnie z głównym `AGENTS.md` w zakresie logowania oraz obsługi `CancellationException` w korutynach. Nie kopiuj obecnych śladów `println` z istniejących implementacji.
- `ResourceExerciseDescriptionProvider` pomija wyłącznie `MissingResourceException` podczas odczytu zasobu, aby móc użyć fallbacku językowego. Nie rozszerzaj tego na ogólne wyciszanie wyjątków.

## Asynchroniczność i przepływ danych

- API persystencji używa `suspend` dla pojedynczych operacji i `Flow` dla obserwacji. `WorkoutRepositoryImpl` mapuje przepływy DAO przez `map`, a `AppSettingRepositoryImpl` wystawia przepływy DataStore i stosuje `distinctUntilChanged`.
- Utrzymuj konwersję danych przy granicy DAO/repozytorium; nie przekazuj encji Room do `:domain` ani warstwy prezentacji.
- `WorkoutRepositoryImpl` używa `withContext(Dispatchers.IO)` przy wybranych odczytach. Nie przenoś tej logiki do ViewModeli i nie dodawaj dyspozytora do wspólnego kodu bez uzasadnienia zgodnego z KMP.

## Testowanie

- W katalogu `data/src` nie ma obecnie źródeł testowych. Nową logikę mapperów, adapterów lub persystencji testuj zgodnie z zasadami testowania w głównym `AGENTS.md`; dla kodu wspólnego preferuj testy `commonTest` i testy `kotlin.test`.
- Moduł ma target JVM, więc po dodaniu testów sprawdź odpowiednie zadanie `:data:jvmTest`. Testy kodu `expect/actual` lub integracji Room uwzględniaj dla właściwych targetów, jeśli wymaga tego zmieniane zachowanie.
- Przy zmianie encji, konwerterów lub definicji bazy zachowaj aktualność eksportowanego schematu Room i postępuj zgodnie z nadrzędnymi instrukcjami migracji w głównym `AGENTS.md`.

## Zasady dodawania i zmiany kodu

1. Najpierw sprawdź właściwy kontrakt w `:domain` i istniejące implementacje/mappery w `:data`.
2. Dla zmiany persystencji przejrzyj DAO, encje, konwertery, transakcje i schemat Room; dla zmiany treningów-drzewa sprawdź oba kierunki mapowania.
3. Utrzymuj logikę współdzieloną w `commonMain`, a użycie API platformowego za istniejącym `expect`/`actual` lub kontraktem domenowym.
4. Zaktualizuj wyłącznie bezpośrednio zależne wiązania lub call site'y, zachowując granice modułów i zasady DI z głównego `AGENTS.md`.
5. Dodaj test regresyjny dla nowego lub zmienionego zachowania, w lokalizacji wskazanej w sekcji testów.

## Czego nie robić

- Nie umieszczaj Room, DataStore ani Compose Resources w `:domain` i nie uzależniaj `:domain` od `:data`.
- Nie przenoś logiki mapowania persystencji do UI ani nie pomijaj konwersji encja–domena.
- Nie zmieniaj kształtu drzewa treningu, bez uwzględnienia jego płaskiego zapisu w bazie i mapperów.
- Nie dodawaj Ktor, Retrofit ani nowej warstwy HTTP/API — obecnie jej tu nie ma, a główny `AGENTS.md` wymaga osobnego polecenia.
- Nie traktuj niezaimplementowanych metod `TODO()` w `WorkoutRepositoryImpl` jako wzorca ani gotowej funkcjonalności; przed użyciem sprawdź implementację.
- Nie wprowadzaj zmian schematu bazy bez uwzględnienia schematu eksportowanego i konsekwencji migracji.

## Przykłady do naśladowania

- `WorkoutRepositoryImpl` — implementacja kontraktu domenowego z DAO, mapperami i obserwowanymi `Flow` (uwaga: zawiera metody `TODO()`, które nie są wzorcem implementacyjnym).
- `AppSettingRepositoryImpl` — mapowanie preferencji DataStore na domenowy `UserProfile` oraz zapisywanie opcjonalnych ustawień.
- `WorkoutDao` — zapytania Room i transakcje łączące zapis encji treningu z elementami.
- `WorkoutFlatteningMapper` oraz `WorkoutEntityTreeBuilder` — wzajemnie powiązane mapowanie drzewa treningu do płaskiego modelu persystencji i z powrotem.
- `DatabaseFactory` i `DataStoreProvider` wraz z implementacjami w `androidMain`, `iosMain` i `jvmMain` — obsługa zależności platformowych w KMP.
- `ResourceExerciseDescriptionProvider` — odczyt zasobów ze wspólnego kodu i fallback językowy.

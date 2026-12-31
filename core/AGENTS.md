# Instrukcje dla modułu `:core`

## Rola i odpowiedzialność

`:core` udostępnia neutralne, niewielkie helpery i abstrakcje współdzielone przez `:domain`, `:data` i `:presentation`. Zawiera m.in. logowanie, wybrane informacje o platformie, porównywanie tekstu zależne od platformy, język systemowy, czas oraz funkcje kolekcji. Nie jest modułem UI, persystencji ani logiki konkretnej funkcji aplikacji.

## Struktura i konfiguracja

- `src/commonMain/kotlin/com/pl/myworkoutapp/core/` — wspólne kontrakty `expect` i implementacje Kotlin niezależne od platformy.
- `src/androidMain`, `src/iosMain`, `src/jvmMain` — implementacje `actual` dla Androida, iOS i JVM.
- `build.gradle.kts` konfiguruje Kotlin Multiplatform z targetami Android, `iosArm64`, `iosSimulatorArm64` i JVM. Moduł nie deklaruje zależności bibliotek ani platformowych zależności Compose.
- Obecnie nie ma katalogów źródeł testowych w `core/src`.

## Architektura i zależności

- Kierunek zależności modułów i zasady warstw opisuje nadrzędny `AGENTS.md`. `:core` jest neutralną zależnością wspólną; nie uzależniaj go od `:domain`, `:data`, `:presentation`, Android UI ani Compose.
- `:core` nie konfiguruje Koin i nie zawiera repozytoriów ani przypadków użycia. Dodawaj tu tylko API lub helpery, które mają uzasadnione zastosowanie współdzielone; nie przenoś tu kodu specyficznego dla jednej funkcji.
- Wspólny kod zależny od platformy opiera się na `expect`/`actual`: kontrakt deklaruj w `commonMain`, implementację umieszczaj w odpowiednich źródłach platformowych. Zachowaj kompletność implementacji dla wszystkich targetów z `core/build.gradle.kts`.
- Nie wprowadzaj wzorców ani podmodułów z innych projektów bez wymagania. Ten moduł jest pojedynczym `:core`, a nie strukturą `:core:domain`/`:core:data`.

## Konwencje implementacyjne i wzorce

- Używaj pakietu `com.pl.myworkoutapp.core`; wspólne API trafia do `commonMain`, a kod wymagający API platformowego pozostaje w `*Main`.
- `Log` jest `expect object` z metodami `e`, `d` i `i`; `actual` używa Android `android.util.Log`, iOS `NSLog` i JVM `java.util.logging`. Do logowania w innych modułach używaj tego współdzielonego API zgodnie z nadrzędnym `AGENTS.md`, zamiast dodawać kolejne mechanizmy.
- `Platform` jest wspólnym interfejsem (`name`, `isMobile()`), a `getPlatform()` ma implementacje Android, iOS i JVM. Zachowaj semantykę używaną przez konsumentów: Android i iOS są oznaczone jako mobile, JVM jako nie-mobile.
- `StringComparator` deklaruje wspólne `compare(a, b)`, a implementacje platformowe korzystają z lokalizowanych mechanizmów platformy (`Collator` na Android/JVM, `NSString.localizedCompare` na iOS). Nie zakładaj identycznego porządku sortowania między platformami.
- `getSystemLanguage()` jest `expect`/`actual`. Android i JVM zwracają język z domyślnego `Locale`; iOS pobiera kod języka z `NSLocale`, obniża wielkość liter i ogranicza wynik do dwóch znaków. Nie zakładaj, że implementacje zawsze zwracają pełny tag językowy.
- `currentTimeMilliseconds()` korzysta ze wspólnego `Clock.System` i zwraca epoch milliseconds. Używaj tej funkcji, gdy potrzebny jest zgodny między platformami znacznik czasu w milisekundach.
- `associateByUnique` i `safeCollectToMap` tworzą mapę z elementów i zgłaszają błąd przy powtórzonym kluczu; nie zastępuj ich wersją, która po cichu nadpisuje duplikaty, gdy unikalność jest wymagana.
- `exceptionToString()` zwraca komunikat wyjątku, w przeciwnym razie nazwę klasy jego przyczyny, a gdy jej brak — pusty tekst. Nie traktuj tej funkcji jako pełnego raportu diagnostycznego ani zamiennika logowania wyjątku.
- `Constants` zawiera nazwę pliku zdjęcia profilu oraz `DELETE_DB_ON_STARTUP` (obecnie `false`, oznaczone jako ustawienie deweloperskie). `AppBuildInfo` jest generowane przez zadanie `generateAppBuildInfo` w `core/build.gradle.kts`; udostępnia skrót commita i jego czas w formacie epoch seconds. W środowisku bez dostępnego Git używa wartości awaryjnych `nogit` i `0`. `ContentBytes` opakowuje `ByteArray`, a jego `toString()` ujawnia tylko rozmiar.

## Błędy i wyjątki

- W `:core` nie ma własnego typu błędu ani wrappera `Result`; helpery zgłaszające błąd używają `error` lub `require` dla powtórzonych kluczy.
- Nie dodawaj wyciszających fallbacków dla błędnych danych ani nie zamieniaj naruszenia niezmiennika na sukces. Zachowuj zrozumiały kontekst błędu.
- Stosuj nadrzędne instrukcje dotyczące logowania i propagowania `CancellationException`; ten moduł obecnie nie zawiera kodu korutynowego.

## Asynchroniczność i zarządzanie stanem

W aktualnym module nie ma użycia Coroutines, `Flow`, `StateFlow` ani `suspend`. Helpery są synchroniczne; nie dodawaj zależności od korutyn lub przepływów bez konkretnej potrzeby i zgodnej zmiany konfiguracji modułu.

## Testowanie

Nie ma obecnie testów ani katalogów `commonTest`/platformowych dla `:core`, a `core/build.gradle.kts` nie dodaje konfiguracji zależności testowych. Jeśli wprowadzasz nietrywialne zachowanie, dodaj test we właściwym wspólnym lub platformowym source secie KMP i najpierw sprawdź istniejącą konfigurację projektu; nie zakładaj, że konkretne biblioteki testowe są już dostępne w tym module.

## Zasady dodawania nowego kodu

1. Sprawdź, czy helper jest neutralny i współdzielony, czy powinien pozostać w module/warstwie, która go używa.
2. Dla kodu zależnego od platformy określ minimalny wspólny kontrakt, a implementacje dodaj dla wszystkich targetów modułu.
3. Utrzymuj implementacje `actual` zgodne semantycznie z kontraktem `commonMain`, uwzględniając różnice platform, takie jak lokalizowane porównanie tekstu i format kodu języka.
4. Nie dodawaj zależności Gradle, frameworków ani abstrakcji, jeśli prosta implementacja w Kotlinie lub istniejące API platformowe wystarczają.
5. Dodaj testy dla nowego zachowania, gdy projektowa konfiguracja testowa to umożliwia; nie zmieniaj przy tym niezwiązanej konfiguracji.

## Czego nie robić

- Nie umieszczaj w `:core` logiki biznesowej domeny, repozytoriów, dostępu do Room/DataStore, nawigacji, UI ani Compose.
- Nie odwołuj się do Android API z `commonMain`; używaj źródeł platformowych dla implementacji Android/iOS/JVM.
- Nie polegaj na dokładnie identycznym wyniku `StringComparator` ani formacie kodu języka na wszystkich platformach.
- Nie po cichu nadpisuj duplikatów w miejscach, w których używane są `associateByUnique` lub `safeCollectToMap`.
- Nie traktuj `exceptionToString()` jako pełnego stack trace. `AppBuildInfo` jest generowane podczas budowania i w środowisku bez Git może zawierać wartości awaryjne.
- Nie kopiuj z innych projektów zależności ani architektury, których nie ma w tym repozytorium.

## Przykłady istniejących implementacji

- `Log.kt` oraz `Log.android.kt`, `Log.ios.kt`, `Log.jvm.kt` — wspólne API logowania z implementacjami platformowymi.
- `Platform.kt` oraz `Platform.android.kt`, `Platform.ios.kt`, `Platform.jvm.kt` — wspólny kontrakt informacji o platformie i implementacje targetów.
- `StringComparator.kt` i implementacje platformowe — przykład umieszczenia zależnego od platformy zachowania lokalizacyjnego za wspólnym API.
- `getSystemLanguage.kt` wraz z implementacjami platformowymi — wspólny kontrakt dla informacji, której źródło zależy od systemu.
- `CollectionExtensions.kt` — jawne egzekwowanie unikalności kluczy zamiast cichego nadpisywania.
- `CurrentTimeMilliseconds.kt` — użycie wspólnego zegara Kotlin dla czasu w kodzie współdzielonym.

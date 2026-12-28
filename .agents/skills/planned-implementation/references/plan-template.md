# Plan: <krótki tytuł zadania>

- **Data:** YYYY-MM-DD
- **Status:** `DRAFT` <!-- DRAFT | APPROVED -->

## 1. Cel i kontekst
Krótki opis problemu lub funkcji oraz tego, jak wygląda obecne zachowanie.

## 2. Zakres
### W zakresie
- ...

### Poza zakresem (Non-goals)
- ...

## 3. Pliki do zmiany / utworzenia
| Plik | Zmiana | Powód |
|---|---|---|
| `path/to/File.kt` | modyfikacja / nowy | krótki opis |

## 4. Plan kroków implementacji
1. ...
2. ...
3. ...

## 5. Wpływ na architekturę i platformy
- **KMP (Android / iOS / JVM):** brak / opis (`expect`/`actual`, zasoby itp.)
- **Room / DataStore / migracje:** brak / opis
- **DI (Koin):** brak / opis
- **Zasoby EN / PL:** brak / lista kluczy stringów

## 6. Plan testów
- **Testy automatyczne (`commonTest`):** konkretne scenariusze i przypadki brzegowe.
- **Komendy weryfikacyjne:** `./gradlew :composeApp:jvmTest`, `./gradlew :androidApp:assembleDebug`.
- **Weryfikacja manualna:** konkretne kroki po uruchomieniu aplikacji.

## 7. Ryzyka i otwarte pytania
- [ ] Pytanie / ryzyko + proponowana domyślna decyzja.

## 8. Kryteria akceptacji
- [ ] ...
- [ ] Testy automatyczne i build Android przechodzą bez błędów.
- [ ] Code review nie wykazało blokerów.

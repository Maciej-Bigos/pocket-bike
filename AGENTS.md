# Kontekst projektu: Pocket Bike

## Struktura repozytorium
- `android/` — aplikacja mobilna (Kotlin, Jetpack Compose, Material 3, Kotlin DSL `build.gradle.kts`). Pakiet (`namespace` / `applicationId`): `com.example.pocketbike`.
- `supabase/` — migracje SQL i konfiguracja bazy (źródło prawdy dla backendu).
- `.github/workflows/deploy-supabase.yml` — automatyczny deploy migracji na `main` (flaga `--remote --yes`).
- `docs/figma/` — zrzuty ekranów PNG (m.in. `szczegoly_roweru.png`), `colors.txt` oraz ikony SVG w `docs/figma/icons/`.
- `docs/PROMPTS_LOG.md` — dziennik promptów i iteracji (aktualizowany po każdym etapie).

## Architektura i ograniczenia
- Język UI: polski (zgodny z makietami). Nazwy klas, funkcji i pól w kodzie: angielski.
- BRAK ekranu logowania, BRAK ekranu „MOJE KONTO” i BRAK Google Cloud / Google Sign-In.
- Zignoruj czerwoną ikonę profilu w prawym dolnym rogu makiet (m.in. `szczegoly_roweru.png`).
- Aplikacja startuje od razu na trasie `garage` (ekran `GARAŻ.`).
- Autoryzacja: cicha sesja anonimowa w tle (`auth.signInAnonymously()` przy pierwszym starcie, jeśli `currentSessionOrNull() == null`).
- Backend: wyłącznie Supabase (`supabase-kt`: `postgrest-kt`, `storage-kt`, `auth-kt` + `ktor-client-okhttp`, `coil-compose`, `navigation-compose`, `kotlinx-serialization-json`, plugin `kotlin-serialization`). Dobierz wersje kompatybilne z obecną wersją Kotlin/Gradle w `android/gradle/libs.versions.toml`.
- Sekrety: `SUPABASE_URL` i `SUPABASE_ANON_KEY` odczytuj wyłącznie z `android/local.properties` przez `BuildConfig` (włącz `buildFeatures { buildConfig = true }`). Nie wpisuj kluczy na sztywno w kodzie i nie commituj `local.properties`.
- Nie edytuj istniejących plików w `supabase/migrations/` (np. `20261215204614_init_pocket_bike_schema.sql`). Jeśli zajdzie potrzeba zmiany schematu, zaproponuj nową migrację i zapytaj przed jej utworzeniem.

## Schemat Supabase (nie zmieniaj bez uzgodnienia)
- `public.bikes` (`id`, `user_id`, `custom_name`, `brand`, `model`, `production_year`, `frame_size`, `wheel_size`, `frame_number`, `photo_path`, `created_at`)
- `public.repairs` (`id`, `bike_id`, `user_id`, `service_name`, `repair_date`, `description`, `created_at`)
- `public.invoices` (`id`, `bike_id`, `user_id`, `title`, `issue_date`, `invoice_number`, `pdf_path`, `created_at`)
- Storage (prywatne buckety, ścieżki `{user_id}/{uuid}.jpg` i `{user_id}/{uuid}.pdf`): `bike-photos`, `invoices-pdf`.

## Jakość, UX i prywatność
- Obsługuj w UI stany: ładowania, pustej listy oraz błędu sieci/operacji (z możliwością ponowienia i czytelnymi komunikatami po polsku).
- Waliduj formularze (pola wymagane, sensowny zakres `production_year`, weryfikacja typu pliku JPG/PDF przed uploadem).
- Daty zapisuj w bazie jako ISO `YYYY-MM-DD` (wybór przez `DatePickerDialog`), a w UI wyświetlaj czytelnie po polsku (np. `18 wrz 2025`).
- Zdjęcia przed wysłaniem do `bike-photos` zmniejsz/skompresuj.
- Przed usunięciem roweru, naprawy lub faktury pokaż okno potwierdzenia. Przy usuwaniu roweru lub faktury usuwaj również powiązane pliki z bucketów `bike-photos` i `invoices-pdf`.
- Używaj systemowych selektorów (`PickVisualMedia`, `OpenDocument`) — bez zbędnych uprawnień do pamięci zewnętrznej.

## Eksport książki serwisowej PDF (dopiero w Etapie 6)
- Żółty przycisk z ikoną PDF na ekranie `bike_details` (obok białego przycisku `Faktury`):
  - W Etapie 4 podepnij pod niego tymczasowy `Snackbar` (*„Eksport PDF będzie dostępny w Etapie 6”*).
  - W Etapie 6 zaimplementuj `BikePdfExporter`, który generuje jeden zbiorczy plik PDF (A4) dla wybranego roweru:
    1. Strona/y podsumowania (`android.graphics.pdf.PdfDocument`, pełna obsługa polskich znaków i zdjęcia z `bike-photos`): nazwa własna, marka, model, rok produkcji, rozmiar ramy, rozmiar kół, numer ramy, historia napraw (`repairs`) oraz spis dołączonych faktur (`invoices`). Brakujące pola wyświetl jako `—`.
    2. Kolejne strony (merge): oryginalne pliki PDF pobrane z prywatnego bucketu `invoices-pdf`, posortowane według `issue_date`.
- Preferowane podejście do łączenia: hybrydowe (`PdfDocument` do podsumowania + `PDFMergerUtility` z `com.tom-roush:pdfbox-android` do bezstratnego scalenia PDF-ów; przed użyciem wywołaj `PDFBoxResourceLoader.init(context)`). Dobierz stabilną, kompatybilną wersję biblioteki dopiero w Etapie 6.
- Plik tymczasowy zapisuj w `context.cacheDir/exports/` (czyść poprzednie eksporty przy tworzeniu nowego) i otwieraj/udostępniaj wyłącznie przez `FileProvider` (bez uprawnień do pamięci zewnętrznej).
- Obsłuż brak zdjęcia, brak napraw, brak faktur, błędy pobierania oraz uszkodzone/zaszyfrowane PDF-y (pomiń problematyczną fakturę i poinformuj użytkownika). Na czas generowania pokaż wskaźnik postępu i zablokuj podwójne kliknięcie.
- Przed otwarciem arkusza udostępniania wyświetl krótki komunikat przypominający, że wyeksportowany plik zawiera załączone faktury z danymi osobowymi.

## Plan pracy — dokładnie 6 etapów (6 commitów na gałęzi `dev`)
Po każdym etapie uruchom `.\gradlew assembleDebug` w katalogu `android/` i wypisz listę zmienionych plików oraz ewentualne problemy. Nie przechodź do kolejnego etapu bez wyraźnego polecenia.

1. **Etap 1 (22.12 — `chore:`):** Zależności Gradle (bez `pdfbox-android`), `BuildConfig`, uprawnienie `INTERNET`, ikony SVG → Vector Drawable, `Color.kt`/`Theme.kt`, `SupabaseModule`, `Models.kt`, szkielet `AppNavigation` (start: `garage`).
2. **Etap 2 (23.12 — `feat:`):** Cicha sesja anonimowa (`signInAnonymously()`), `GarageRepository`, ekran `GARAŻ.` (stany: ładowanie, pusta lista, błąd + ponów).
3. **Etap 3 (24.12 — `feat:`):** Ekran `DODAJ ROWER` (zdjęcie przez `PickVisualMedia`/aparat, kompresja, upload do `bike-photos`, walidacja, zapis w `bikes`).
4. **Etap 4 (25.12 — `feat:`):** Ekran `bike_details`, sekcja `Dane techniczne`, lista `Naprawy`, ekran `DODAJ NAPRAWĘ` (`DatePickerDialog` → `YYYY-MM-DD`, zapis w `repairs`), usuwanie roweru/naprawy z potwierdzeniem i czyszczeniem Storage, tymczasowy `Snackbar` pod żółtym przyciskiem PDF.
5. **Etap 5 (26.12 — `feat:`):** Ekrany `FAKTURY` i `DODAJ FAKTURĘ` (wybór PDF przez `OpenDocument`, upload do `invoices-pdf`, otwieranie przez `signed URL`, usuwanie faktury ze Storage).
6. **Etap 6 (27.12 — `feat:`):** `pdfbox-android` + `FileProvider` + `BikePdfExporter` (eksport i scalanie faktur pod żółtym przyciskiem PDF, obsługa błędów i prywatności) + dokumentacja (`README.md`, `android/local.properties.example`, finalny `docs/PROMPTS_LOG.md`).
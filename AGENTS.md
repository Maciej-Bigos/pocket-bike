# Kontekst projektu: Pocket Bike

## Struktura repozytorium
- `android/` — aplikacja mobilna (Kotlin, Jetpack Compose, Material 3, Kotlin DSL `build.gradle.kts`).
- `supabase/` — migracje SQL i konfiguracja bazy (źródło prawdy dla backendu).
- `.github/workflows/deploy-supabase.yml` — automatyczny deploy migracji na `main`.
- `docs/figma/` — zrzuty ekranów i ikony referencyjne z Figmy.

## Architektura i ograniczenia
- Język UI: polski (zgodny z makietami). Nazwy klas, funkcji i pól w kodzie: angielski.
- BRAK ekranu logowania, BRAK ekranu „MOJE KONTO” i BRAK Google Cloud / Google Sign-In.
- Aplikacja startuje od razu na ekranie `GARAŻ.`.
- Autoryzacja: cicha sesja anonimowa w tle (`auth.signInAnonymously()` przy pierwszym starcie, jeśli brak sesji).
- Backend: wyłącznie Supabase (`supabase-kt`: `postgrest-kt`, `storage-kt`, `auth-kt` + `ktor-client-okhttp`, `coil-compose`, `navigation-compose`, `kotlinx-serialization-json`). Dobierz wersje kompatybilne z obecną wersją Kotlin/Gradle w `android/gradle/libs.versions.toml`.
- Sekrety: `SUPABASE_URL` i `SUPABASE_ANON_KEY` odczytuj wyłącznie z `android/local.properties` przez `BuildConfig`. Nie wpisuj kluczy na sztywno w kodzie i nie commituj `local.properties`.

## Schemat Supabase (nie zmieniaj bez uzgodnienia)
- `public.bikes` (`id`, `user_id`, `custom_name`, `brand`, `model`, `production_year`, `frame_size`, `wheel_size`, `frame_number`, `photo_path`, `created_at`)
- `public.repairs` (`id`, `bike_id`, `user_id`, `service_name`, `repair_date`, `description`, `created_at`)
- `public.invoices` (`id`, `bike_id`, `user_id`, `title`, `issue_date`, `invoice_number`, `pdf_path`, `created_at`)
- Storage (prywatne buckety, ścieżki `{user_id}/{uuid}.jpg` i `{user_id}/{uuid}.pdf`): `bike-photos`, `invoices-pdf`.
- Nie edytuj istniejących plików w `supabase/migrations/`. Jeśli zajdzie potrzeba zmiany schematu, zaproponuj nową migrację i zapytaj przed jej utworzeniem.

## Sposób pracy
Buduj etapami — po każdym etapie skompiluj projekt w Gradle i pokaż krótkie podsumowanie zmian:
1. Zależności Gradle, `BuildConfig`, motyw z Figmy, `SupabaseModule`, modele danych, `AppNavigation`.
2. Cicha sesja anonimowa + ekran `GARAŻ.` (lista rowerów).
3. Ekran `DODAJ ROWER` (zdjęcie z galerii/aparatu -> Storage + zapis w `bikes`).
4. Ekran szczegółów roweru + `Dane techniczne` + lista `Naprawy`.
5. Ekran `DODAJ NAPRAWĘ` (DatePicker -> `YYYY-MM-DD`).
6. Ekran `FAKTURY` + `DODAJ FAKTURĘ` (wybór PDF -> Storage + otwieranie przez signed URL).
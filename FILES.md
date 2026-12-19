# فایل‌های تغییرکرده و جدید (آدرس از ریشه‌ی پروژه)

فایل‌ها را با همین آدرس‌ها روی پروژه کپی کنید (جایگزین فایل قبلی). فایل ZIP همین ساختار پوشه را دارد.

## جایگزین فایل‌های موجود (26)

- `app/build.gradle.kts` : وابستگی ML Kit و JUnit
- `app/src/main/java/com/cinema/MainActivity.kt` : مسیرهای جدید، نوار پایین، بنر آفلاین، راه‌اندازی I18n/تم/سابقه/علاقه‌مندی
- `app/src/main/java/com/cinema/data/AppPrefs.kt` : زبان برنامه، زبان ترجمه، پروفایل، ریست
- `app/src/main/java/com/cinema/data/api/TmdbApi.kt` : endpointهای جستجوی فیلم/سریال/فرد و فیلدهای نقش
- `app/src/main/java/com/cinema/data/api/TranslateApi.kt` : ترجمه به هر زبان
- `app/src/main/java/com/cinema/data/api/VidApiPlayer.kt` : ترتیب سرورها (سرور ۲ اول)
- `app/src/main/java/com/cinema/ui/components/GlassButtons.kt` : فقط جایگزینی Text مشترک (ترجمه‌ی زبان برنامه)
- `app/src/main/java/com/cinema/ui/components/GlassFeedback.kt` : Text مشترک + رنگ‌های تم
- `app/src/main/java/com/cinema/ui/components/GlassInputs.kt` : Text مشترک + رنگ‌های تم
- `app/src/main/java/com/cinema/ui/components/GlassSettings.kt` : Text مشترک + رنگ‌های تم
- `app/src/main/java/com/cinema/ui/components/GlassSurface.kt` : شیشه‌ها از تم انتخابی
- `app/src/main/java/com/cinema/ui/components/MediaCards.kt` : اندازه‌ی یکسان کاشی‌ها، کاشی دسته‌بندی
- `app/src/main/java/com/cinema/ui/components/MediaGrid.kt` : عرض یکسان کاشی‌ها
- `app/src/main/java/com/cinema/ui/components/MediaRails.kt` : دکمه‌ی «دیدن همه»
- `app/src/main/java/com/cinema/ui/components/SearchFilterSheet.kt` : فقط Text مشترک
- `app/src/main/java/com/cinema/ui/screens/CollectionScreen.kt` : فقط Text مشترک
- `app/src/main/java/com/cinema/ui/screens/DetailScreen.kt` : قلب علاقه‌مندی، زبان ترجمه‌ی توضیحات
- `app/src/main/java/com/cinema/ui/screens/DownloadSheet.kt` : رنگ‌های تم
- `app/src/main/java/com/cinema/ui/screens/HomeScreen.kt` : جستجوی جدید، ردیف‌ها، «ادامه تماشا»، حساب کاربری
- `app/src/main/java/com/cinema/ui/screens/PersonScreen.kt` : ترجمه‌ی بیوگرافی
- `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` : پخش‌کننده‌ی جدید، زیرنویس TSDB، ترجمه‌ی زنده، ادامه‌ی پخش، تایمر خواب
- `app/src/main/java/com/cinema/ui/screens/SettingsScreen.kt` : زبان، تم، حافظه، درباره، حساب
- `app/src/main/java/com/cinema/ui/theme/Color.kt` : رنگ‌ها از تم انتخابی
- `app/src/main/java/com/cinema/ui/theme/Theme.kt` : Material پویا، RTL/LTR، نوار وضعیت
- `app/src/main/java/com/cinema/viewmodel/DetailViewModel.kt` : زبان مقصد ترجمه
- `app/src/main/java/com/cinema/viewmodel/ExploreViewModel.kt` : جستجوی افراد/آثار، ردیف‌های شخصی

## فایل‌های جدید (25)

- `CHANGES.md` : فهرست تغییرات
- `app/src/main/java/com/cinema/data/DownloadsStorage.kt` : فهرست و حذف فایل‌های دانلودشده
- `app/src/main/java/com/cinema/data/Favorites.kt` : علاقه‌مندی‌ها
- `app/src/main/java/com/cinema/data/I18n.kt` : موتور زبان برنامه
- `app/src/main/java/com/cinema/data/NetworkMonitor.kt` : وضعیت اینترنت
- `app/src/main/java/com/cinema/data/UserProfile.kt` : داده‌ی حساب کاربری
- `app/src/main/java/com/cinema/data/WatchHistory.kt` : سابقه‌ی پخش
- `app/src/main/java/com/cinema/data/WatchProgress.kt` : ادامه‌ی پخش
- `app/src/main/java/com/cinema/data/api/LiveTranslation.kt` : ترجمه‌ی زنده‌ی زیرنویس (ML Kit)
- `app/src/main/java/com/cinema/data/api/SubtitleConverter.kt` : SRT/ASS به WebVTT
- `app/src/main/java/com/cinema/data/api/SubtitleTranslator.kt` : ترجمه‌ی متن
- `app/src/main/java/com/cinema/data/api/TsdbApi.kt` : زیرنویس از thesubtitledb
- `app/src/main/java/com/cinema/ui/components/BottomBar.kt` : نوار پایین
- `app/src/main/java/com/cinema/ui/components/I18nText.kt` : Text مشترک برای ترجمه
- `app/src/main/java/com/cinema/ui/components/PlayerWidgets.kt` : دکمه‌ی همبرگری و حلقه‌ی زمان
- `app/src/main/java/com/cinema/ui/components/TimeInput.kt` : پارس زمان دلخواه
- `app/src/main/java/com/cinema/ui/screens/AccountScreen.kt` : صفحه‌ی حساب
- `app/src/main/java/com/cinema/ui/screens/BrowseScreen.kt` : لیست کامل «دیدن همه»
- `app/src/main/java/com/cinema/ui/screens/DownloadsScreen.kt` : صفحه‌ی دانلودها
- `app/src/main/java/com/cinema/ui/screens/HistoryScreen.kt` : سابقه و علاقه‌مندی‌ها
- `app/src/main/java/com/cinema/ui/theme/AppTheme.kt` : چهار تم
- `app/src/main/java/com/cinema/viewmodel/BrowseViewModel.kt` : داده‌ی لیست‌های کامل
- `app/src/main/res/drawable-nodpi/app_logo.png` : آیکن برنامه برای صفحه‌ی اول
- `app/src/test/java/com/cinema/SubtitleConverterTest.kt` : تست واحد زیرنویس
- `app/src/test/java/com/cinema/TimeInputTest.kt` : تست واحد زمان

## Version 19 files
- NEW `app/src/main/java/com/cinema/ui/components/GlassServerSelector.kt` — reusable animated glass selector for playback sources.
- UPDATED `app/src/main/java/com/cinema/ui/screens/DetailScreen.kt` — uses the new selector while preserving existing source-selection behavior.

## Version 20 — files changed
- `app/src/main/java/com/cinema/ui/components/GlassServerSelector.kt` — responsive horizontal scrolling, selected styling, and accessibility semantics.
- `app/src/main/java/com/cinema/ui/screens/DetailScreen.kt` — glass source-selection panel and safe persisted-index clamping.
- `CHANGES.md` — version 20 notes.
- `FILES.md` — this file list.


## Version 21 — files changed
- UPDATED `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` — responsive centered playback settings panel, scrollable controls, close action, and glass-backed title/info label.
- UPDATED `CHANGES.md` — version 21 notes.
- UPDATED `FILES.md` — version 21 file list.


## Version 22
- Updated `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` with the playback-source indicator and always-available subtitle/audio menu entry.
- Updated `CHANGES.md` and `FILES.md`.

## Version 23 — files changed
- UPDATED `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` — live track counts, mobile-friendly horizontal chip rows, and a saved-subtitle count heading.
- UPDATED `CHANGES.md` — version 23 notes.
- UPDATED `FILES.md` — version 23 file list.


## Version 24 — files changed
- UPDATED `app/src/main/java/com/cinema/ui/components/MediaCards.kt` — subtle cinematic fade at the bottom of poster artwork.
- UPDATED `app/src/main/java/com/cinema/ui/screens/HomeScreen.kt` — refined gold-gradient home logo tile.
- UPDATED `CHANGES.md` and `FILES.md` — version 24 notes.


## Version 25
- `app/src/main/java/com/cinema/ui/screens/DetailScreen.kt` — compact responsive secondary actions for Download and Subtitle.
- `CHANGES.md` — version 25 notes.
- `FILES.md` — version 25 file list.


## Version 26 — files changed
- UPDATED `app/src/main/java/com/cinema/ui/screens/DetailScreen.kt` — shows the number of people in each cast/crew section.
- UPDATED `app/src/main/java/com/cinema/ui/components/MediaCards.kt` — adds a small gold accent to portrait cards.
- UPDATED `CHANGES.md` and `FILES.md`.


## Version 27 — files changed
- UPDATED `app/src/main/java/com/cinema/ui/screens/BrowseScreen.kt` — compact glass header, contextual helper label, and live result count.
- UPDATED `CHANGES.md` and `FILES.md`.

## Version 28
- `app/src/main/java/com/cinema/ui/screens/HomeScreen.kt` — added compact glass search-result summaries for title and people result views.
- `CHANGES.md` — version 28 notes.
- `FILES.md` — version 28 file list.

## Version 29 changed files
- `app/src/main/java/com/cinema/ui/screens/DownloadsScreen.kt` – downloads summary header and empty state polish.
- `CHANGES.md` – version 29 notes.
- `FILES.md` – version 29 file list.

## Version 30
- app/src/main/java/com/cinema/ui/screens/SettingsScreen.kt
- CHANGES.md
- FILES.md

## Version 31 — files changed
- UPDATED `app/src/main/java/com/cinema/ui/screens/SettingsScreen.kt` — added a local-only tracker configuration and enabled-provider summary; no connection test is implied.
- UPDATED `CHANGES.md` — version 31 notes.
- UPDATED `FILES.md` — version 31 file list.

## Version 32 — files changed
- UPDATED `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — merges new TSDB downloads with existing saved subtitles instead of overwriting the list; newest first, deduplicated, capped at 40 index entries.
- UPDATED `app/src/test/java/com/cinema/data/Api/SubtitleRepositoryTest.kt` — tests retention, ordering, deduplication, and maximum index size.
- UPDATED `CHANGES.md` and `FILES.md`.

## Version 33 — files changed
- UPDATED `app/src/main/java/com/cinema/ui/screens/DetailScreen.kt` — load saved subtitles when opening the sheet and refresh the full saved list after search/download.
- UPDATED `CHANGES.md` and `FILES.md`.


## Version 34 — files changed
- UPDATED `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — removes a selected subtitle from the current title's saved index and deletes its private file only when no other title references it.
- UPDATED `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` — confirmation dialog and delete control for saved subtitles.
- UPDATED `CHANGES.md` and `FILES.md`.


## Version 35 — files changed
- UPDATED `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` — adds language filters and a filtered-empty state for saved subtitles.
- UPDATED `CHANGES.md` and `FILES.md`.


## Version 36 — files changed
- UPDATED `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` — refreshes the complete saved subtitle library after a search/download.
- UPDATED `CHANGES.md` and `FILES.md`.

## Version 37 — files changed
- UPDATED `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` — readable language labels, hearing-impaired marker, and safe fallback for blank release names in saved subtitle entries and player track labels.
- UPDATED `CHANGES.md` and `FILES.md`.


## Version 38 — files changed
- UPDATED `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` — preferred-language-first ordering for the saved subtitle list, followed by non-HI and named-release entries.
- UPDATED `CHANGES.md` and `FILES.md`.


## Version 39 — files changed
- UPDATED `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — normalized language aliases in subtitle result ranking while preserving existing ranking preferences.
- UPDATED `app/src/test/java/com/cinema/data/Api/SubtitleRepositoryTest.kt` — added language-alias and blank-preference ranking tests.
- UPDATED `CHANGES.md` and `FILES.md`.


## Version 40 — files changed
- UPDATED `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt`
- UPDATED `app/src/main/java/com/cinema/ui/screens/DetailScreen.kt`
- UPDATED `app/src/test/java/com/cinema/data/Api/SubtitleRepositoryTest.kt`
- UPDATED `CHANGES.md` and `FILES.md`

## Version 41 — files changed
- UPDATED `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — avoids duplicate TSDB downloads and reuses validated cached WebVTT files.
- UPDATED `app/src/test/java/com/cinema/data/Api/SubtitleRepositoryTest.kt` — tests duplicate-ID filtering and cache validation.
- UPDATED `CHANGES.md` and `FILES.md`.


## Version 42 — files changed
- UPDATED `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — calculates TSDB subtitle storage usage and safely removes only unreferenced files inside the dedicated app-private directory.
- UPDATED `app/src/main/java/com/cinema/ui/screens/SettingsScreen.kt` — displays subtitle storage count/size and provides confirmation-protected orphan cleanup in Storage settings.
- UPDATED `CHANGES.md` and `FILES.md`.


## Version 43 — files changed
- UPDATED `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — writes downloaded WebVTT files through a validated temporary file before committing the final cache file.
- UPDATED `app/src/test/java/com/cinema/data/Api/SubtitleRepositoryTest.kt` — tests atomic subtitle file writing and rejection of invalid WebVTT content.
- UPDATED `CHANGES.md` and `FILES.md`.


## Version 44 — files changed
- UPDATED `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — protects active temporary downloads from cleanup, tightens WebVTT header validation, and safely replaces cache files without deleting a valid prior copy first.
- UPDATED `app/src/test/java/com/cinema/data/Api/SubtitleRepositoryTest.kt` — adds regression coverage for safe replacement, temporary-file exclusion, and exact WebVTT headers; clarifies provider-ID deduplication.
- UPDATED `CHANGES.md` and `FILES.md`.

# تغییرات این نسخه (فاز ۴ - زیرنویس) و مورد ۱۶

- data/api/TsdbApi.kt: جستجو و دانلود زیرنویس از thesubtitledb.org، کش در cacheDir/subs
- data/api/SubtitleConverter.kt: تبدیل SRT/ASS به WebVTT
- data/api/SubtitleTranslator.kt: ترجمه‌ی زیرنویس بلاک‌به‌بلاک با حفظ تایم‌کدها (اگر زبان انتخابی موجود نبود، از انگلیسی ترجمه می‌شود)
- ui/screens/PlayerScreen.kt: TSDB زیرنویس اصلی شد، Wyzie فقط پشتیبان است؛ ترجمه بلند در پس‌زمینه ادامه می‌یابد و دفعه‌ی بعد از کش بالا می‌آید
- data/api/VidApiPlayer.kt + ui/screens/DetailScreen.kt: سرور ۲ (vidfast) اول، سرور ۱ (Cinezo) دوم؛ دانلود همچنان روی Cinezo کار می‌کند

توجه: ساختار دقیق پاسخ API سایت TSDB در دسترس من نبود؛ پارسر در TsdbApi.kt چند نام فیلد را تحمل می‌کند.
اگر زیرنویس پیدا نشد، خروجی `https://api.thesubtitledb.org/v1/by-tmdb/movie/11836?lang=en` را برایم بفرست.

# فاز ۱ (پخش‌کننده + آیکن)

- ui/components/PlayerWidgets.kt: دکمه‌ی همبرگری انیمیشنی (تبدیل به ضربدر)، حلقه‌ی زمان (کشیدن/لمس برای جلو و عقب)، پارس زمان دلخواه
- ui/screens/PlayerScreen.kt:
  - تنها آیکن همیشه‌حاضر روی صفحه: قفل (بالا-چپ)
  - کنار قفل دکمه‌ی همبرگری؛ با زدنش: بازگشت، کیفیت/صدا/زیرنویس، سرعت، اندازه تصویر، تکرار، رفتن به زمان، تمام‌صفحه
  - نوار خطی زمان حذف شد؛ حلقه‌ی کوچک پایین-راست با زمان باقی‌مانده در مرکز
  - منوی کیفیت/صدا/زیرنویس کوچک شد (یک تب در هر لحظه) و زیر دکمه‌ی منو باز می‌شود
  - کیفیت (مثلاً 1080p) و حجم فایل بالا-راست (برای فایل محلی دقیق، برای استریم تخمینی با ~)
  - حالت تکرار (تکرار همین فیلم) و رفتن به زمان دلخواه (1:25:30 یا 45:10؛ عدد تنها = دقیقه)
- ui/screens/HomeScreen.kt + res/drawable-nodpi/app_logo.png: آیکن واقعی برنامه کنار نوشته‌ی Cinema

# فاز ۲ (تنظیمات و حساب کاربری)

- data/I18n.kt + ui/components/I18nText.kt: زبان کل برنامه (فارسی، English، العربية، Türkçe، Русский، Español، Français، Deutsch).
  همه‌ی `Text`های برنامه از یک Text مشترک رد می‌شوند؛ متن فارسی با ترجمه‌ی گوگل به زبان انتخابی ترجمه و روی گوشی ذخیره می‌شود. جهت صفحه (RTL/LTR) هم با زبان عوض می‌شود.
- data/DownloadsStorage.kt + SettingsScreen: «پاک کردن فیلم‌های دانلودشده» (تعداد و حجم را نشان می‌دهد، با تأیید پاک می‌کند)
- SettingsScreen: بخش «درباره» فقط نسخه‌ی Cinema؛ انتخاب «زبان برنامه» در صفحه‌ی زبان؛ کارت «حساب کاربری»
- ui/screens/AccountScreen.kt + data/UserProfile.kt: نام، دسته‌بندی‌های مورد علاقه، بازیگر مورد علاقه (جستجو در TMDB)
- HomeScreen: آیکن حساب کاربری و «سلام، نام»؛ ردیف‌های «پیشنهاد برای شما» (بر اساس دسته‌بندی‌ها و بازیگر) بالای صفحه‌ی اول

# فاز ۳ (جستجو، دسته‌بندی‌ها، کاشی‌ها، ترجمه)

- جستجو (ExploreViewModel / HomeScreen):
  - جستجوی فیلم و سریال با endpointهای مخصوص هر نوع (دیگر صفحه‌ها با نتیجه‌ی بقیه‌ی نوع‌ها نیمه‌خالی نمی‌شوند)
  - تب «بازیگران و کارگردانان» با جستجوی واقعی افراد و صفحه‌بندی
  - اگر متن جستجو اسم یک فرد مشخص باشد، آثار او نشان داده می‌شود با انتخاب «بازیگری / کارگردانی» (فقط نقش‌های واقعی؛ حضورهای talk-show و Self حذف می‌شوند؛ کارگردانی فقط job = Director)
  - هنگام جستجو، ردیف عنوان صفحه حذف می‌شود تا نتایج جا داشته باشند
- صفحه‌ی اول فیلم/سریال: دکمه‌های میان‌بر (۲۵۰ برتر، دسته‌بندی‌ها، کالکشن‌ها، امتیاز) و دکمه‌ی «دیدن همه» روی ردیف‌ها
  - BrowseScreen / BrowseViewModel: ۲۵۰ فیلم/سریال برتر، یک دسته‌بندی، بازه‌ی امتیاز (۹+ تا ۶+)، همه‌ی دسته‌ها، همه‌ی کالکشن‌ها
- کاشی‌ها: عرض کاشی در ردیف‌ها، گریدها و کارت بازیگران یکی شد و با «اندازه‌ی پوستر» در تنظیمات تغییر می‌کند
- ترجمه‌ی توضیحات: زبان مقصد از تنظیمات > زبان > «ترجمه‌ی توضیحات به»؛ دکمه‌ی ترجمه در صفحه‌ی فیلم/سریال و (جدید) بیوگرافی بازیگر/کارگردان

# فاز ۴ (دانلودها و سابقه)

- ui/components/BottomBar.kt + MainActivity: نوار پایین با سه گزینه (خانه، دانلودها، سابقه) روی سه صفحه‌ی اصلی؛ روی صفحه‌ی فیلم، پخش‌کننده و تنظیمات نمایش داده نمی‌شود
- ui/screens/DownloadsScreen.kt: دانلود در حال انجام (درصد، لغو) + فهرست فایل‌های دانلودشده (حجم و تاریخ)، پخش با لمس، حذف تکی و «پاک کردن همه»
- data/WatchHistory.kt + ui/screens/HistoryScreen.kt: هر بار «پخش» زده شود فیلم/سریال (با شماره‌ی فصل و قسمت) در سابقه ثبت می‌شود (حداکثر ۱۰۰ مورد)، لمس پوستر صفحه‌ی همان فیلم را باز می‌کند، دکمه‌ی «پاک کردن»

# فاز ۵ (تم‌ها)

- ui/theme/AppTheme.kt: چهار تم قابل انتخاب (تنظیمات > ظاهر > تم برنامه):
  - نیمه‌شب (پیش‌فرض): همان ظاهر قبلی
  - چین‌سامیت (templatemo 601): مشکی با نئون فیروزه‌ای و سرخابی
  - نکساورس (templatemo 603): شیشه‌ی کیهانی با بنفش، فیروزه‌ای و سرخابی
  - سلادون (templatemo 633): تم روشن با سبز یشمی و مرجانی
- همه‌ی رنگ‌های برنامه (Color.kt) و شیشه‌ها (GlassSurface.kt) از تم انتخابی خوانده می‌شوند و بدون راه‌اندازی دوباره عوض می‌شوند؛ رنگ نوار وضعیت/ناوبری هم با تم روشن/تیره تغییر می‌کند
- پخش‌کننده همیشه تیره است، حتی در تم روشن
- فونت‌های قالب‌ها (Outfit، Syne) استفاده نشدند، چون متن برنامه فارسی است

# مورد ۱۷ (ترجمه‌ی زنده‌ی زیرنویس، ترکیب دانلود + ترجمه‌ی فوری + ترجمه‌ی کامل در پس‌زمینه)

- data/api/LiveTranslation.kt: وقتی زیرنویس زبان انتخابی نیست و انگلیسی هست، خط‌های انگلیسی همان لحظه ترجمه می‌شوند.
  اول نزدیک‌ترین خط‌های بعد از لحظه‌ی فعلی (با جلو/عقب بردن هم خودکار همان‌جا ادامه می‌دهد)، بعد بقیه‌ی فیلم در پس‌زمینه.
  تا آماده شدن ترجمه‌ی هر خط، متن انگلیسی نمایش داده می‌شود. وقتی همه ترجمه شد، فایل کامل در کش ذخیره می‌شود و دفعه‌ی بعد آماده است.
  موتور: ML Kit روی خود گوشی (آفلاین، بدون محدودیت؛ مدل ~۳۰ مگابایت بار اول)؛ اگر مدل هنوز آماده نبود از ترجمه‌ی وب استفاده می‌شود.
- build.gradle.kts: وابستگی com.google.mlkit:translate:17.0.3
- TsdbApi.kt: خروجی حالا TsdbResult است (فایل‌های آماده + دسته‌ی ترجمه‌ی زنده)؛ دیگر صبر ۱۲ ثانیه‌ای برای ترجمه‌ی کامل لازم نیست
- PlayerScreen.kt: لایه‌ی نمایش زیرنویس ترجمه‌شده (زیر کنترل‌ها)، و گزینه‌ی «ترجمه خودکار زنده» با درصد پیشرفت در تب زیرنویس

# بازبینی نهایی

- بررسی ایستای کل پروژه (ایمپورت‌ها، آیکن‌ها، نام‌ها و امضای توابع) و رفع موارد پیدا‌شده
- ادامه‌ی پخش: هر فیلم/قسمت از جایی که آخرین بار متوقف شده ادامه پیدا می‌کند (ui/screens/PlayerScreen.kt + data/WatchProgress.kt).
  هر ۱۰ ثانیه و هنگام خروج ذخیره می‌شود؛ کمتر از ۳۰ ثانیه از ابتدا یا ۹۰ ثانیه مانده به پایان یعنی «تمام شده» و از اول پخش می‌شود.
- ردیف «ادامه تماشا» بالای صفحه‌ی اول (از روی سابقه، جدا برای فیلم و سریال)
- رفع فاصله‌ی منفی بین دایره‌های رنگ در انتخاب تم

# ارتقای نهایی

- علاقه‌مندی‌ها: قلب بالا-راست صفحه‌ی فیلم/سریال؛ فهرستش در صفحه‌ی «سابقه» (تب «علاقه‌مندی‌ها») (data/Favorites.kt)
- بنر «اتصال به اینترنت برقرار نیست» بالای برنامه (data/NetworkMonitor.kt + MainActivity.kt)
- تایمر خواب در منوی پخش‌کننده: ۱۵ / ۳۰ / ۶۰ دقیقه، بعد پخش متوقف می‌شود
- لاگ عیب‌یابی زیرنویس: `adb logcat -s CinemaSubs` اگر پاسخ TSDB خوانده نشود، ابتدای پاسخ واقعی را چاپ می‌کند
- تست‌های واحد برای تبدیل زیرنویس (SRT/ASS/VTT) و زمان دلخواه (app/src/test)؛ اجرا: ./gradlew testDebugUnitTest


## Direct-client UI update
- Added a reusable animated gold Internal / Global selector.
- Replaced the Global home header's static Internal chip with the selector.
- Added the same selector to the Internal catalogue header while preserving the library shortcut.
- Documented that Cinema does not require its own backend server; configured APIs are called directly by the Android app.

## Version 19 — Glass playback source selector
- Added `GlassServerSelector`, an animated compact glass-style selector for playback sources.
- Replaced the plain source chips on the movie/episode detail screen with the new selector.
- Kept the existing source indices, saved playback-source preference, torrent action, and playback callbacks unchanged.
- No backend, proxy, or server dependency was introduced.

## Version 20 — Responsive Glass Server Picker
- Reworked the playback source selector into a horizontally scrollable glass-chip row for narrow phone screens.
- Added a clear selected-state checkmark, stronger gold contrast, and radio-button accessibility semantics.
- Placed source selection inside a dedicated glass panel with the currently selected source label.
- Clamped the persisted source index to a valid range to prevent invalid negative selections.
- Kept playback URL generation, source ordering, torrent behavior, subtitle flow, and the existing player callback unchanged.


## Version 21 — Responsive glass player controls
- Repositioned the audio / subtitle / quality panel as a centered, mobile-friendly glass dialog with a wider maximum width and a scrollable content area.
- Added a clear close action to the playback settings panel while keeping outside-tap dismissal.
- Added a subtle glass backing to the playback title and stream-information label for better contrast over bright scenes.
- Preserved the existing ExoPlayer track selection, quality override, subtitle search/download, subtitle delay, and playback behavior.
- Quality options remain limited to actual video tracks exposed by the current stream; no fake quality choices were added.


## Version 22 – Player source indicator and subtitle access
- Added a compact Internal/Global source indicator to the player title panel.
- Kept the audio/subtitle panel accessible even when the current stream has no embedded tracks, so users can still search for and add external subtitles.
- Playback and stream selection logic were not changed.

## Version 23 — Responsive track and subtitle controls
- Added live track counts to the Quality, Audio, and Subtitle tabs so users can see which track types the current stream actually exposes.
- Made the settings tabs, preferred subtitle-language chips, and subtitle-delay chips horizontally scrollable on narrow screens instead of allowing them to overflow.
- Added a clear count heading for subtitles already downloaded and saved on the device.
- Kept TSDB lookup, offline subtitle caching, track selection, and playback behavior unchanged.


## Version 24 — Cinematic home polish
- Added a subtle bottom gradient to poster artwork to give rails a more cinematic finish and improve contrast near the lower edge.
- Refined the home logo tile with a restrained gold gradient and border to better match Cinema's glass-and-gold identity.
- Kept poster sizing/cropping, ratings, navigation, search, API calls, and playback behavior unchanged.


## Version 25 — Detail actions layout
- DetailScreen: grouped the Download and Subtitle actions into an equal-width, side-by-side glass action row.
- Subtitle action now uses the Translate icon; existing download/subtitle callbacks and sheet behavior are unchanged.


## Version 26 — Cast and crew presentation
- Added a compact count chip to the Directors/Creators and Cast section headers on the detail screen.
- Added a restrained gold portrait accent to people cards to better connect cast and crew rails to Cinema's visual identity.
- Kept person navigation, credit data, list contents, and recommendation behavior unchanged.



## Version 27 — Browse header polish
- Reworked the Browse/See All screen header into a compact subtle-glass panel with a clearer title hierarchy.
- Added context-aware helper text and a live result count when browse results are available.
- Kept browse categories, pagination, collection navigation, and data loading behavior unchanged.

## Version 28 — Search results polish
- Added a compact glass summary above search results for title and people searches.
- Shows the number of currently loaded results and a searching state when the first page is loading.
- Kept search scopes, filters, pagination, result cards, and ViewModel behavior unchanged.

## Version 29 – Downloads library polish
- Reworked the downloads header into a compact glass summary panel.
- Added saved-file count, locally stored size, and active/queued task count.
- Refined the empty-library message.
- Preserved HLS, torrent, Android DownloadManager, queue, playback, and deletion behavior.

## Version 30 – Settings hub polish
- Added a concise settings introduction.
- Added a trailing navigation indicator to settings category cards.
- Allowed category summaries to wrap to two lines for better readability on narrow screens.
- No settings behavior or preference storage was changed.

## Version 31 – Torrent source status overview
- Added a settings summary showing how many of the three personal tracker connections have both a URL and credential configured.
- Added the count of enabled search providers.
- Clearly labels these values as local configuration only; no remote reachability or successful authentication is claimed.
- Kept tracker credentials, HTTPS validation, provider order, enable/disable controls, and search behavior unchanged.

## Version 32 – Subtitle library retention
- Fixed subtitle-library persistence so a new TSDB search no longer replaces previously downloaded subtitles for the same movie or episode.
- Newly downloaded subtitles appear first; duplicate local-file entries are removed.
- Capped each title's saved-subtitle index at 40 entries to keep local preference storage bounded; subtitle files themselves remain in app-private storage.
- Added unit tests for retention, ordering, deduplication, and the index limit.

## Version 33 — Saved subtitles visible in the detail sheet
- The subtitle sheet now loads previously downloaded subtitles when opened for the selected movie or TV episode.
- After a new TSDB search/download, the sheet refreshes from the persistent saved library instead of showing only the latest batch.
- Uses the same TMDB-or-release-name identity for opening, searching, and reading saved subtitles; no playback or download format behavior changed.


## Version 34 — saved subtitle removal
- `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — added safe removal of one saved subtitle entry; validates that the file is inside the app-private TSDB subtitle directory and preserves shared files still referenced by another title.
- `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` — added a confirmation action beside each saved subtitle and refreshes the visible list after removal.


## Version 35 — saved subtitle language filters
- PlayerScreen: added compact filters for all, Persian, English, and other languages in the saved TSDB subtitle list.
- Added an empty-state message when the selected language has no saved subtitles.
- Filtering is presentation-only; saved files, download order, playback selection, and deletion behavior remain unchanged.


## Version 36 — subtitle library refresh
- `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` — after a TSDB search, reloads the complete persisted subtitle index instead of showing only the latest search batch; older saved subtitles remain visible and the empty-result message distinguishes “no new result” from an empty library.
- `CHANGES.md` and `FILES.md` — version 36 notes.
- Validation: source-level change only; Android build and device playback were not run.

## Version 37 — subtitle metadata labels
- `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` — normalizes common ISO language codes into readable native-language labels in the saved subtitle list and player track label (for example `fa`/`fas`/`per` → فارسی and `en`/`eng` → English).
- Saved subtitles marked as hearing-impaired now show an explicit `HI`/ناشنوایان marker; blank release names use a readable fallback.
- No download, persistence, filtering, deletion, or playback-selection behavior was changed.
- Validation: source-level change only; Android build and device playback were not run.


## Version 38 — preferred subtitle ordering
- `app/src/main/java/com/cinema/ui/screens/PlayerScreen.kt` — sorts the currently visible saved-subtitle list with the selected preferred language first, then non-HI entries, then entries with a release label. Existing newest-first persistence order is retained for entries tied on these criteria.
- Filtering, saved files, download order, deletion, and playback selection behavior are unchanged.
- Validation: source-level change only; Android build and device playback were not run.


## Version 39 — subtitle search relevance ranking
- `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — normalizes common ISO-639 two/three-letter aliases (including `fa`/`fas`/`per` and `en`/`eng`) before preferred-language ranking; preserves player-format preference, HI preference, and original provider order for ties.
- `app/src/test/java/com/cinema/data/Api/SubtitleRepositoryTest.kt` — adds coverage for language aliases and empty preferred-language behavior.
- Search endpoints, download limits, saved-library persistence, and playback behavior are unchanged.
- Validation: source-level change; Android unit tests/build were not run.


## Version 40 — files changed
- UPDATED `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — adds optional release-name similarity scoring and uses it as a tie-breaker after preferred language and player format.
- UPDATED `app/src/main/java/com/cinema/ui/screens/DetailScreen.kt` — passes the movie title or TV title plus season/episode as the release hint for TSDB ranking.
- UPDATED `app/src/test/java/com/cinema/data/Api/SubtitleRepositoryTest.kt` — adds tests for title/release matching and ignored generic quality/codec tokens.
- UPDATED `CHANGES.md` and `FILES.md`.

## Version 41 — TSDB duplicate-download protection
- `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — removes repeated provider entries by subtitle ID before downloading; reuses an existing non-empty cached WebVTT file instead of downloading the same subtitle again; invalid cached files are discarded and fetched again.
- `app/src/test/java/com/cinema/data/Api/SubtitleRepositoryTest.kt` — adds tests for duplicate provider IDs and cached WebVTT validation.
- Existing saved-library merging, ranking, and player behavior remain unchanged.


## Version 42 — subtitle storage management
- `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — adds storage statistics for the app-private TSDB subtitle directory and identifies files that are not referenced by any saved-title index. Adds a guarded cleanup operation that deletes only unreferenced regular files inside that directory.
- `app/src/main/java/com/cinema/ui/screens/SettingsScreen.kt` — adds subtitle storage usage and a confirmation-protected cleanup action under Settings → Storage. The UI refreshes the usage summary after cleanup.
- Saved subtitle entries and files referenced by any title are preserved; no broad cache or download deletion is performed.
- Validation: ZIP integrity and source inspection completed; Android build and device tests were not run.


## Version 43 — subtitle storage integration hardening
- `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — subtitle downloads are now written to a temporary file in the same private directory, checked for a WebVTT header, and renamed into the final cache path only after the complete content is ready. Failed writes leave no partial final subtitle.
- `app/src/test/java/com/cinema/data/Api/SubtitleRepositoryTest.kt` — adds coverage for rejecting invalid content and confirming that only a complete WebVTT file is committed.
- Existing TSDB ranking, duplicate avoidance, saved-library indexes, cleanup boundaries, and player behavior remain unchanged.
- Validation: source inspection and ZIP integrity completed; Android build and device tests were not run.


## Version 44 — subtitle final hardening
- `app/src/main/java/com/cinema/data/api/SubtitleRepository.kt` — temporary in-progress `.tmp` files are excluded from storage statistics and orphan cleanup so a cleanup action cannot remove an active download. WebVTT validation now requires an exact first-line header (allowing a UTF-8 BOM), rather than accepting strings that merely begin with `WEBVTT`.
- The atomic writer now uses a unique temporary file and replaces the destination with an atomic move when supported, falling back to a replacement move without deleting the previous valid file first.
- `app/src/test/java/com/cinema/data/Api/SubtitleRepositoryTest.kt` — adds regression tests for preserving a valid cached subtitle after a failed replacement, temporary-file cleanup exclusion, and strict WebVTT header validation; clarifies that provider deduplication is by unique subtitle ID.
- Final source review completed. Android Gradle build and device tests could not be run in this environment because neither a Gradle executable nor the Gradle wrapper script/JAR is present in the project.


## Version 45 — CinePro Core OMSS connector
- Added configurable private CinePro Core base URL in Playback settings.
- Added OMSS movie and TV episode source resolution and provider/quality picker.
- Added configured-host allowlisting for the returned backend proxy URLs.
- Preserved the five existing embed servers and torrent option; CinePro Core is an additional option.
- The VidSrc Playwright runtime is not bundled into the Android app; Cinema connects to its separately hosted HTTP API.

- Added optional VidSrc Playwright service connector (`/extract`) with eight-domain result picker.
- Added separate VidSrc Scraper endpoint setting and connection test.
- Added bounded trusted-host handling for HLS URLs returned by the configured private scraper.
- Migrated the previous Torrent selection index safely after inserting two new source options.

- Added Persian setup guide for both self-hosted backends and provider inventories.


## Version 46 — one on-device HLS provider
- Added `CineSuClient.kt`: builds CineSu movie and TV HLS manifest URLs directly in Android; no Node.js/Chromium backend is needed for this source.
- Added CineSu to the playback source picker while preserving all existing source indices; saved Torrent selections are migrated from index 7 to 8.
- Added CineSu to the player URL allowlist, supplied its root Referer, and route its `.m3u8` manifest directly to Media3 instead of treating it as an embed page.
- Added unit tests for movie/TV URL construction and invalid input rejection.
- Included the upstream PolyForm Noncommercial license and required copyright notice for the adapted CinePro Core URL pattern.
- Other CinePro providers remain backend-dependent where their source implementations require proxying, server-side headers, encrypted response handling, or browser automation; they are not falsely marked as APK-native.


## Cinema v47 — Native VidApi + Kotlin build fixes

- Added a direct Android VidApi stream resolver for movie and TV requests.
- Added provider request headers to Media3 playback requests for VidApi streams and HLS child requests.
- Added VidApi to the source picker without requiring CinePro Core/Node.js.
- Fixed missing Compose `height` import and removed the invalid explicit `weight` import.
- Fixed the trailing-lambda call to `GlassIconButton` by naming `onClick`.
- Live provider availability and device playback still require external testing.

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

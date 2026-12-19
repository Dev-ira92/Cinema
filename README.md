# Cinema

Android (Kotlin + Jetpack Compose) client for the VidAPI catalog, TMDB, AniList and the Cinezo player.

## Design: Premium Liquid Glass
- `ui/components/ServerModeSwitch.kt` provides the animated gold Internal / Global selector used in the two catalogue headers.

The whole UI uses one design system (`app/src/main/java/com/cinema/ui`):

| Path | Content |
|---|---|
| `ui/theme/Color.kt` | Palette: midnight black, electric violet, cyan, soft gold, status colours |
| `ui/theme/Dimens.kt` | Spacing scale, one family of corner shapes, touch/content sizes |
| `ui/theme/Theme.kt` | Material 3 theme, type scale, RTL (Persian-first) |
| `ui/components/GlassSurface.kt` | Glass modifier, `GlassPanel`, `CinemaBackdrop`, press animation |
| `ui/components/GlassButtons.kt` | `GlassButton`, `GlassIconButton`, `GlassChip` |
| `ui/components/GlassInputs.kt` | `GlassSearchBar`, `GlassSegmentedControl`, `GlassStepper`, `GlassSwitch` |
| `ui/components/GlassFeedback.kt` | Skeleton/shimmer, `GlassLoading`, `GlassErrorPanel`, `GlassEmptyState`, `GlassDialog`, `GlassBottomSheet` |
| `ui/components/GlassSettings.kt` | `GlassSettingsRow`, groups, option rows |
| `ui/components/MediaCards.kt` | `GlassPosterCard`, `GlassRatingBadge`, `GlassPersonCard`, `GlassSectionHeader` |
| `ui/components/MediaGrid.kt` | One responsive grid for every poster list |

Glass is built from translucent gradient fills, a fine light border and soft glow.
Real backdrop blur is not used on panels (Compose has no cheap backdrop blur); `Modifier.blur`
is used only on the Anime hero image and is a no-op below Android 12.

## Home, search and recommendations

- Home shows curated TMDB rails (trending, popular, top rated, now playing/upcoming, on the air), TMDB collections
  (Harry Potter, Star Wars…) and AniList rails for anime. Logic: `viewmodel/ExploreViewModel.kt`.
- Search understands plain words plus genre, year and country in one phrase (e.g. `اکشن 2019 کره`),
  finds people (open their filmography), and has a filter sheet (type, genre, year, country, rating, sort).
- The detail page shows recommended / similar titles.
- Settings is a hub of category pages: Language, Playback, Appearance, Storage, About.

## Data

- Catalog: `https://vidapi.ru/movies|tvshows/latest/page-N.json`
- Details / people: TMDB. The TMDB key is fixed at build time (`BuildConfig.TMDB_DEFAULT_KEY`,
  override with the `TMDB_API_KEY` Gradle property or environment variable). It is not editable in the app.
- Anime: AniList. Search: IMDb suggestion endpoint. Player: Cinezo embed, extracted and played with Media3/ExoPlayer.

## Build

```
gradle :app:assembleDebug
```

CI: `.github/workflows/android-build.yml` (Java 17, Gradle 8.7, compileSdk 35).


## Network architecture

Cinema is an Android client. Catalogue and metadata requests are made directly from the app to their configured HTTPS APIs; the project does not require a Cinema-owned VPS, Docker host, or Cloudflare Worker. Playback is handed directly to the in-app player or the selected provider's supported player URL. Third-party APIs may still change, rate-limit, or require their own credentials and permissions.

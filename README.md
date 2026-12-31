# OnStream TV (Android / Jetpack Compose)

A native Android Kotlin + Jetpack Compose rewrite of the OnStream TV streaming UI, supporting both compact mobile screens and 10-foot TV / tablet layouts.

## Ported & Implemented Features
- **Theme & Typography**: Dark cinematic palette (`#121318` background, `#DCFC35` neon lime accent, `#2B2D37` card backing, `#3E4150` stroke) with bundled Outfit and Plus Jakarta Sans fonts.
- **Adaptive Navigation**: Collapsible focus-aware sidebar rail on wide/TV screens (`>= 600dp`) and Material 3 bottom navigation bar on compact screens.
- **Home Screen**: Full-bleed Hero Banner with backdrop scrim, rating, year, quality badge, overview, Watch Now & + My List actions, and horizontal media rails (`Trending Now`, `Blockbuster Movies`, `Popular TV Series`, `Sci-Fi & Fantasy`, `Action & Thriller`, `Critically Acclaimed`).
- **Movies & TV Series Catalogs**: Dedicated filtered catalog screens with spotlight hero and genre filter chips.
- **Search & Genres**: Live search across titles, genres, directors, and cast, plus interactive genre tile browsing.
- **My List**: Persistent in-memory watchlist toggle across Hero Banner and Detail Screen.
- **Media Details & Episodes**: Rich detail view with synopsis, director/cast info, and season/episode browser for TV series.
- **Video Playback**: Native Media3 `ExoPlayer` full-screen player with play/pause, 10s seek controls, scrub bar, and quality indicator.

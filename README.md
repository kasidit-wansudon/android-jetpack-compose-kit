# android-jetpack-compose-kit

Android Jetpack Compose component library using Material3, custom theme system, animations, and accessibility-first design.

## Components
- Button (filled, outlined, text, icon, FAB)
- TextField with validation states
- TopAppBar, BottomNavigationBar
- Card, Dialog, BottomSheet
- SnackBar / Toast
- LazyColumn data list
- SwipeToReveal actions
- Shimmer loading skeleton
- Chart composables (line, bar, pie)

## Tech Stack
- Kotlin 1.9+
- Android API 26+
- Compose BOM 2024.05
- Material3
- Compose Animation
- Compose Navigation 2.7

## Database Schema

```sql
CREATE TABLE theme_preferences (
  id          INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
  user_id     TEXT NOT NULL UNIQUE,
  color_seed  TEXT NOT NULL DEFAULT '#6750A4',
  is_dark     INTEGER NOT NULL DEFAULT 0,
  font_scale  REAL NOT NULL DEFAULT 1.0,
  updated_at  INTEGER NOT NULL
);
```

## API Reference

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET  | /api/v1/themes | Get available themes |
| POST | /api/v1/themes/user | Save user theme preference |
| GET  | /api/v1/components | List component catalog |

## Quick Start
```bash
./init.sh
# Open in Android Studio
```

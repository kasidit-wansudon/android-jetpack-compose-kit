# android-jetpack-compose-kit

What Material 3 for Jetpack Compose leaves out: a whole color scheme from one color, forms that complain
at the right moment, rows that can be swiped aside, loading placeholders, and small charts.

Buttons, dialogs, sheets, app bars and snackbars are not here. Material has them, and inside `KitTheme`
they already have the right colors.

| | |
|---|---|
| <img src="docs/light.png" width="280" alt="Catalog in the light theme"> | <img src="docs/dark.png" width="280" alt="Catalog in the dark theme"> |

## Look at it

Needs JDK 17 or newer, the Android SDK with platform 36 (`ANDROID_HOME` set) and an emulator or phone
with Android 8 or newer.

```bash
./gradlew :catalog:installDebug
adb shell am start -n com.oakstack.composekit.catalog/.CatalogActivity
```

The catalog is [one file](catalog/src/main/kotlin/com/oakstack/composekit/catalog/CatalogActivity.kt)
and uses every part of the kit. To use the kit elsewhere, copy the `composekit` module into the project;
it is not published to a repository.

## Theme

```kotlin
val store = ThemeStore(context)
val preferences by remember { store.watch(userId) }.collectAsState(store.load(userId))

KitTheme(preferences) { App() }

store.save(userId, preferences.copy(seed = Color(0xFF00695C), mode = ThemeMode.Dark, fontScale = 1.2f))
```

Pass `ThemeStore(context, default = …)` the colors of your brand for users who have not chosen yet.

The scheme works with any seed, also with black, white or neon yellow. Every shade is chosen by its
lightness, not by its place on a color wheel, so text keeps a contrast of 4.5:1 on its background. The
tests check that for 219 seeds in light and dark. The font size is multiplied with the one the user has
set in the system, it does not replace it.

## Forms

```kotlin
val form = rememberFormState()
val email = rememberFieldState(required("Enter your address"), matches(Regex(".+@.+"), "Needs an @"))
val name = rememberFieldState(required("Choose a name"), remoteCheck = { api.whyNotAvailable(it) })

KitTextField(email, "Email", form = form)
KitTextField(name, "User name", form = form)
Button(onClick = { scope.launch { if (form.submit()) save(email.text, name.text) } }) { Text("Save") }
```

- A message appears when the user leaves the field, not at the first letter, and goes as soon as the
  mistake is corrected.
- `submit()` shows all mistakes and puts the cursor into the first wrong field.
- `remoteCheck` waits for a pause in typing and lets the text pass when it throws an `IOException`. An answer for an older text is never shown under a newer one.
- Text and messages survive rotation and the death of the process. Do not use a field for passwords for
  that reason: the text ends up in the saved state.

## Rows, placeholders, charts

```kotlin
SwipeToReveal(listOf(RevealAction("Delete", red, white) { delete(item) }), group = group) { Row(item) }

Text(order?.title ?: "A usual title", Modifier.skeleton(loading = order == null))

LineChart(labels = days, series = listOf(Series("Pool", listOf(27.5f, null, 28.6f))))
BarChart(labels = months, series = listOf(Series("Boxes", listOf(120f, -40f))))
DonutChart(listOf(Slice("Eat in", 62f), Slice("Take away", 31f)))
```

- **Rows:** one `RevealGroup` per list keeps at most one row open. TalkBack offers the same actions in
  its menu without swiping.
- **Placeholders:** the light is one band across the window, not one per element. It only redraws and
  stands still when animations are switched off.
- **Charts:** a missing value is a gap, not a zero. Bars start at zero. Every value can be tapped and is
  read out by a screen reader. Percentages add up to 100.
- Everything is mirrored in right-to-left languages.

## Tests

```bash
./gradlew build
```

They run on the computer with Robolectric, partly by looking at the drawn pixels. The catalog was also
used on an emulator with Android 17, where the pictures above come from. TalkBack itself has not been
tried, only the information it gets is tested.

## Limits

- Charts are for up to about 30 labels: no zooming, no scrolling, six colors before they repeat.
- Fields are single-line. `submit()` knows the fields that are on the screen, in the order in which they
  appeared there: a form belongs into a `Column`, not into a `LazyColumn`.
- `compileSdk` is 36. Newer Compose versions need 37, so the BOM stays at 2026.06.01 for now.
- `ThemeStore` keeps preferences on the device; it does not send them anywhere.

## License

MIT, see [LICENSE](LICENSE).

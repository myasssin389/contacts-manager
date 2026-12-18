# flutter_contacts: the Flutter part of Phase 2

This folder is a separate Flutter app ("Flutter as an outside project" in the Phase 2 rubric).
It has every feature of the Android contacts app except the AI assistant:

- Add, edit and delete contacts with name, phone, email, city, **birthday**, **photo** and **group**
- Groups: Family, Work, University, Other (or none), shown in the list and on the details page
- Search by name or phone, with the **last five searches** shown under the empty search box
  (tap one to run it again, X to remove it, "Clear all")
- **A–Z / Z–A** sort and the recent searches remembered between launches, a **Favorites** filter
- Details page with **Call, SMS, Email, Map and Share** (Email and Map are greyed out when empty)
- **Share text from another app** to "Contacts (Flutter)" to start a new contact with the name,
  phone and email found in it
- Validated form (same rules as the Android app, plus no duplicate phone numbers); a birthday cannot
  be in the future; leaving a changed form asks first
- Old photo files are deleted when a photo is replaced or removed, or its contact is deleted
- Material 3 with dark mode; landscape and tablets show the list as a grid, the form and details
  stay 600 wide in the middle

| Android app (Kotlin) | Flutter app (Dart) |
|---|---|
| `Contact` Room entity | `lib/models/contact.dart` |
| `Group` table (seeded with 4 groups) | `lib/models/group.dart` (the same 4 groups and ids) |
| `ContactsRepository` + ViewModel | `ContactBook` (a `ChangeNotifier`) in `lib/data/contact_store.dart` |
| Room | `SharedPrefsContactStore` (JSON in `shared_preferences`) |
| `SettingsRepository` (DataStore) | `AppSettings` in `lib/data/app_settings.dart` |
| `ContactValidator` + `TextPatterns` | `lib/validation.dart` (the same regular expressions) |
| `SharedTextParser` | `lib/shared_text_parser.dart` |
| `ContactIntents` (dial, SMS, email, map, share) | `lib/services.dart`: `url_launcher` with `tel:`, `sms:`, `mailto:`, `geo:`, and `share_plus` |
| `PhotoPicker` (PickVisualMedia, copy to `filesDir/photos`) | `pickAndCopyPhoto` in `lib/services.dart` (`image_picker` + `path_provider`) |
| `ACTION_SEND` intent filter on `EditContactActivity` | `ACTION_SEND` filter on `MainActivity`, which hands the text to Dart over a `MethodChannel` |
| `LazyVerticalGrid(GridCells.Adaptive(320.dp))` | `ListView` on a phone, `GridView` with one column per 320 px when wider |
| Reusable composables in `ui/components` | Reusable widgets in `lib/widgets/` |
| JUnit + Mockito tests | `test/*_test.dart` with memory stores and a `FakePhone` instead of mocks |
| Compose UI tests | widget tests in `test/`, plus `integration_test/` on a real phone |

## Run it

The `android/` folder is included (made with `flutter create . --platforms=android --org com.example`).
Its package name is `com.example.flutter_contacts`; the Android app's **Flutter** button opens the app
by that name, so do not change it. From this folder:

```bash
flutter pub get
flutter run
```

`android/app/src/main/AndroidManifest.xml` has the `<queries>` entries that let the app see the dialer,
messages, email and map apps on Android 11 and later, and the `ACTION_SEND` filter for shared text.

To try sharing into the app: in any app, select some text such as
`Sara Ahmed / 0100 123 4567 / sara@example.com` (one per line), tap **Share** and pick **Contacts (Flutter)**.

## Tests

```bash
flutter test                                  # on the computer, no phone needed
flutter test integration_test -d <device-id>  # inside the real app on a phone or emulator
```

Unit tests:

- `validation_test.dart`: the form rules (name, phone, email).
- `contact_book_test.dart`: sorting, ids, search, favorites, duplicate phone, delete, JSON (also old JSON
  without birthday/photo/group), photo files deleted when replaced or with their contact, groups, dates.
- `app_settings_test.dart`: A–Z / Z–A, recent searches (newest first, five at most, no duplicates in any
  letter case, remove one, clear all), and both coming back after a restart.
- `shared_text_parser_test.dart`: the same cases as the Android `SharedTextParserTest`.

Widget tests (they tap and type on the real screens; `test/helpers.dart` has a `FakePhone` that records
links, shares and photo requests instead of opening other apps):

- `widget_test.dart`: list, search, form errors, duplicate phone, adding, discard dialog, deleting, Call/Email.
- `list_screen_test.dart`: group in each row, sort button, clear button, Favorites chip, recent searches,
  one column on a phone and a grid on a wide screen, scrolling leaves the search box.
- `form_screen_test.dart`: groups, birthday from the calendar (no future days), Clear, photo pick /
  cancel / failure / remove, and that unused photo files are deleted.
- `detail_screen_test.dart`: what the page shows, every button's link, greyed-out Email and Map,
  Share text, "no app" message, favorite, cancelling a delete.
- `share_into_app_test.dart`: shared text opens a filled-in new contact, at start-up and when the app
  comes back from the background, and only once.

Integration test (`integration_test/app_test.dart`, on a phone): a full contact saved in the real
`shared_preferences` and read back, real photo files deleted on the phone, sort order and recent searches
saved, and the `MethodChannel` to `MainActivity.kt` answering.

## Files

```
lib/
  main.dart                          app start, theme, opens a new contact for shared text
  services.dart                      links (call, SMS, email, map), Share, photo picker, shared text
  shared_text_parser.dart            name / phone / email from shared text
  validation.dart                    form rules shared by the form and the tests
  models/contact.dart                the Contact class (copyWith, toJson, fromJson), date formats
  models/group.dart                  the four groups
  data/contact_store.dart            ContactStore (SharedPreferences / memory) and ContactBook
  data/app_settings.dart             sort order and recent searches
  screens/contact_list_screen.dart   list or grid, search with recent searches, favorites, sort, +
  screens/contact_form_screen.dart   add / edit form with photo, birthday and group
  screens/contact_detail_screen.dart details, Call / SMS / Email / Map / Share, edit, delete
  widgets/                           small reusable pieces the screens share:
    app_text_field.dart              outlined field with an icon (form fields and search box)
    favorite_button.dart             heart button (list rows and details page)
    contact_avatar.dart              round photo, or the first letter (small or large)
    photo_picker_field.dart          photo with Add / Change / Remove photo
    recent_searches.dart             the recent searches list
    action_button.dart               Call / SMS / Email / Map / Share button
    info_row.dart                    one line of details with an icon and a label
android/app/src/main/kotlin/.../MainActivity.kt   receives shared text (ACTION_SEND)
test/                                unit and widget tests (see above)
integration_test/app_test.dart       on-phone test
```

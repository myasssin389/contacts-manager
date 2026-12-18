# contacts_phase1

A contacts app for Android, built with Kotlin, Jetpack Compose and Room for the FNI 421 Mobile Computing project.
Phase 1 built the app; Phase 2 adds an AI assistant that acts on the contacts, unit and UI tests, and a separate Flutter app.

## Features

- Add, edit and delete contacts, with name, phone, email, city, birthday, photo and group (Room, full CRUD)
- Groups (Family, Work, University, Other) in a second table linked by a foreign key; a Room migration adds "Other" on phones that had version 1
- Search by name or phone, with the last five searches shown under the empty search box
- Aâ€“Z / Zâ€“A sort and recent searches remembered with DataStore, and a favorites filter
- Call, SMS, email, show the city on a map and share a contact (implicit Intents)
- Share text from another app to contacts_phase1 to start a new contact (intent filter for ACTION_SEND)
- Material 3 theme with dark mode; layouts adapt to landscape and tablets

## Abstract

The two-page abstract in ACM format is in [`docs/abstract.pdf`](docs/abstract.pdf). Its LaTeX source is
`docs/abstract.tex` with `docs/references.bib`; open both in Overleaf (ACM template) to edit and rebuild it.

## Fixes after testing on a phone

- The search box now lets go of the focus when you tap elsewhere, scroll, press Search or close the keyboard
- The favorites filter heart is grey when off and colored when on
- The date picker stops highlighting today once another date is picked, and future birthdays are blocked
- Tapping Save twice no longer saves a contact twice, and a double tap no longer opens a screen twice
- Old photo files are deleted when a photo is replaced or a contact is deleted
- The list no longer flashes "No contacts yet" at start-up, and dark mode no longer flashes white

## Phase 2

### AI assistant (agentic)

Tap the face icon in the top bar of the contact list. You type a request in English or Arabic and the
assistant does it with the app's own data, for example:

- "Add Mona Ali, 0111 222 3333, in Work"
- "Who has a birthday this month?"
- "Make Omar a favorite and text him that I'm on my way"
- "Delete Sara" (the app asks you on screen before anything is deleted)

How it works: the app sends the request to Google's Gemini model together with a list of **tools**
(functions) it may call: `search_contacts`, `list_groups`, `add_contact`, `update_contact`,
`delete_contact`, `call_contact`, `send_sms`, `send_email`, `show_on_map` and `open_contact`.
The model decides which tool to call; the app runs it on the real Room database and sends the result
back; this repeats (at most 6 steps) until the model answers in words. That loop is what makes it an
agent rather than a chatbot.

Safety rules built into the code, not only the prompt:

- Deleting always shows a confirmation dialog; if you say no, the model is told not to try again.
- Calls, SMS and email only open the other app with everything filled in; you still press Call or Send.
- New and changed contacts go through the same `ContactValidator` as the form, and a phone number that
  another contact already has is refused.

| File | What it does |
| --- | --- |
| `agent/LlmClient.kt` | The interface for any language model, so tests can use a mock |
| `agent/GeminiClient.kt`, `agent/GeminiJson.kt` | Calls the Gemini REST API and reads its answer |
| `agent/ContactTools.kt` | The 10 tools and their checks |
| `agent/ContactsAgent.kt` | The loop: model â†’ tools â†’ model, with a step limit |
| `ui/assistant/` | The chat screen and its ViewModel |
| `AssistantActivity.kt` | Opens the dialer, messages, email or a contact page when the assistant asks |

### Gemini API key

1. Get a free key at <https://aistudio.google.com/app/apikey>.
2. Open `local.properties` in the project folder (Android Studio makes it) and add:

   ```properties
   GEMINI_API_KEY=your-key-here
   # optional, the default is gemini-3.5-flash-lite
   GEMINI_MODEL=gemini-3.5-flash-lite
   ```

3. Sync Gradle and run the app.

`local.properties` is in `.gitignore`, so the key is **never committed**. The key is sent in a
request header, not in the address. Without a key the assistant screen explains how to add one,
and the rest of the app works normally.

Privacy note: while you use the assistant, the contacts that its tools read (names, numbers, emails,
cities) are sent to Google's Gemini API to answer your request. Use test contacts for the demo.

### Tests

| Where | Kind | What is tested |
| --- | --- | --- |
| `app/src/test/.../agent/GeminiJsonTest.kt` | JUnit | Building the request JSON and reading every kind of answer |
| `app/src/test/.../agent/ContactToolsTest.kt` | JUnit + **Mockito** | Every tool: add, validation, duplicates, groups, search, update, delete with yes/no, actions |
| `app/src/test/.../agent/ContactsAgentTest.kt` | JUnit + **Mockito** | The agent loop with a mocked model: tool results, step limit, errors, reset |
| `app/src/test/.../data/ContactsRepositoryTest.kt` | JUnit + **Mockito** | The repository with a mocked DAO, including photo-file cleanup |
| `app/src/test/.../ui/edit/ContactValidatorTest.kt` | JUnit | Form rules |
| `app/src/test/.../intents/SharedTextParserTest.kt` | JUnit | Reading shared text into a contact |
| `app/src/test/.../intents/FlutterAppLauncherTest.kt` | JUnit + **Mockito** | Opening the Flutter app when it is installed, and nothing when it is not |
| `app/src/androidTest/.../data/ContactDaoTest.kt` | Instrumented | Real Room in memory: queries, `@Relation`, `SET_NULL` |
| `app/src/androidTest/.../ui/edit/ContactEditScreenTest.kt` | Compose UI (Espresso underneath) | Form errors and saving |
| `app/src/androidTest/.../ui/assistant/AssistantScreenTest.kt` | Compose UI | Sending, example chips, the delete dialog, no-key card |
| `app/src/androidTest/.../ui/list/ContactListScreenTest.kt` | Compose UI | The Flutter and assistant buttons, opening a contact |

Run them:

```bash
./gradlew test                  # JUnit + Mockito, on the computer
./gradlew connectedAndroidTest  # instrumented and UI tests, needs a phone or emulator
```

In Android Studio you can also right-click the `test` or `androidTest` folder and choose **Run Tests**.

### Flutter app

`flutter_contacts/` is a separate Flutter app with every feature of this app except the AI assistant:
birthday, photo and group, search with recent searches, Aâ€“Z / Zâ€“A sort, favorites, Call / SMS / Email /
Map / Share, receiving shared text, and the landscape/tablet grid. See
[`flutter_contacts/README.md`](flutter_contacts/README.md) for how to run it and its tests (`flutter test`,
and `flutter test integration_test` on a phone).

**Opening it from the Android app:** the **Flutter** button in the top bar of the contact list starts the
Flutter app. The two are separate APKs, so `intents/FlutterAppLauncher.kt` asks the `PackageManager` for the
launcher Intent of package `com.example.flutter_contacts`. On Android 11+ this needs the
`<queries><package .../></queries>` entry in `AndroidManifest.xml` (package visibility). If the Flutter app
is not installed, a message says to run `flutter run` in `flutter_contacts/` first.

Demo: install both apps on the same phone or emulator (`flutter run` in `flutter_contacts/`, then run `app`
from Android Studio), open Contacts, tap **Flutter**, then press Back to return.

### Course labs in this project

| Lab | Topic | Where |
| --- | --- | --- |
| Lab 1 | Project structure, manifest, string resources | `AndroidManifest.xml`, `res/values/` |
| Lab 2 | Activity lifecycle | `LifecycleLogger.kt`: filter Logcat by `ContactsLifecycle` and rotate the phone |
| Lab 2 | ListView / GridView | `LazyColumn` and `LazyVerticalGrid` (tablets and landscape) in `ui/list/` |
| Lab 2 | Saving state on rotation | `rememberSaveable` and the ViewModels |
| Lab 3 | Explicit Intents with extras | Main â†’ Detail / Edit / Assistant activities |
| Lab 3 | Implicit Intents | `intents/ContactIntents.kt` (dial, SMS with text, email with subject, map, share) |
| Lab 4 | Room: Entity, DAO, foreign key, `@Embedded` + `@Relation` | `data/`, `GroupWithContacts.kt` |
| Lab 4 | SharedPreferences | DataStore in `SettingsRepository.kt` (the newer replacement) |
| Lab 5 | Jetpack Compose, `@Preview` | `ui/`; previews in `ContactRow.kt` and `AssistantScreen.kt` |
| Lab 6 | JUnit, Mockito, UI tests | `app/src/test` and `app/src/androidTest` |
| Lecture 1 | AI agentic tooling, Android security | `agent/`; the API key stays in `local.properties` |

## How to run

1. Open the folder in Android Studio and let Gradle sync (it downloads Gradle 8.7 and the libraries the first time).
2. For the assistant, add your Gemini key to `local.properties` (see above).
3. Run the `app` configuration on a phone or emulator with Android 8.0 (API 26) or newer.

## How it is built

| Part | Files | Course topic |
| --- | --- | --- |
| Screens | `MainActivity`, `DetailActivity`, `EditContactActivity` | Activities, explicit Intents with extras |
| UI | `ui/list`, `ui/detail`, `ui/edit`, `ui/components`, `ui/theme` | Jetpack Compose, state hoisting |
| Logic | `ui/ContactViewModel.kt` | ViewModel, StateFlow, coroutines |
| Data | `data/` | Room (Entity, DAO, Database, migration), DataStore |
| Other apps | `intents/` | Implicit Intents, intent filters |
| Assistant | `agent/`, `ui/assistant/`, `AssistantActivity` | LLM function calling (Phase 2) |
| Tests | `app/src/test`, `app/src/androidTest` | JUnit, Mockito, Compose UI tests (Phase 2) |

Pieces used by more than one screen are reusable composables in `ui/components`, so they are written once:
`AppTextField` (form fields, search box, assistant message box), `FavoriteButton` (list and details),
`BackButton` (details and assistant), `ConfirmDeleteDialog` (details and assistant), `CenteredColumn`
(the 600 dp wide scrolling layout of the details and the form), plus `ContactPhoto` and `PhotoPicker`.
The Flutter app does the same with `flutter_contacts/lib/widgets/`.

## Team

| Person | Phase 1 | Phase 2 |
| --- | --- | --- |
| Person 1 | Project setup, manifest, activities, README | Build setup, API key, lifecycle logging, `AssistantActivity`, README |
| Person 2 | Room database | `@Relation`, Gemini client, `GeminiJsonTest`, `ContactDaoTest` |
| Person 3 | Repository, ViewModel, settings and the abstract | Agent loop, assistant ViewModel, `ContactsAgentTest`, `ContactsRepositoryTest` |
| Person 4 | Theme and contact list | Assistant chat screen, previews, `AssistantScreenTest` |
| Person 5 | Detail and edit screens | Agent tools, shared patterns, `ContactToolsTest`, `ContactValidatorTest`, `ContactEditScreenTest` |
| Person 6 | Intents to other apps and the photo picker | Flutter app and its tests, Intent extras, `SharedTextParserTest` |

## Credit

Inspired by [ContactList](https://github.com/ndenicolais/ContactList) by Nicola De Nicolais (MIT License, Copyright (c) 2023 Nicola De Nicolais).

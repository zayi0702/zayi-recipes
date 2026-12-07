# Zayi Recipes

A personal Android recipe app for one cook with a large
library. It talks to the owner's recipes bridge app API.
The bridge holds the Mealie token. This app holds only its
device token. Mealie stays the source of truth. This app
is a client.

Design read: find a recipe in either language, then cook
with wet hands. Full brief: fuill-vault
Projects/zayi-mealie-design-20261207.md.

## What it does

- Sign in with an ID and password only. The same ID and
  password as the sites. The usual server address is set
  inside the app and is not shown. No second password.
  The password is sent to the server only and is never
  stored. The server checks it with zayi-auth inside the
  network and returns a device token, stored encrypted
  with an Android Keystore key.
- Home rows: Favourites, Recently Added, Random Picks
  with Shuffle, Cook Again. Cache first, then the server
  answer. Pull to refresh.
- Search matches title, ingredient, tag, tool, and
  category in English or Indonesian. Typo tolerance.
  Filter chips pair twin names into one chip, for example
  "ayam · chicken". Fridge mode picks ingredients you
  have. Sort: best match, fastest, newest.
- Detail: photo, time, servings with a stepper that
  scales amounts, ingredient checkboxes, steps, source
  link, tags and tools that open Search filtered.
- Cooking mode: one step per screen, big text, big Next
  and Back buttons, swipe works, screen stays on,
  ingredients pinned at the top, one-tap timers read
  from step text in both languages, manual timers,
  background timers with sound and vibration, progress,
  Continue where you stopped, Mark as Cooked with a note.
- Favourites sync to Mealie, so the web page agrees.
  Favourites and recent recipes cache for offline.
  Shopping list and meal plan cache too. Writes made
  offline queue and sync later. Latest change wins.
- Shopping list: add from a recipe with amounts merged,
  grouped by kind, tap to cross out, free items, share
  as plain text, clear crossed with one ask.
- Meal plan: week view Monday to Sunday, dinner by
  default, lunch behind a toggle, pick or shuffle,
  copy last week, shopping list from the week in one tap.
- Share-sheet import: share a link from YouTube,
  Instagram, TikTok, or a browser. Mealie scrapes what
  it can. A link-only save is the honest fallback.
- Floating continue-cooking button, bottom right. A
  setting toggle hides it.
- Look choices: language first (Indonesian or English,
  both always show), theme dark, light, or follow phone.
  Toggles hide, they do not remove.
- In-app updates from the recipes server mirror first,
  GitHub Releases after. A red dot shows on Settings
  when an update waits. The changelog shows before
  download. Download and Install are separate states.
  The downloaded file is kept, size-checked, and
  hash-checked. Interrupted downloads resume.
- Errors use plain words. No codes, no host names, no
  server text.

## Design choices, with reasons

- House tokens match Zayi Reader and Zayi Films: dark
  `#14161a`, panel `#1c1f25`, bar `#262b33`, line
  `#2c313a`, text `#d9d4cb`, muted `#9a948a`, copper
  `#d08a4e`, radius 12. Reason: the apps and the sites
  are one product.
- The app never talks to Mealie directly and never holds
  its token. The bridge proxies search, detail, photos,
  favourites, shopping, plan, and import. Reason: one
  sign-in, no second Mealie login, no token on the phone.
- Bridge search indexes title, tags, categories, tools,
  and ingredient foods. Mealie search alone gave
  different totals for "ayam" and "chicken" (433 vs 115,
  measured 2026-12-07). The bridge index makes both
  languages agree (438 and 438, measured 2026-12-07).
- One module, manual navigation, manual wiring. Reason:
  one cook, one server, v1 scope.

## Server API (recipes-bridge app API, 2026-12-07)

JSON keys are snake_case. Unknown fields are ignored.

- `POST /api/app/login` takes `{username, password,
  device_name}` and returns `{token, username}`. A bad
  ID or password is a generic 401. Too many tries is 429.
- Auth is `Authorization: Bearer <token>` on every app
  call except login and the update routes.
- `GET /api/app/home` returns `{total, rows}` with keys
  `favourites`, `recent`, `random`, `cook_again`.
- `GET /api/app/recipes?q=&tag=&category=&tool=&ingredient=&fridge=&max_minutes=&favourites=&sort=&page=&per_page=`
  returns `items`, `page`, `pages`, `total`.
- `GET /api/app/filters` returns paired tag, category,
  tool, and ingredient options with counts, plus total.
- `GET /api/app/recipes/{slug}` detail with ingredients
  and steps. `POST .../favourite`, `POST .../cooked`.
- `GET /api/app/img/{slug}` recipe photo.
- Shopping: `GET /api/app/shopping`, `POST
  /api/app/shopping/add-recipe`, `POST
  /api/app/shopping/item`, `POST
  /api/app/shopping/item/{id}/checked`, `DELETE
  /api/app/shopping/item/{id}`, `POST
  /api/app/shopping/clear-checked`.
- Plan: `GET /api/app/plan?start=`, `POST /api/app/plan`,
  `DELETE /api/app/plan/{id}`, `POST /api/app/plan/shuffle`,
  `POST /api/app/plan/shopping`, `POST
  /api/app/plan/copy-last-week`.
- `POST /api/app/import` takes `{url}` and returns
  `{ok, link_only, slug, title}`.
- `GET /api/app-update` manifest and
  `GET /api/app-update/download` APK with Range. Public.

## Build

Needs JDK 17, Android SDK platform 35, build-tools 35.
Versions are pinned in `gradle/libs.versions.toml`: Kotlin
2.1.20, AGP 8.9.2, Gradle 8.13, compile and target SDK 35,
min SDK 26.

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Debug builds use application id `id.zayi.recipes.debug`.

Release signing reads `keystore.properties` in the project
root:

```
storeFile=/path/to/release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

That file and every keystore are git-ignored from commit
one. Without the file, release builds are unsigned. Every
release must use the same signing key, or Android refuses
the update.

Before a release: bump `versionCode` and `versionName` in
`app/build.gradle.kts`, build, secret-scan the tree and
the APK, publish on GitHub Releases with the changelog
and a `SHA-256: <hex>` line, then publish the recipes
server mirror. The update repo is fixed in the app
(`zayi0702/zayi-recipes`).

## Public repo rules

- No tokens, passwords, or keystores in code, config, or
  commit messages. Ever. The public usual server address
  in `data/ServerAddress.kt` is not a secret.
- `.gitignore` covers `local.properties`, `*.keystore`,
  `*.jks`, and env files from commit one.
- Test data uses fake recipes and fake servers only.
- Secret-scan before every push and every release.

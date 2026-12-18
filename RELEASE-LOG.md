# Release log

## 1.0.6 — 2026-12-18

Premium UI: herb-and-chili identity distinct from Reader/Films,
serif recipe titles only, button pressed/hover/focus/disabled/
loading states, 48dp targets with compact 32dp-looking chips,
sticky Start cooking, segmented cooking progress, skeleton
loading, designed empty/error. Design read work/DESIGN-1.0.6.md.
Built on Zen PC (testDebugUnitTest 12 tests incl. measured
contrast lock + lintDebug 0 errors + assembleRelease, EXIT=0,
BUILD SUCCESSFUL 10m33s). APK 12,456,867 bytes, SHA-256
e8aa347cdc8d9db1b894be3da1b064a0cfcfa3ea363a5ec9aed3107ccad84b77,
versionCode 7, apksigner V2 verified. Desktop fuill copy
hash-verified. Mirror first: live manifest is served by Rust
zayi-server on d330 (/mnt/gudang/zayi-server/data/recipes-update),
NOT the Oracle bridge dir; public /api/app-update shows 1.0.6 and
public download hash matches. Realme QA blocked: lock held by
another lane 14:04-15:05 WIB; when free, port 37239 refused
connection (mDNS stale, Termux SSH ok, cannot re-enable wireless
debugging from Termux). Screenshots every screen 360/390
light+dark NOT done; Zen verdict and device proof still owed.

## 1.0.2 — 2026-12-07

Compact UI from Zen screenshot: ActionChip 48dp to 36dp
with labelMedium, buttons 52dp to 48dp, compact 40dp
variant for Settings, Back, and Shuffle, status-bar
inset on the top bar, Search description line removed,
count on its own line, headings shrunk app-wide.

## 1.0.1 — 2026-12-07

Audit fixes: offline favourite photos, favourite row
removal, pull-to-refresh state, share-import duplicate
guard. Server recipes-bridge 1.0.1.

## 1.0.0 — 2026-12-07

First release. Sign-in, home, bilingual search and filters,
detail with servings scaling, cooking mode with timers,
favourites and offline cache, shopping list, meal plan,
share-sheet import, own-server updater. Server:
recipes-bridge 1.0.0 app API in front of Mealie,
blue/green on Oracle.

## 1.0.3 — 2026-12-11

Image cache + heading fix. Shared Coil loader: 256 MB
disk cache, home prefetch, smaller decode, shorter fade.
Ingredient section headings (Bahan Isi, Bahan Bumbu)
render as headings with no checkbox, and are skipped in
shopping. Built on Zen PC (testDebugUnitTest + lintDebug
+ assembleRelease, EXIT=0), synced 40 files MD5-verified.
APK 12,440,183 bytes, SHA-256
eba4243f229bd3afd2b0dbb47fd71bec9f5ef68172d068f4d779cb91b79e0ef2.
Own-server mirror published (recipes.zayi.my.id
/api/app-update, download hash verified). Realme
RMX1971 install + launch proof: versionCode 4,
sign-in screen clean; signed-in heading/cache check
still needs Zen sign-in. GitHub release v1.0.3 not yet
created; manifest github_url is the fallback address.
Web heading fix deployed as zayi-server 0.4.4
(blue/green, probes ok=11 fail=0).

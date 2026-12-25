# KreaLoop

KreaLoop is a Kotlin + Jetpack Compose short-video template app. It includes onboarding, guest and email sign-in, template browsing, template preview and playback, recharge, credits history, profile, attribution, and API diagnostics.

## Tech Stack

| Area | Implementation |
| --- | --- |
| UI | Kotlin 2.4.21, Jetpack Compose (BOM 2026.09.00), Material 3 |
| Build | AGP 9.3.0, Gradle 9.6.0, JDK 21, compileSdk 37 / target 36 / min 26 |
| Network | Retrofit 2.11 + Gson + OkHttp 4.12 |
| Images | Coil 3.6.3 with static and video first-frame decoding |
| Video | Media3 ExoPlayer 1.11.1, with audio focus and mute control |
| Attribution | AppsFlyer 6.17.0 |
| Architecture | Single Activity + Compose state machine (`KreaRoot`, `KreaApp`, `AppViewModel`) |

## Configuration

- App name: `KreaLoop`
- Application ID: `com.krealoop.loopsmith`
- API base URL: `https://hlnhgrhkejz.kreavideo.com/api/`
- AppsFlyer Dev Key: `AF_DEV_KEY` in `app/build.gradle.kts`
- Obfuscated request headers: `otsiuvujyvc`, `cfgeeqzlpex`, `nynbxlddgbm`
- Attribution defaults to the real AppsFlyer SDK; the mock attribution endpoint is available for debugging

The API documentation is derived from `KreaVideo.html`. Obfuscated response fields are mapped to readable domain models, and the UI depends only on the domain layer.

## Build

```bash
JAVA_HOME=C:\AndroidStudio\jbr gradlew.bat :app:assembleDebug
JAVA_HOME=C:\AndroidStudio\jbr gradlew.bat :app:testDebugUnitTest
```

Debug APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Project Structure

```text
app/src/main/kotlin/com/krealoop/loopsmith/
├── MainActivity.kt             Single Activity, edge-to-edge Compose host
├── KreaLoopApplication.kt     App initialization, attribution, dependency container
├── data/
│   ├── model/                  Domain models and generated endpoint metadata
│   ├── network/                ApiService, ApiConfig, headers, interceptors
│   └── repository/             Auth, home, config, billing, complaints, works
├── image/ImageLoading.kt       Coil ImageLoader and KreaAsyncImage
├── ui/
│   ├── KreaRoot.kt             Splash → Lounge / Email → Main
│   ├── KreaApp.kt              Main shell, bottom tabs, overlays, recharge, ledger
│   ├── home/                   Home feed, sections, template cards
│   ├── profile/ProfileScreen.kt
│   ├── auth/                   Lounge and email sign-in
│   └── design/                 Typography, buttons, backgrounds, shared components
├── attribution/
└── video/
```

## Home Rendering

- Category page style (`otqbaqnnqdc`):
  - `0`: vertical multi-section feed (Hot)
  - `1`: top tabs with a single section (Video k1–k4, Photo tabs)
- Section style (`jafzmmoifzr`):
  - `0`: 16:10 large card
  - `1`: single-row horizontal pager
  - `2`: double-row horizontal pager
  - `3`: 16:10 carousel with 5-second auto-advance
  - `4`: two-column 9:16 grid
- Horizontal pagers use `LazyRow` with two-card snapping:
  - First page: two full cards on the left and a preview of the next card
  - Middle pages: 16dp edge previews with two full cards
  - Last page: left preview and two full cards aligned to the right edge
- The home page always opens the first navigation tab and ignores the server `defaultIndex`
- Tab names and icons come from the layout API. Missing names are hidden; missing icons use local fallbacks.
- Attribution data from AppsFlyer callbacks or the mock endpoint is merged into the session immediately; request headers, guest accounts, and login requests always read the latest value.
- Guest polling rules:
  - Continue while `status=0`, `shouldPollRefresh=true`, or `hideMode!=1`
  - Poll every 2 seconds during startup, up to 8 times
  - Poll every 5 seconds while Home is visible; stop when leaving Home
  - Stop only when `status=1 && shouldPollRefresh=false && hideMode=1`, persist `guest_local_mode=1`, clear layout/template caches, and reload
- `hideMode` is not sent to business endpoints

## Authentication

- Google sign-in uses Credential Manager and Google ID tokens, consistent with VividCut:
  - Obtain the Google ID token and call `/kbyjotdyhuz` with `login_type=1` and `third_party_token` set to the ID token
  - Web Client ID is `BuildConfig.GOOGLE_WEB_CLIENT_ID`
  - Google Cloud OAuth client must include package `com.krealoop.loopsmith` and the signing SHA-1
- Email sign-in calls `/kbyjotdyhuz` with `loginType=0`
- Continue with Guest enters the guest home immediately and syncs the guest session in the background
- The login page back button follows `can_be_close` from basic info
- Apple sign-in is not implemented
- Unauthenticated startup requests only basic info from `/kwrikobwdgb`; account info from `/keydlmgiwvh` requires a login token
- Any authenticated HTTP 401 clears the token, closes the current page, returns to Lounge, and shows `Login expired. Please log in again.`
- Lounge refreshes login methods every time it is entered
- Home feed network errors show a shared `NetworkErrorCard` with Retry

## Recharge And Credits

- Order creation sends only `the_id_of` (package config ID); the backend resolves the payment channel
- Supports Google Pay and card checkout:
  - Card checkout creates an order through `xprubyaxrpa` and opens the checkout URL from `data.qvadfmznnnc` in the system browser
- The recharge page renders only the channels returned by `cakwgmzbtvz`; a single channel hides the selector
- Channel load failures fall back to Google Pay and show a `NetworkErrorCard`
- Google Pay uses Google Play Billing:
  - Launch the Play purchase after the order returns a product payload
  - Verify the purchase with `verifyRechargeOrder`
  - Consume or acknowledge after server confirmation, then poll order status
  - Resume unconsumed purchases when entering recharge
- Card checkout returns through the `krealoop://pay/success` and `krealoop://pay/cancel` deep links:
  - The deep link only resumes the app; success polls `queryRechargeOrderStatus`
  - Status 2 refreshes the account balance and shows success
  - If the browser returns without a deep link, the pending order is verified once the app resumes
  - The original in-app WebView checkout implementation is retained but disabled
- The recharge page and credits history share balance, package, price, discount, and date formatting
- Device ID has one source, `DeviceId.read()`, used by headers, guest credentials, and the About dialog
- Credits use singular/plural labels: `Credit` for 1, `Credits` otherwise
- Credits history:
  - First/refresh requests page 1 with 20 items per page
  - Scrolling to the bottom loads the next page and appends de-duplicated entries
  - Remembers its entry point and returns to recharge or the main settings surface
  - Full-screen destinations outside the bottom-tab shell
  - Pull-to-refresh and load-more
  - Ledger timestamps use `HH:mm:ss MM-dd-yyyy`
  - Refund notices open the ledger, scroll to the matching row, and outline it with the complaint red color

## Complaints

- Complaint history and submission use:
  - `/gnxgowyjfrw` for history (20 items per page, newest first, paginated)
  - `/taprbbvipjx` for submission
  - `/ghpfkrahcay` for attachment upload URLs
- Attachments support up to 3 items:
  - Images <= 10 MB
  - Videos < 20 MB and < 16 seconds
  - Invalid files are rejected at selection time
- Attachment previews support fullscreen images, pinch zoom, animated WebP/GIF, and video playback
- Complaint unread dot uses `/tuwqxmaenex`; entering history calls `/tverxvxgqvz` to mark all read and clear the dot

## Profile And Settings

- Profile header shares the app top bar, credits pill, and settings gear
- Profile shows avatar, guest mode, 72-hour deletion notice, and Completed / In Progress tabs
- Empty state uses `Create Now`
- Signed-in state does not show the bottom `New Generation` button; guest state keeps the fixed save/sign-in card
- Settings includes account card, credits, complaint entry, privacy policy, terms, FAQ, contact support, About, sign out, and delete account
- Guest settings show the guest session card, sign-in, and credits details
- About shows version and device ID, with a Copy action
- Delete Account requires an irreversible-action checkbox and a confirmation dialog
- Sign out waits for the logout API before clearing the token and returning to the first tab

## Network And Logging

Three OkHttp clients share the connection pool and dispatcher: base, API, and playback. Images use the base client.

Logs keep API request/response lines only:

```text
Guest account sent data: {...}
Guest account response data: {"aiygtaghdjo":1,...}
```

- Tag: `KreaLoop+Http`
- Other business, image, video, and attribution logs are disabled
- Long responses are chunked at 3000 characters

```bash
adb logcat -s 'KreaLoop+Http'
```

## Performance

- Home uses `LazyColumn` + `LazyRow` with 360×640 decode targets
- Covers render static first frames; animated WebP/GIF is disabled for feed covers
- The window background is static; Compose does not redraw a full-screen gradient every frame
- `HomeFeedScreen` receives immutable feed/tab/loading/error slices
- Primary buttons, bottom tabs, and back actions have press feedback; page transitions run at 120 ms

## English Only

All UI strings in `app/src/main` are English. `androidResources.localeFilters` keeps only `en`.

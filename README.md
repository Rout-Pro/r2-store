# R2 Store

Apps by Gyan. Catalog: catalog.json (edit the "apps" list to publish or update an app; the in-app Developer publish panel generates an entry). English UI, black liquid glass (dark theme; light/system theme in Profile), expanding capsule dock, category tab-switch.

v2.1.0 (versionCode 12) adds:

- Screenshot pinch zoom: fullscreen viewer supports pinch zoom (1x-5x), pan while zoomed and double-tap to zoom/reset; pager swipe is held while zoomed and zoom resets when swiping away.
- Pause all / Resume all downloads in the download queue card: pauses the active download and holds the queue until resumed.
- Update check interval (Profile): 6 hours / 12 hours (default) / 24 hours / weekly / off, rescheduling the WorkManager periodic catalog check.
- Font size (Profile): Small / Default / Large / Extra large text scaling app-wide (Large = the old large-text +25%, migrated automatically).
- Tag search: catalog `tags` array per app; search matches tags, suggestions include tags, tappable tag chips on app pages open Search, publish panel field included.
- Recently updated on Home: catalog apps sorted by latest version-history date, tap to open.
- App sizes compared (Profile): bar graph of catalog download sizes for all apps, tap to open.
- Notification preferences (Profile): per-type toggles for app updates, new apps, wishlist reminders, what's-new text and R2 Store updates; the background worker and wishlist reminders respect them.
- Reset store settings (Profile): appearance/notification/download settings back to defaults with a confirm dialog; wishlist, ratings, reviews, notes, downloads, profile and PINs are kept.
- About R2 Store (Profile): version, developer, permanent link, catalog source and honest backend NOT CONFIGURED note.

v2.0.0 (versionCode 11) adds:

- App of the day on Home: a big daily spotlight card rotating through the catalog (offset from the Featured rotation so the two picks differ), with banner, rating/downloads/size and Install/Details.
- Download history search (Profile): search the on-device download/update/install history by app name or event, with result count and clear.
- App language list: catalog `languages` per app (developer-declared), shown as chips on the app page; publish panel field included. The store itself stays English only.
- Compatibility check on every app page: catalog `minSdk` and `architectures` checked against this phone's Android version (API), supported ABIs and free storage (download size + about 50 MB working space), each line pass/fail in plain English. Publish panel fields included.
- Update download size shown before updating: per-app line on the app page when an update is available, and a total + per-app breakdown card on the Updates tab. Full APK only, no delta, stated in the UI.
- Dark/light/system theme (Profile, Appearance & performance): light is a bright frosted-glass palette, system follows the phone setting, saved on the phone and included in settings backup.
- Wishlist reminder date (Profile): pick a wishlist app and Tomorrow / 3 days / 1 week / a calendar date; a WorkManager one-time job posts a notification at 10:00 AM that day (Android may delay it slightly), tapping opens the app page. Reminders are listed and cancellable.
- Developer announcement banner: catalog top-level `announcement` object (`title`, `body`, `appId`) shown on Home with an Open button for the named app and a dismiss button (dismissal saved per announcement text). Edit it in catalog.json to change the message; no store update needed.
- QR scan with camera (Search and Profile): Camera2 preview + ZXing decode on the phone, camera permission asked only when scanning, R2 Store app QR codes open that app page, other codes are reported honestly. Camera feature is optional in the manifest.
- Performance mode (Profile): stops entry/press/shimmer animation and makes screen changes instant for slower phones, saved on the phone and included in settings backup.

v1.9.0 (versionCode 10) adds:

- Age rating: catalog field `ageRating` per app (Everyone/Teen, developer-declared), shown on app cards and the detail page; publish panel field included.
- Data safety section on every app page: catalog `dataSafety` object (`collected`, `shared`, `note`), developer-declared and labelled as not independently audited. For Gyan's apps it states on-device storage / no developer server where true, and that AI prompts go only to the provider the user configures. Permissions come from the catalog `permissions` list when present, otherwise the page honestly says the real list is read from the APK in the safety check before install.
- Fuzzy search: spelling-tolerant matching (edit distance + subsequence) so "irs" finds Iris and "blee" finds R2 BLE; results are ranked and a "Showing results for ..." hint appears when only fuzzy matches are shown.
- Recently viewed: last 10 opened apps persisted on the phone, Home section with tap-to-open and Clear.
- Daily download limit (Profile): MB/day cap, 0 = off; bytes downloaded today are tracked (including night downloads, resumed bytes counted once), downloads that would pass the cap are blocked with a message, counter resets at midnight.
- Wishlist update reminder: the existing 12-hour catalog check now also notifies when a wishlisted app gets a new version (installed or not); tapping opens that app.
- Store changelog page (Profile and Updates): v1.0-v1.9 changes, current version marked.
- Quick Settings tile: "R2 Store" tile (add it from the QS edit screen) opens Updates.
- App shortcuts: long-press the R2 Store icon for Updates, Search and My Apps shortcuts.
- Feedback form (Profile): star rating + text saved on the phone, share/delete per entry; feedback server NOT CONFIGURED, nothing uploads automatically.

v1.8.0 (versionCode 9) adds:

- Fullscreen screenshot viewer / trailer page, FREE badge from catalog price/free fields, Recommended for you, download calendar, app health check, quick-install home-screen widget, app notes, developer page, first-run store tour with replay.

v1.7.0 (versionCode 8) adds:

- App request form (Profile): saved on device, share to the developer manually; request server NOT CONFIGURED, nothing uploads automatically.
- Beta testing channel toggle (Profile) + catalog `beta` field per app (`beta: {versionName, versionCode, downloadUrl, sizeBytes, sha256, notes}` or `null`); app page installs the published beta through the same safety/PIN flow, honestly says when no beta is published. All current apps have `beta: null`.
- App news on Home from catalog changelog/history; tap opens the app.
- Download speed test: real measured fetch of a catalog image, labelled estimate.
- Battery saver toggle: stops slide-in/press/shimmer animation, faster screen changes.
- Icon pack (Glass/Mono/Accent/Outline) for in-app app icons; home-screen icons unchanged.
- Gift this app on the app page: share-card image with store link; no payment/gift server.
- Store statistics local dashboard (this device only, no server totals).
- My other devices: paste another phone's backup JSON and compare installed apps, queue missing ones; account sync NOT CONFIGURED.
- Help FAQ chat with local answers; support server NOT CONFIGURED.

v1.6.0 (versionCode 7) adds:

- App collections on Home (AI Apps, Tools, Entertainment, Create, All by Gyan), derived from catalog categories; tap opens the collection list.
- Night Wi-Fi downloads (Profile/Updates, opt-in): WorkManager periodic work in the about 2-5am window with an unmetered-network constraint downloads pending updates and wishlist apps not installed yet, verifies size/SHA-256, and notifies. Nothing installs by itself: the safety check and parental PIN (if on) still confirm every install. Exact start time is decided by Android battery rules.
- Storage warning before download: free space (StatFs) is checked against the app size plus about 50 MB working space; a low/insufficient storage dialog appears before a single download, and bundle downloads check the total.
- Installed app size graph (Profile): bar chart of installed catalog apps with free/total space. Sizes come from Android storage stats (app + data + cache) where Android grants access, otherwise the real APK file size, labelled honestly.
- Update history log (Profile/Updates): persistent on-device log (latest 100) of updates found, downloads, night downloads and installs confirmed, with date and from -> to version; clear option. Android does not report whether the system install screen was finished or cancelled, so the log says "Install confirmed" for the safety-check confirmation.
- Favourite developer: star Gyan (Profile card or star on an app page), gold star badge on his apps, "From your favourite developer" section on Home, and a new-app alert preference tied to the existing 12-hour catalog check.
- Search filters: size (small/medium/large), category and rating (rated/new) filter chips combine with the search query. Rating uses the catalog rating; unrated apps count as New.
- Offline install: downloaded APK files in the store downloads folder are listed in Profile/Updates with Install (same safety check + parental PIN flow, no internet needed) and Delete.
- Optional store PIN lock: separate from the parental install PIN, salted SHA-256 hash stored locally, set/change/remove in Profile, lock screen on launch when enabled. Forgot PIN = clear app data in Android Settings (no in-app reset), stated in the UI.
- Share card image: per-app (app page) and store (Profile) PNG share cards generated on-device with Canvas (name, version, size, store link), shared as an image via FileProvider.

v1.5.0 (versionCode 6) adds:

- App bundle: "Install all" card on Home and Apps queues every catalog app that is not installed or not up to date (installed/up-to-date skipped), one by one through the existing queue, with the safety check and parental PIN before each install.
- Backup installed list (Profile): export/share/save a JSON backup of installed catalog apps + wishlist + profile name (no credentials, PIN or API keys); import from a file or pasted JSON, restores the wishlist, lists missing/out-of-date apps and can queue them.
- Download resume: partial downloads are kept (.part file + saved state), resume with an HTTP Range request after interruption or app restart, and honestly restart from zero if the server ignores the Range request (200 instead of 206). Saved partials are surfaced on launch with a Retry-to-resume message.
- Permission detail: the safety dialog reads the real permission list from the downloaded APK (PackageManager getPackageArchiveInfo with GET_PERMISSIONS) and shows it grouped in plain English; the detail page shows the catalog `permissions` list when present (publish panel can add it) and otherwise says the real list is shown before install. Current catalog entries publish no permission list, so nothing is invented.
- Changelog notifications: the 12-hour update check notification now includes each app's what's-new text from the catalog (and new-app/store lines), tapping opens Updates.
- Featured rotation: "Featured today" rotates deterministically by day of year among catalog-flagged featured apps when there is more than one, otherwise through the whole catalog, labelled in the UI.
- Search history clear: "Clear search history" button in Search and in Profile.
- Home-screen widget: shows the available update count, tap opens Updates; refreshed after in-app and background catalog checks.
- Accessibility (Profile): large text (+25% font scale) and high contrast toggles, persisted and applied app-wide.
- Crash report (Profile): uncaught exceptions are logged to a local file only (nothing sent automatically); view, share or delete the log in Profile.

v1.3.0 (versionCode 4) adds:

- Related apps on each detail page (same category first, then other apps; tap to open).
- Top charts on Home, ranked by catalog starting download counts + downloads on this device. Honest label: there is no server download count yet, so it is not a worldwide chart.
- Download queue: queue several installs; downloads run one by one with a queue card (downloading / waiting position, cancel a queued item). A safety check dialog is shown before every install, and the queue waits for it.
- Storage cleaner in Profile: lists downloaded files in the store download folder with sizes, delete one or all, total reclaimable shown. Deleting files does not uninstall apps.
- Developer verified badge: catalog field `devVerified` (true for Gyan's apps), shown on cards, Top charts, Featured and detail. It means the app is published by the store owner (Gyan) in this catalog.
- App video preview: catalog field `videoUrl` (null for current apps). The detail page plays it with a VideoView only when a URL is present; otherwise it honestly shows "No video preview yet".
- Auto-update opt-in (Updates and Profile): when on, R2 Store checks on launch and every 12 hours, queues update downloads, and shows the safety dialog for each. Android cannot silent-install without a privileged system permission, so the user confirms every install.
- Local profile account in Profile: name + avatar colour/initial, saved on the device. Profile/wishlist sync across devices is NOT CONFIGURED (no account backend).
- Backend-ready rating/download client (see below), labelled NOT CONFIGURED until a server exists. No fake server data.

v1.2.0: developer publish panel (JSON generator, no credentials stored), on-device rating/review, honest download counts (catalog starting value + this device), wishlist, offline catalog/image cache, glass accent colours, in-app QR share (ZXing, no external service), safety check before install (size, SHA-256, signing certificate). Delta (partial) updates are not available; updates download the full APK.

## Reviews/downloads backend (NOT CONFIGURED)

The catalog has a top-level config:

```json
"backend": { "enabled": false, "baseUrl": "", "note": "..." }
```

The app already contains the client. It does nothing while `enabled` is false or `baseUrl` is empty. When both are set (https), it will:

- `POST {baseUrl}/apps/{appId}/ratings` with `{"stars": 1-5, "review": "..."}`
- `POST {baseUrl}/apps/{appId}/downloads` with `{"appId": "..."}` after a verified download
- `GET {baseUrl}/apps/{appId}/aggregates` expecting `{"rating": 4.5, "downloads": 123}`

Free backend options researched (all need Gyan's own account; nothing is created automatically):

1. **Supabase free tier** — Postgres database + auto REST API. Steps: create a free Supabase project under your own account, create `ratings` and `downloads` tables, enable Row Level Security with insert/select policies for anonymous app traffic, then put the project REST URL in `backend.baseUrl` and set `enabled: true`. Note: the Supabase anon key is a public client key, but it must be added deliberately; never put a service-role key in the app or repo. The current client sends no auth header, so either allow anonymous inserts via RLS or add a small Edge Function that validates requests.
2. **Firebase free (Spark) tier** — Firestore + Cloud Functions (Functions may need the Blaze plan for outbound/network features; Firestore itself has a free quota). Steps: create a Firebase project under your own Google account, create Firestore collections, write security rules, and expose the three endpoints above via Cloud Functions or a Firestore REST mapping, then set `backend.baseUrl`.
3. **A tiny self-hosted server** (any always-on machine) implementing the three endpoints above over https.

Until one of these exists and `backend.enabled` is true with a real `baseUrl`, ratings, reviews, profile and wishlist stay on the device only, and the UI says so. No credentials, API keys or tokens belong in this repo or in the APK.

v1.4.0 (versionCode 5) adds:

- Supabase-ready backend setup guide in Profile: step-by-step project creation, copy buttons for tables SQL (ratings/downloads/app_aggregates view) and RLS SQL, project URL + publishable anon key entered in app only (stored locally on the phone, never in repo/catalog/chat), service_role warning + rejection, Test connection against Supabase REST, NOT CONFIGURED status until filled. Ratings/reviews/downloads sync to Supabase REST (PostgREST) when configured; honest labels otherwise.
- Real R2 BLE screenshot (owner's phone, status bar + paired-device list cropped for privacy) replaces the first branded shot; Iris shots are approved HTML-preview screenshots; other apps keep branded graphics labelled PREVIEW in the catalog `shotsNote` shown on the detail page. No verified app video exists yet, so video preview honestly stays "No video preview yet".
- Local new-app/new-version notifications: the 12-hour WorkManager check now also notifies when the catalog gains a new app id or a version bump versus last seen. Instant server push (FCM) is labelled NOT CONFIGURED.
- Voice search: mic button in Search (system speech recognizer), fills the query, graceful message if no recognizer.
- App compare: Apps > Compare two apps, side-by-side version/size/category/rating/downloads/status/what's new with install buttons.
- Wi-Fi only downloads toggle (Profile, persisted): downloads blocked on mobile data with a clear message.
- Parental PIN lock for installs (Profile): 4-6 digit PIN stored as a salted SHA-256 hash locally, required before every install when enabled, wrong PIN blocked. Local lock only.
- Store self-update banner (Home/Updates/Profile) when the catalog `storeVersionCode` is newer than installed; Update downloads the permanent APK through the same queue/safety/PIN flow. Catalog fields `storeDownloadUrl`, `storeSizeBytes`, `storeSha256` describe the store APK.


## v2.2.0

- Update calendar: expected next-update dates estimated from each app's catalog release history (average gap, one-week floor), clearly labelled not a promise.
- Download priority: reorder the waiting queue (Next / up / down) in the queue card and Updates tab.
- Search widget: home-screen widget opening Search in one tap, plus the existing long-press Search shortcut.
- Icon badge: quiet notification carrying the update count so launchers that support badges show it on the R2 Store icon; toggle in Profile.
- Offline catalog date: when the catalog was last downloaded and whether the live, saved or bundled copy is in use.
- Support link (catalog `supportUrl`, per-app override), in-app Privacy policy and Terms pages.
- Uninstall shortcut on app pages (Android's own uninstall screen) and Clear cache (image/temporary/saved-catalog cache with sizes; downloads and user data kept).

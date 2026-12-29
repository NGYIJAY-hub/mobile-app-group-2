# AwasUM

Android campus climate-hazard monitoring and community reporting application for Universiti Malaya. The primary target is SDG 13.1 (disaster resilience), supported by SDG 6.b (community participation) and SDG 13.3 (climate education).

## Open and run

Open this repository's root folder in Android Studio. The app uses Kotlin, XML, and the application ID `com.example.umdisasteralert`. Use JDK 25 and Android SDK 37, as configured by the existing project, and sync Gradle.

Run the `app` configuration on an emulator or connected Android device. Dashboard is the starting screen. Use the bottom navigation to visit Alerts, Map, Reports and Safety. The toolbar overflow menu opens the restricted Admin workspace preview.

```sh
bash ./gradlew :app:assembleDebug :app:testDebugUnitTest
bash ./gradlew :app:connectedDebugAndroidTest
```

The second command requires a running emulator or connected device.

## UI preview

The six modules use a navy, gold and white institutional design in native Android XML layouts, with blue, teal and lavender informational accents, colour-coded status labels, and illustrations for current and forecast weather. Both marks sit directly on the continuous navy toolbar, using UM's official reverse-white logo and a white rendering of the published faculty mark.

| Module | Preview behaviour |
|---|---|
| Dashboard | Current modeled weather, hourly rainfall, US AQI, PM2.5 and PM10, six-hour forecast, prototype rainfall indicator, national weather notices, JPS river levels and campus rainfall, and manual refresh. |
| Alerts | Current METMalaysia national notices with affected areas and validity periods, severity guide, history state and device-local hazard and zone preferences. The JPS alert integration includes a notification channel and an emergency dialog. |
| Campus map | Interactive MapLibre street map of UM with OpenStreetMap tiles, campus locations grouped by category, nearby JPS river gauges, campus rainfall, hazard filters, and selectable markers. Report creation can prefill a selected location. |
| Community reports | Category, location, description and photo fields. Keyword-based category suggestions and a validated local report review. |
| Safety | Emergency contact dialer, flood, heavy rain and haze guides, official links and assembly-point/announcement state. |
| Admin | Restricted workspace, report status overview and disabled management actions pending authentication. |

Weather, air quality, national weather notices and JPS hydrology observations are connected to public feeds. Official Malaysian air-quality station readings, campus incident feeds and report submission are awaiting integration. Report photos and form details are used locally for preview.

## WIA2007 UI scope

| Course material | Where to find it in AwasUM |
|---|---|
| Lectures 3–4, layouts, views and widgets | `res/layout/` uses XML layout containers, text and image views, buttons and scrolling. `fragment_reports.xml` uses a `Spinner` with an `ArrayAdapter` and `EditText` fields. `fragment_map.xml` uses radio groups for hazard and campus location filters. `fragment_alerts.xml` uses switches and checkboxes. |
| Lectures 5–6, fragments and navigation | `activity_main.xml` hosts the AppCompat `Toolbar`, `NavHostFragment` and `BottomNavigationView`. `app_nav_graph.xml` links the six screen fragments. A `Bundle` passes the selected campus location into the report form. |
| Lecture 7, UI accessibility | The report form associates field labels with inputs, announces category validation errors and gives controls a 48 dp minimum touch target. The dashboard and map display textual status labels alongside colour. |
| Lecture 8, data storage | Alerts saves hazard and zone preferences using `SharedPreferences`. |
| Lecture 10, location | `MapFragment.kt` follows the lecture's `MapView` pattern for loading a map, handling its lifecycle, and responding to marker selections. The lecture demonstrates Google Maps SDK. AwasUM uses MapLibre with OpenStreetMap tiles for its campus map. |
| Lecture 12, permissions | The manifest declares Internet access for the map and live feeds and notification permission for JPS alerts. The reporting screen opens Android's system picker for the selected photo. |

The live feed clients and MapLibre are integrations behind the XML screens. For a UI walkthrough, start with `activity_main.xml`, `app_nav_graph.xml` and `fragment_reports.xml`, then trace the click listeners and report validation in `ReportFragment.kt`.

### AI usage log entry for the UI scope review

- **Tool** Codex.
- **Prompt** “in refference to this, please ensure all the UI structure is within our knowledge scope.” The prompt included the WIA2007 lectures and group project brief.
- **Use** Compared the existing UI to the lectures and refined the layouts and related event handlers. In particular, the report form now uses a spinner and standard text fields, and map filters use radio buttons.
- **Verification** The build and emulator tests exercise app navigation, map-to-report prefilling, form validation and local alert preferences. The team should record its own walkthrough, testing and subsequent changes in the submission log.

### Branding and safety sources

- [Universiti Malaya corporate identity](https://ebook.um.edu.my/cco/identiti-korporat/files/basic-html/page13.html) and [official reverse-white UM logo](https://www.um.edu.my/images/Logo-UM-Putih-menegak.png).
- [FSKTM postgraduate kit, page 23](https://fsktm.um.edu.my/fsktm/doc/postgraduate/7.%20POSTGRADUATE%20KIT.pdf), source of the FSKTM logo.
- [UM emergency hotline](https://portal.um.edu.my/info/emergency-hotline) and [UM Security Office](https://registrar.um.edu.my/security-office).
- [NADMA flood safety guidance](https://www.nadma.gov.my/bm/media-2/infografik-dan-poster/7535-langkah-selamat-ketika-banjir), [METMalaysia thunderstorm guidance](https://www.met.gov.my/en/pendidikan/fenomena-cuaca/) and [Ministry of Health haze guidance](https://jknperak.moh.gov.my/jkn/v2/index.php/en/makluman-hebahan-terkini/jerebu-lindungi-diri-keluarga-anda).

## Connected environmental feeds

| Source | Data |
|---|---|
| [Open-Meteo Weather Forecast API](https://open-meteo.com/en/docs) | Current modeled temperature, humidity, wind and WMO condition code, hourly forecasts, rainfall totals and rain probabilities at the approximate UM campus centre (3.1208° N, 101.6564° E). |
| [Open-Meteo Air Quality API](https://open-meteo.com/en/docs/air-quality-api) | CAMS global model US AQI and estimated PM2.5/PM10 concentrations for the area. Official Malaysian station API/IPU is published by [DOE APIMS](https://eqms.doe.gov.my/APIMS/main/). |
| [METMalaysia weather warning API via data.gov.my](https://developer.data.gov.my/realtime-api/weather.en) | Current national notices, filtered by their validity time. Read individual affected areas for relevance to UM. |
| [JPS Public InfoBanjir map](https://publicinfobanjir.water.gov.my/full/?lang=en) | Latest published river levels, severity, sensor status, trends and observation times for Bukit Putra, Jalan Ang Seng, Penchala Jalan 222 and Jambatan Petaling F2. UM (F2) supplies campus rainfall observations. |
| [OpenStreetMap](https://www.openstreetmap.org/copyright) | Interactive street basemap, rendered by MapLibre Native using on-demand raster tiles with attribution. |

The public endpoints use HTTPS and require no API key for this non-commercial student project. Open-Meteo provides modeled conditions for the campus area. Hourly precipitation is the modeled total for the last completed hour; that value, when fresh, is passed to the inherited prototype rainfall thresholds. Actual campus flood status requires verified water levels and other evidence.

The dashboard, alerts and map share an activity-scoped ViewModel. Weather, air quality and notices refresh every five minutes while these screens are visible. JPS hydrology refreshes every fifteen minutes, with manual refresh available on the dashboard. The Refresh button supports manual retries with a 15-second minimum interval. Times are shown in MYT. Failed refreshes preserve last-known readings for the current session with their freshness labelled. Missing readings display an em dash. River observations older than 60 minutes are marked stale. JPS water levels are elevations in metres above mean sea level. UM (F2) measures rainfall only, and determining actual campus inundation requires local evidence. Campus coordinates are fixed.

## Project structure

| Location | Responsibility |
|---|---|
| `MainActivity.kt` | Hosts the app layout, handles window insets and connects navigation. |
| `navigation/AppNavigation.kt` | Connects the branded toolbar and bottom navigation to Jetpack Navigation. |
| `res/navigation/app_nav_graph.xml` | Declares all six destinations. |
| `dashboard/`, `alerts/`, `map/`, `reports/`, `safety/`, `admin/` | Module fragments, with matching XML layouts in `res/layout/`. |
| `res/values/colors.xml`, `res/values/ui_styles.xml` | Shared colour and typography resources. |
| `res/drawable-nodpi/` | Official university and faculty logo assets. |
| `data/model/`, `data/repository/`, `viewmodel/`, `utils/` | Environmental feed models, HTTPS repository, shared EnvironmentViewModel and campus-time/presentation utilities. |
| `logic/` | Existing Java business-logic prototypes. |

## Existing logic inherited from the repository

- `FloodRiskService` and `RiskLevel` classify rainfall and build example alert messages. Zone rainfall is simulated, and the prototype thresholds need validation before use with live sources.
- `ReportClassifier` suggests categories using English and Malay keywords, estimates severity and validates report input. The report form connects the keyword suggestion and input validation. ML Kit image labelling remains a future integration.
- `AuthValidator` checks UM email format and password rules. User authentication and roles require a backend.
- `ChatbotService` uses keyword-based replies. It is a prototype awaiting AI service integration.
- `RouteSafetyChecker` uses simulated routes and zone risks. Route checking is outside the current six-module scope.

The existing logic and unit tests are retained. Simulated rainfall and route values are excluded from live data displays.

## Team handoff

- **UI developer** — review the six drafted native layouts, refine the design and keep the navigation IDs and accessibility labels stable.
- **Database developer** — agree the model and repository contracts, then implement authentication, authoritative roles, incident storage and status updates, verification, announcements and safety content.
- **Programmer** — validate prototype rainfall thresholds, connect official air-quality station data, connect alert preferences to notifications, integrate report services and ML Kit, and enforce administrator permissions at the data layer.

All six module destinations are declared in the navigation graph. Jetpack Navigation fragment and UI libraries are added through the version catalog.

# AwasUM UI development walkthrough

AwasUM is an Android campus climate-hazard monitoring and community reporting app for Universiti Malaya. Its UI supports three common tasks. A campus user can check current conditions, explore a location on the map, and report an observation. The team can demonstrate the report review workflow on the same device.

## How the screens are built

The app uses Android Views and XML. Each screen has an XML file defining its layout and a Kotlin Fragment that handles user actions. Android Studio's Layout Editor can open the XML files in **Design**, **Split**, or **Code** view.

[MainActivity.kt](../app/src/main/java/com/example/umdisasteralert/MainActivity.kt) loads [activity_main.xml](../app/src/main/res/layout/activity_main.xml). The layout places a toolbar at the top, a fragment container in the middle, and the bottom navigation bar underneath. [app_nav_graph.xml](../app/src/main/res/navigation/app_nav_graph.xml) tells the navigation component which Fragment belongs to each destination. [AppNavigation.kt](../app/src/main/java/com/example/umdisasteralert/navigation/AppNavigation.kt) connects the menu item IDs to those destinations, updates the toolbar label, and shows an Up arrow in Admin and map selection.

The screen layouts use vertical `LinearLayout` groups inside a `ScrollView`. Horizontal rows hold related items such as the rainfall and air quality cards. Map filter controls and campus location buttons can scroll sideways when the choices exceed the screen width. To locate the code for a widget, find its `android:id` in the XML and search for the corresponding `R.id` in its Fragment. A `setOnClickListener` usually connects a button to its action.

## Visual design and accessibility

The shared [colour resources](../app/src/main/res/values/colors.xml) define the UM-inspired navy, gold and white palette, with teal, blue and lavender accents to help distinguish information. The toolbar combines the AwasUM mark with the UM and FSKTM marks. Weather illustrations and hazard icons use drawable resources. Rounded cards, button states and text appearances are defined once in [ui_styles.xml](../app/src/main/res/values/ui_styles.xml) and the [drawable resources](../app/src/main/res/drawable/), so changes can be reused across screens.

Primary buttons highlight the action that advances a task, such as reviewing a report. Outlined buttons handle secondary actions, such as choosing a location or photo. Status text accompanies colour in the dashboard, map and report history. The reporting form connects visible labels to inputs using `android:labelFor`, gives its main controls a minimum 48 dp height, and displays specific validation errors. Decorative artwork is excluded from accessibility focus where it repeats nearby text. The layouts use scalable text and scrolling so longer content can reflow.

## The six screens

| Screen | What the UI does | Where to read the code |
|---|---|---|
| Dashboard | Shows modeled weather and air quality, nearby river levels, the hourly forecast and national weather notices. Refresh updates the displayed data. The screen shows an explicit loading, stale or unavailable state when appropriate. | [Dashboard layout](../app/src/main/res/layout/fragment_dashboard.xml), [DashboardFragment](../app/src/main/java/com/example/umdisasteralert/dashboard/DashboardFragment.kt) |
| Alerts | Shows METMalaysia national notices and a severity guide. Android switches and checkboxes save device preferences through `SharedPreferences`. | [Alerts layout](../app/src/main/res/layout/fragment_alerts.xml), [AlertsFragment](../app/src/main/java/com/example/umdisasteralert/alerts/AlertsFragment.kt) |
| Campus map | Hosts MapLibre's interactive map in an XML container. Radio groups change the displayed hazard layer or campus location category. Landmark and gauge selections update the location card. | [Map layout](../app/src/main/res/layout/fragment_map.xml), [MapFragment](../app/src/main/java/com/example/umdisasteralert/map/MapFragment.kt) |
| Reports | Uses a `Spinner` backed by an `ArrayAdapter`, two `EditText` fields, a system photo picker, a review dialog and a list of saved reports. | [Reports layout](../app/src/main/res/layout/fragment_reports.xml), [ReportFragment](../app/src/main/java/com/example/umdisasteralert/reports/ReportFragment.kt) |
| Safety | Groups emergency contacts and hazard guidance into cards. Each call button opens the dialer. The guides open standard Android dialogs. | [Safety layout](../app/src/main/res/layout/fragment_safety.xml), [SafetyFragment](../app/src/main/java/com/example/umdisasteralert/safety/SafetyFragment.kt) |
| Admin | Shows local report counts and a review queue. Each row opens the saved location, description, status and optional photo. The available buttons depend on the report's current status. | [Admin layout](../app/src/main/res/layout/fragment_admin.xml), [AdminFragment](../app/src/main/java/com/example/umdisasteralert/admin/AdminFragment.kt) |

## Follow a report from form to review

1. Open **Reports** and choose a hazard category. **Suggest category** checks the description for keywords and selects a suggested value in the spinner. The reporter can change that selection.
2. Enter the campus location or tap **Choose on map**. Map opens in selection mode. Tap a campus marker, campus place or gauge and then the **Use** button. The map sends the selected name back via a Fragment Result containing a `Bundle`. The submitted form keeps the rest of the draft. Users can also start from **Report at this location** on the main map.
3. Add an optional image with the system picker. The app decodes a scaled copy, displays the preview and prepares a small JPEG. The form validates the category, location and description when the user taps **Review report**.
4. **Submit report** saves a row with status **Pending verification**. The optional photo is saved in the same Room row, so the submitted report can open after the original photo URI becomes unavailable. The history list reads text and timestamps. It loads the photo when a user opens the details.
5. Open **Admin** through the toolbar menu on the same device. Tap a pending report, review its evidence and confirm **Verify** or **Reject**. A verified report can move to **Resolved**. The DAO updates the row only if it still has the status shown in the review dialog. Reopen **Reports** to see the decision.

[ReportEntity.java](../app/src/main/java/com/example/umdisasteralert/data/local/ReportEntity.java) defines the table. [ReportDao.java](../app/src/main/java/com/example/umdisasteralert/data/local/ReportDao.java) declares the insert, lookup and status update. [ReportDatabase.java](../app/src/main/java/com/example/umdisasteralert/data/local/ReportDatabase.java) opens Room's on-device SQLite database. The Fragments run storage operations on an I/O dispatcher and update their Views after those operations finish. The Admin workspace is a local demo that anyone using the same app installation can open. A shared campus moderation service would need server-side accounts, roles and synchronization.

## WIA2007 course connections

| Lecture | What to explain during the demo |
|---|---|
| 3 and 4, layouts and widgets | Point out the layout hierarchy, the spinner's adapter, the text inputs, button listeners and how the screen displays saved rows. |
| 5 and 6, fragments and app navigation | Show the fragment container, navigation graph, toolbar and bottom navigation menu. Follow the map location through a `Bundle` into Reports. |
| 7, UI accessibility | Show persistent labels, text status indicators, validation feedback and scrollable screens. |
| 8 and 9, storage | Explain the difference between simple preferences and structured report records. Trace the Room entity, DAO and database. |
| 10 and 12, location and permissions | Show the campus `MapView` and explicit map selection. The Android system picker grants access to the selected image. |

MapLibre and the public environmental feeds are integration work beyond the lecture examples. Their results are presented through the same XML widgets as other app data. An instructor can follow the report workflow without a live feed by typing a campus location and viewing the saved report on the same device.

## Verification and team handoff

The instrumentation suite exercises the six-screen navigation, map-to-report location selection, form validation, saved preferences, local submission and Admin verification. The Room test closes and reopens a test database, checks that photo bytes persist, and verifies that a second decision with an outdated status cannot overwrite the first. Run the commands in the [README](../README.md) and record the team's own walkthrough and test results before submission.

### AI usage log entry for this work

- **Tool** Codex.
- **Prompts** “can you now build the local reporting backend using Room for on-device storage, and keep the report submission and admin verification flow within our WIA2007 knowledge scope?” and “could i also get a full explanation regarding the UI development”.
- **Use** Assisted with the Room classes, map result handling, report and admin screen updates, test coverage, and this documentation. Automated tests use synthetic reports and photos. The team can record its own walkthrough, feedback and subsequent changes in the submission log.

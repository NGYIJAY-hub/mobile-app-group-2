# WIA2007 AI Usage Log

This log records Codex assistance visible in the AwasUM project conversation. Add any tools and prompts used outside that conversation before submitting the appendix. Record team verification and modifications with the tester or author, date, device or commit, and evidence.

## Android UI and campus data

- **Tool** Codex.
- **Prompts** “can you now draft the actual UI for all six modules so i can see how the complete app would look in android studio?”, “i want the UI to follow a blue, gold and white theme in similarity to UM's official website. Inclusive of FSKTM logo and UM Logo”, “can you now integrate the live weather and air quality APIs and make the dashboard display actual data?”, and “can you now integrate an actual interactive map of UM campus and display live flood and river water level data on the map and dashboard?”
- **Use** Assisted with six screen layouts, navigation, branding and environmental feeds, including the campus map and JPS gauge displays. Follow-up prompts asked for a more compact branded header and clearer visual cues.
- **Available verification** The repository contains the navigation, environmental data and hydrology instrumentation suites. The [project guide](PROJECT.md) provides the run commands and data source details. Add the team’s observed results and design revisions.

## Course scope review

- **Tool** Codex.
- **Prompt** “in refference to this, please ensure all the UI structure is within our knowledge scope.” The prompt included the WIA2007 lectures and group project brief.
- **Use** Compared the UI with the lectures and refined layouts and related event handlers. Examples include the Reports spinner and text fields, and radio-button map filters.
- **Available verification** Build and emulator checks covered app navigation, map-to-report prefilling, form validation and local alert preferences. Add the team’s walkthrough, testing and any subsequent changes.

## Local reporting and walkthrough

- **Tool** Codex.
- **Prompts** “can you now make the community reporting module fully functional so users can upload photos, select locations on the map and submit reports for admin verification?”, “can you now build the local reporting backend using Room for on-device storage, and keep the report submission and admin verification flow within our WIA2007 knowledge scope?”, and “could i also get a full explanation regarding the UI development”.
- **Use** Assisted with Room classes, map result handling, the report and admin screens, test coverage and the [UI development walkthrough](WIA2007-UI-development.md). This implementation is a single-device prototype.
- **Available verification** The automated tests use synthetic reports and photos to exercise persistence and review. Add team-run test results and any modifications.

## Reporting screenshots and submission planning

- **Tool** Codex.
- **Prompts** “can i get screenshots of the full reporting flow, from choosing a location and adding a photo to admin verification and the updated status in Reports?” and “help”, following the team’s presentation and report allocation and the attached WIA2007 brief.
- **Use** Created a synthetic evidence image and captured nine screenshots of the actual Android emulator. Prepared a presentation and report planning outline, a requirements cross-reference and proposed test methods.
- **Available verification** The screenshots show the simulated DTC report moving from Pending verification to Verified on one installation. Enter actual audience feedback and team-run test results if these materials are used in the assessment.

## Course-aligned code cleanup

- **Tool** Codex.
- **Prompt** “can u ensure the code are aligned with what we have learnt and remove any comments and make it look like its student-level-made”
- **Use** Compared the app’s widgets, navigation and storage with WIA2007 Lectures 4–6 and 8–9. Rewrote the Reports spinner setup, map location handoff and preference saving as direct steps, and removed routine comments from the app source, tests and build settings.
- **Verification** Compared the active backup rules and Gradle settings before and after the cleanup. On the on-device reporting version, before merging the Supabase integration, the debug app built successfully and six unit tests and eleven Android emulator tests passed. The suites cover navigation, saved preferences and same-device report review. Add the team’s own walkthrough and any subsequent edits.

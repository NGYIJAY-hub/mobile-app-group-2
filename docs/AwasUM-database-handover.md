# AwasUM database integration

Team setup and verification record · 31 December 2026  
Android project `mobile-app-group-2` · Branch `feature/database` · Last verified local commit `9f8aa74`

## Start here

Use the existing AwasUM Supabase project with the team's test accounts. The dashboard identifies the project as **Production**. Prefer a separate test project for automated writes. Never use genuine incident details or personal photos in a test. This guide covers connecting the app to the existing database. It does not recreate the schema in a new project.

### Before the branch owner shares the work

1. Run the commands below in Android Studio's PowerShell terminal. Review the file list and configuration locally. Keep local configuration, passwords, private keys and Android Studio preferences out of commits.
2. Share test passwords separately. Check that Git excludes the root local.properties file.

```powershell
git status --short
git log --oneline -9
git diff --name-only 3ef73db^ HEAD
git grep -n -i -E 'supabase|buildConfigField|local.properties|environmentVariable' -- app/build.gradle.kts build.gradle.kts
git check-ignore -v local.properties
git ls-files -- local.properties .env app/.env
```

Review all nine commits for accidental credentials before pushing. If credentials were committed, pause the push and resolve the exposure with the project owner. Do not share raw search output containing values.

### Teammate setup after the branch is published

From an existing clone with a clean working tree, run the following commands. If the team has already merged the feature, use the agreed integration branch instead.

```powershell
git fetch origin
git switch feature/database
git log -1 --oneline
```

Open the project root in Android Studio. In the root `local.properties` file beside `gradlew.bat`, preserve the existing `sdk.dir` line. Add or update these two entries once, replacing the placeholders with the matching project values.

```properties
SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co
SUPABASE_PUBLISHABLE_KEY=YOUR_PUBLISHABLE_KEY
```

Keep the values unquoted. Do not commit this file. Never include a secret key, service-role key, password or database connection string. The module script `app/build.gradle.kts` reads both properties into BuildConfig and falls back to empty strings when they are missing. If connection tests fail, check the file location and spelling first. Sync Gradle and rebuild using the project wrapper.

```powershell
.\gradlew.bat clean assembleDebug testDebugUnitTest
```

Select **app** and an internet-connected emulator. The tested device was Medium Phone API 37. Run the app. Use the test account corresponding to the intended workflow.

| Account | App role | Use |
|---|---|---|
| student01@example.com | user | Existing report history, photos and notifications |
| student02@example.com | user | Separate student account. Keep empty until isolation checks finish |
| admin01@example.com | admin | Review reports and manage campus content |

## How the features connect

| Workflow | Database or storage | Expected behaviour |
|---|---|---|
| Sign in | Supabase Auth, profiles, user_roles | Restore saved sessions and show the admin menu only for administrators |
| Submit | reports | A student's new report belongs to that student and starts PENDING |
| Evidence | report_photos and private report-photos bucket | JPEG up to 1 MiB at user UUID/report UUID/evidence.jpg |
| Review | review_report, reports, report_reviews | PENDING can become VERIFIED or REJECTED. VERIFIED can become RESOLVED |
| Inbox | notifications | Review creates a report update. The recipient can change is_read |
| Announcements | announcements | Admins manage drafts. Published, unexpired notices appear under Alerts |
| Safety | safety_guides | Published guides appear under Safety. Built-in guides remain available |

## Run the instrumented tests

Run one class at a time with the emulator unlocked. Keep the emulator visible for password prompts. Enter the password for the email shown. The prompt expires after 120 seconds. Save each report before the next run because the output path is reused.

```powershell
$testClass = "SupabaseConnectionTest"
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.umdisasteralert.$testClass"
Start-Process ".\app\build\reports\androidTests\connected\debug\index.html"
```

Change the first line to the class you need and rerun the block. Check the Classes tab and failure count. If a run fails, inspect the first exception before retrying.

| Class | Expected tests | Recorded result |
|---|---:|---|
| SupabaseConnectionTest | 3 | 3 passed, 0 skipped, 2.277 s |
| AuthRepositoryTest | 5 | 5 passed, 0 skipped, 45.427 s |
| SessionManagerTest | 5 | 5 passed, 0 skipped, 0.281 s |
| CloudReportRepositoryTest | 2 | 2 passed, 0 skipped, 41.477 s |

Across four separate instrumented test runs, **15 of 15 tests passed**, with zero failures and zero skipped. The clean build and local unit test command succeeded. No local unit test count was recorded.

**Cloud test side effects.** Each complete cloud run leaves two new pending reports and one sample JPEG with its metadata. The tests use independent UUIDs. Check the exact test IDs with the project owner before any cleanup. Avoid deleting records by location alone. For a presentation, use clearly marked test records and avoid publishing test content to real users.

## Manual checks and access controls

- Student 01 submitted a report, viewed evidence and saw administrator decisions. The inbox dropped from five unread to four after one item was opened. Supabase showed the matching read flag.
- An admin published a draft announcement. The student could read it before expiry. After refresh the expired item disappeared for the student and remained marked expired for the admin. Editing the title and priority and deleting the test item were confirmed.
- The safety guide was hidden as a draft, published with a source URL, edited, unpublished and deleted. The database table was empty after deletion.
- The review covered 18 row policies across eight public tables and storage.objects. RLS was enabled on all nine. Of 24 checked columns, the authenticated role could directly update notifications.is_read and profiles.full_name and faculty. No direct UPDATE grants were observed on reports or user_roles.
- Student 02 saw no reports or notifications and no admin menu. Under the simulated authenticated Student 02 database session, reports, notifications, photo metadata, reviews and report-photo objects each returned zero rows. One profile and one role were visible.
- The simulated Student 02 call to review_report with a null report ID returned the expected administrator-only denial before report lookup. No real report was targeted. This checks the authorization guard for that call. It does not establish every possible access path or prove access controls for every pair of users.

## Handover checklist

- [x] Confirmed both setting names and root configuration file on the feature branch.
- [x] Confirmed all 15 results from the four Gradle test summaries.
- [ ] Review tracked configuration and commit history for secrets. Leave local IDE files unstaged.
- [ ] Push the feature branch to the agreed remote and open a pull request against the team's chosen branch.
- [ ] Have a teammate build from a clean checkout, sign in and repeat one student and one admin workflow.
- [ ] Agree on retention or cleanup of test records with the project owner.

[Supabase API key guidance](https://supabase.com/docs/guides/getting-started/api-keys)

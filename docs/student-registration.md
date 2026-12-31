# AwasUM - Student Registration

## Overview

Student self-registration was implemented using Supabase
Authentication and PostgreSQL, integrated with the existing
AwasUM Android application.

## Registration Features

- UM SiswaMail registration (@siswa.um.edu.my)
- Full name and faculty selection
- Minimum 10-character password
- Password confirmation validation
- Independent password visibility toggles
- Duplicate registration prevention
- Automatic student profile creation
- Automatic student role assignment
- Persistent login sessions
- Logout and session removal

## Database Integration

The implementation uses existing tables:

- auth.users
- public.profiles
- public.user_roles

Authentication triggers:

- awasum_student_gate
- on_auth_user_created
- zzzz_awasum_student_profile

Existing administrator and student accounts are preserved.

## Team Setup

1. Pull the latest main branch after merging.
2. Open the project in Android Studio.
3. Configure local.properties with the shared project settings.
4. Synchronise Gradle.
5. Build and run the application.
6. Select Create account on the login screen.

Required local.properties entries:

SUPABASE_URL=<project-url>
SUPABASE_PUBLISHABLE_KEY=<publishable-key>

Never commit local.properties or secret credentials.

## Authentication Configuration

The demonstration configuration uses:

- Email and password authentication enabled
- New user registration enabled during the demonstration
- Email confirmation disabled
- Anonymous sign-in disabled
- Manual linking disabled

Email ownership is not verified. Anyone can claim an unused
student email address. This configuration is intended for
academic demonstration only. Close registration after the
demonstration and require verified identities before real use.

## Testing Results - 31 December 2026

| Test | Result |
|---|---|
| Automated unit tests | 9/9 passed |
| Manual input validation | 6/6 passed |
| Student registration | Passed |
| Student login | Passed |
| Automatic profile creation | Passed |
| Automatic student role assignment | Passed |
| Duplicate registration attempt | Passed |
| Password visibility controls | Passed |
| Session restoration | Passed |
| Logout persistence | Passed |
| Existing student login | Passed |
| Existing administrator login | Passed |
| Database record count comparison | Passed |

## Database Maintenance

The registration SQL has already been applied to the shared
AwasUM database. Team members should not execute it again.

The registration triggers restrict new account creation,
including dashboard-created accounts, and email changes.

SQL files are retained under supabase/registration for
reference and controlled rollback.

Disable public registration before rollback. The rollback
script removes the additional registration triggers and
functions while retaining existing accounts and records.

## APK Preparation

The group leader should build the APK using the merged
main branch and the original shared Supabase project
configuration, rather than the separate testing project.

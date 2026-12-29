# Contributing to PRESY Offline Studio

## Local development

Use Android Studio, JDK 17 and the Android SDK version specified in the Gradle configuration; sync Gradle.

Read the project [README](README.md) for platform-specific instructions and current limitations.

## Validate a change

`./gradlew testDebugUnitTest assembleDebug` (Windows: `gradlew.bat`).

Check playback notification and queue behavior, book imports, progress, accessibility and widgets on a device. Do not use real personal media as fixtures.

Run the relevant checks before submitting a change. Do not claim an untested platform, deployment or integration is verified.

## Change guidelines

- Keep changes focused and explain the user-facing behavior.
- Preserve existing functionality, accessibility and supported platforms.
- Include relevant tests or manual verification steps.
- Update the README when setup, interfaces, or configuration changes.
- Submit small, descriptive commits. Review the diff for unrelated generated files and confidential information.

## Privacy and security

Keep signing keystores, passwords, local databases, private music/books and app storage out of Git.

Use synthetic test fixtures and never test against a production account or data store without explicit authorization. See [SECURITY.md](SECURITY.md) for how to report security issues.

## Licensing

Review any license and asset credits included with the repository before contributing or redistributing work. If a license has not been supplied, seek the maintainer's permission instead of assuming an open-source license.

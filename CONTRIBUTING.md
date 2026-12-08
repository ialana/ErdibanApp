# Contributing to ErdibanApp

Thanks for your interest in ErdibanApp! Bug reports, ideas, translations and code are all welcome.

## Reporting bugs

[Open an issue](https://github.com/ialana/ErdibanApp/issues/new/choose) using the bug report template. Please include:

- App version (About screen) and where you installed it from (F-Droid or self-built)
- Android version and device
- Server type: Nextcloud Cospend (and its version), IHateMoney, or local project
- Steps to reproduce, what you expected and what happened

Never paste passwords, tokens or private project links in an issue.

## Suggesting features

Open an issue with the feature request template. For bigger changes, please open an issue first to discuss the idea before writing code.

## Translations

Translations live in `app/src/main/res/values-<lang>/strings.xml`. To add or improve a language, open a pull request with the updated file, or an issue with the texts.
Basque (`values-eu-rES`) and Spanish (`values-es-rES`) are maintained in this repository; other languages come from the MoneyBuster community and may be incomplete.

## Code contributions

1. Fork the repository and create a branch from `main`.
2. Build and test with `./gradlew assembleNormalDebug` (JDK 21 and the Android SDK are required; see the README).
3. Write commit messages, code comments and documentation in English.
4. Open a pull request against `main` and fill in the template.

`main` is protected: every change goes through a pull request.

### Dependencies

Dependencies are checked with Gradle dependency verification. If you add or update a dependency, regenerate the verification metadata and commit it:

```
./gradlew --write-verification-metadata pgp,sha256 --export-keys assembleNormalRelease assembleDevDebug
```

Only free software dependencies are accepted (the app is distributed on F-Droid).

## Releases

Releases are tagged `vX.Y.Z` on `main`; F-Droid builds them automatically. Before tagging, bump `versionCode` (`major*10000 + minor*100 + patch`) and `versionName` in `app/build.gradle` and add `fastlane/metadata/android/<locale>/changelogs/<versionCode>.txt`.

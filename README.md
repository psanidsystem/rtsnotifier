# RTS National ID Notifier

Android tablet app project for PSA Cebu operations to:
- import RTS client records from CSV
- group clients by City/Municipality and Barangay
- open the dialer for calling clients
- open the SMS app with a prefilled message
- monitor call outcome and SMS status locally using Room

## Core flow
1. Import a CSV file from device storage.
2. Preview valid, invalid, no-number, and duplicate rows.
3. Save valid rows to the local database.
4. Review clients by area.
5. Tap **Call** to open the dialer.
6. Encode the call result.
7. Tap **Send SMS** to open the messaging app with a prefilled template.
8. Mark whether the SMS was sent.

## CSV header format
Preferred import header:

```csv
TRN,RTS NO.,FULL NAME,ADDRESS,MUNICIPALITY,BARANGAY,CONTACT NUMBER,STATUS,IN-APP-STATUS,DATE CLAIMED
```

Example:

```csv
TRN,RTS NO.,FULL NAME,ADDRESS,MUNICIPALITY,BARANGAY,CONTACT NUMBER,STATUS,IN-APP-STATUS,DATE CLAIMED
72200204900295420211014045504,RTS-001,JUAN DELA CRUZ,PUROK 1 MABOLO CEBU CITY,CEBU CITY,MABOLO,09171234567,FOR DELIVERY,READY FOR CONTACT,
```

The importer also accepts tab-delimited exports with the same column names.

## Notes
- This project uses **Jetpack Compose**, **Room**, and **Navigation Compose**.
- Calls use `ACTION_DIAL`, so the system dialer opens and no `CALL_PHONE` permission is required.
- SMS uses `ACTION_SENDTO` with `smsto:` so the user's messaging app opens with a prefilled body.
- For dual-SIM tablets, the app stores the SIM choice in the monitoring record, while the device messaging app handles the actual SIM selection/default routing.

## Open in Android Studio
1. Open the `RTSNationalIdNotifier` folder in Android Studio.
2. Let Gradle sync.
3. If Android Studio asks about a missing Gradle wrapper JAR, use its sync/import option or run `gradle wrapper` once on a machine with Gradle installed.
4. Build and run on your tablet or emulator.

## Main packages
- `data.local` - Room database, DAO, entities
- `data.repository` - repository logic
- `ui` - ViewModel, screens, theme, navigation
- `util` - CSV parser, formatting helpers
- `web-control` - free browser control panel for Google Apps Script + Google Sheets


## Gradle/AGP note
This package was updated to Android Gradle Plugin 8.6.1 with Gradle 8.7 so it matches compileSdk 35. If Android Studio still shows sync errors, set the project JDK to 17 (File > Settings > Build, Execution, Deployment > Build Tools > Gradle).


## Offline Gradle setup
This package is preconfigured to use a local Gradle ZIP at:

`C:/Gradle/gradle-8.7-bin.zip`

Before opening in Android Studio:
1. Download `gradle-8.7-bin.zip` on any internet connection.
2. Create the folder `C:/Gradle/` on your PC.
3. Copy the ZIP file there exactly as `C:/Gradle/gradle-8.7-bin.zip`.
4. Open this project in Android Studio.

If you want to use normal online download later, edit `gradle/wrapper/gradle-wrapper.properties` and change:

`distributionUrl=file:///C:/Gradle/gradle-8.7-bin.zip`

to:

`distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip`

## Free web control
The repository now includes a free browser-based control panel in [web-control/README.md](web-control/README.md).

It is designed to:
- run as a Google Apps Script web app
- store data in Google Sheets
- keep the source versioned in GitHub
- stay compatible with the Android app's current Google Sheets report sync

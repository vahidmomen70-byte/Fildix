# FIELDIX

**FIELDIX — Field Geology Data Collection System**

FIELDIX is an Android application for recording, organizing, reviewing, and exporting geological field observations. Each saved waypoint is stored as one unified field record, bringing the six observation sections together under the same `WPT_NO`.

## Product information

| Item | Value |
|---|---|
| Product / brand | FIELDIX |
| Publisher type | Individual (شخص حقیقی) |
| Publisher | V.Momen |
| Contact email | vahidmomen70@gmail.com |
| Website | Not currently available |
| Android application ID | `com.fieldix.app` |
| Current app version | `1.0.1` |
| Version code | `2` |
| Minimum Android API | `26` |
| Target Android API | `35` |

## Main field-entry sections

1. **WP & CS — Waypoint and coordinate information:** waypoint number, date, geologist, profile number, and UTM coordinates.
2. **Lithology — Lithological description:** lithology, colour, colour modifier, and contact.
3. **MIN & ALT — Mineralization and alteration:** mineralization and weak, moderate, and strong alteration fields.
4. **Structural — Structural measurements:** structure, azimuth, dip, calculated dip direction, length, and thickness.
5. **Fault — Fault measurements:** fault type, azimuth, dip, calculated dip direction, and rake.
6. **SMP & DESC — Sample and description:** sample ID, analysis type, BH/TR property, photo number, and field description.

## Data management

- A complete observation is saved as one unified record associated with its `WPT_NO`.
- Saved points can be listed, opened, reviewed, edited, and saved again.
- Field records are stored locally using Room.
- The app does not require every field to be completed before a point can be saved.
- The Settings area includes reference-list import, display preferences, and field-data reset controls.
- Reference suggestions support manual entry; manually entered values are not automatically added to the reference lists.

## Reference lists

The app includes built-in reference data and supports importing reference workbooks through Settings. Individual configurable lists are provided for:

- Rock / lithology
- Colour
- Colour modifier
- Mineral
- Alteration — weak
- Alteration — moderate
- Alteration — strong
- Structure
- Fault type

The project's reference workbook used during development is named **`Abbreviation(2).xlsx`**. The importer reads workbook sheets and their name/abbreviation values; imported lists are stored separately by list category.

## GPS and coordinates

- GPS capture is user-initiated through the coordinate button.
- Horizontal coordinates are calculated from device GPS latitude/longitude using WGS 84 / UTM.
- UTM zone selection is automatic, including Norway and Svalbard zone exceptions.
- `X_UTM` and `Y_UTM` are stored in metres.
- `Z_UTM` is populated from the Android GPS altitude value (WGS 84 ellipsoidal height), in metres.
- The selected UTM zone/hemisphere and reported horizontal accuracy are shown to the user. The zone is not added as an Excel column.

## Excel export

FIELDIX exports the unified point records to **Excel 97–2003 `.xls`** format. The export creates one worksheet named `FIELDIX` and one data row per saved point. Reference-controlled fields are exported using their abbreviations.

The export includes the field columns defined by the application, including `WPT_NO`, date and geologist information, UTM coordinates, lithology, mineralization and alteration, structural and fault measurements, sample/analysis information, photo number, description, and BH/TR property.

## License model

The application supports signed, device-bound activation licenses and a **14-day trial**. License tokens are verified in the app using a public key; the private signing key must remain outside the APK and source repository. The trial and license status are managed locally by the application. After the trial expires without a valid license, new field collection is disabled while previously recorded information and Excel export remain accessible.

License scope, edition, authorized device count, and validity period are determined by the signed license token.

## Technology

- Native Android
- Kotlin
- Jetpack Compose / Material 3
- Room database
- Android location APIs
- JExcelAPI for legacy `.xls` export

## Build

Open the project in Android Studio or use the repository's GitHub Actions workflow to build the Android APK.

The Android application module is located in `app/`.

## Ownership and copyright

FIELDIX is proprietary software.

Copyright (c) V.Momen. All rights reserved.

See [LICENSE.md](LICENSE.md) for the product licensing statement and restrictions. No ownership or redistribution rights are granted except as expressly authorized by the copyright owner.

**Contact:** vahidmomen70@gmail.com

# Google Drive CSV Import

The Import tab now has two built-in Drive CSV download options. No Google API key, Apps Script, or Drive folder setup is needed.

## Built-In Drive Files

Replacement NID CSV:

```text
https://drive.google.com/file/d/1aW7J7ZNp61O-Ur8YT1aV3oK7HxpimPnq/view?usp=sharing
```

RTS PhilIDs CSV:

```text
https://drive.google.com/file/d/1GyFGw4UFT7mb6nDfJLbos2BvAOEjifDr/view?usp=drive_link
```

The app downloads them through Google Drive's direct download endpoint:

```text
https://drive.google.com/uc?export=download&id=FILE_ID
```

## Import Flow

1. Open the Import tab.
2. Tap `Download and Preview` on either `Replacement NID CSV` or `RTS PhilIDs CSV`.
3. Review the preview summary.
4. Tap `Confirm Import`.

The manual `Choose CSV File` button remains available for local files.

## Important Sharing Setting

Both Drive files must be shared as:

```text
Anyone with the link can view
```

If Google Drive returns a web page instead of CSV content, the app will show a message asking you to check the file sharing setting.

## Supported Replacement NID Headers

```text
RTS NO.
TRN
FULL NAME
FIRST NAME
MIDDLE NAME
LAST NAME
SUFFIX
ADDRESS
MUNICIPALITY
BARANGAY
DATE OF RTS
REASON FOR NON-DELIVERY
CONTACT NUMBER
STATUS
DATE CLAIMED
PROOF OF CLAIM
```

If `FULL NAME` is blank, the parser can build it from `FIRST NAME`, `MIDDLE NAME`, `LAST NAME`, and `SUFFIX`.

The app tags imported rows as `Replacement NID` or `RTS National ID`. If a row has a blank barangay, it is still imported under `UNSPECIFIED BARANGAY` so the record remains searchable and visible. Records are treated as unique by `Record Type + TRN`, so the two Drive files can coexist even if a code overlaps.

Rows with claimed remarks are skipped during import. A row is treated as claimed when `DATE CLAIMED` has a value or when `STATUS` / `IN-APP STATUS` contains a claimed remark such as `CLAIMED BY OWNER`. These rows are not saved to the call/SMS queue.

The old bundled `clients_template.csv` is no longer required by Gradle or app startup.

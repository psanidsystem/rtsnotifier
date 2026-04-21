# Google Sheets Report Sync

## Best Setup

Use a Google Apps Script web app attached to your Google Sheet. The Android app sends one JSON payload to the web app, and Apps Script writes the report rows into the Sheet.

This is simpler than putting Google OAuth inside the Android app:

- No Google account sign-in is needed inside the app.
- No service account private key is stored on the phone.
- The Sheet remains owned by your Google account.
- The app sends only clients with recorded call or SMS activity from `action_logs`.

## Google Sheet Tabs

Create one Google Sheet. The Apps Script below will create these tabs automatically if they do not exist.

### Activity_Report

One row per client that has activity. Clients with no call/SMS activity log are skipped.

Headers:

```text
Sync Batch ID
Synced At
Latest Activity At
Client ID
TRN
RTS Number
Record Type
Full Name
Mobile Number
City/Municipality
Barangay
Address
Source Status
Call Status
Call Attempts
Last Called At
SMS Status
Last SMS At
Final Status
SIM Preference
Notes
Activity Type
Activity Count
Latest Action Type
Latest Action Value
Latest Action Remarks
```

### City_Summary

One row per city/municipality with at least one active client.
RTS National ID and Replacement NID rows are summarized separately.

Headers:

```text
Sync Batch ID
Synced At
Record Type
City/Municipality
Active Clients
Call Activity Clients
SMS Activity Clients
Called Clients
Answered
Wrong Number
SMS Sent
For Follow-up
Latest Activity At
```

### Sync_Log

One row per sync attempt.

Headers:

```text
Synced At
Sync Batch ID
Activity Rows
City Summary Rows
Device Source
```

## Apps Script

In your Google Sheet, open `Extensions > Apps Script`, paste this script, then deploy it as a web app.

```javascript
const SPREADSHEET_ID = 'PASTE_GOOGLE_SHEET_ID_HERE';
const SYNC_TOKEN = 'CHANGE_THIS_TO_A_LONG_RANDOM_TOKEN';
const DEVICE_SOURCE = 'RTS National ID Notifier';

const ACTIVITY_SHEET = 'Activity_Report';
const CITY_SHEET = 'City_Summary';
const SYNC_LOG_SHEET = 'Sync_Log';

const ACTIVITY_HEADERS = [
  'Sync Batch ID',
  'Synced At',
  'Latest Activity At',
  'Client ID',
  'TRN',
  'RTS Number',
  'Record Type',
  'Full Name',
  'Mobile Number',
  'City/Municipality',
  'Barangay',
  'Address',
  'Source Status',
  'Call Status',
  'Call Attempts',
  'Last Called At',
  'SMS Status',
  'Last SMS At',
  'Final Status',
  'SIM Preference',
  'Notes',
  'Activity Type',
  'Activity Count',
  'Latest Action Type',
  'Latest Action Value',
  'Latest Action Remarks',
];

const CITY_HEADERS = [
  'Sync Batch ID',
  'Synced At',
  'Record Type',
  'City/Municipality',
  'Active Clients',
  'Call Activity Clients',
  'SMS Activity Clients',
  'Called Clients',
  'Answered',
  'Wrong Number',
  'SMS Sent',
  'For Follow-up',
  'Latest Activity At',
];

const SYNC_LOG_HEADERS = [
  'Synced At',
  'Sync Batch ID',
  'Activity Rows',
  'City Summary Rows',
  'Device Source',
];

function doPost(e) {
  try {
    const payload = JSON.parse((e.postData && e.postData.contents) || '{}');

    if (SYNC_TOKEN && payload.syncToken !== SYNC_TOKEN) {
      return jsonOutput({ ok: false, error: 'Unauthorized sync token.' });
    }

    const spreadsheet = SpreadsheetApp.openById(SPREADSHEET_ID);
    const activityRows = payload.activityRows || [];
    const citySummaries = payload.citySummaries || [];

    writeSheet(
      spreadsheet,
      ACTIVITY_SHEET,
      ACTIVITY_HEADERS,
      activityRows.map(activityToRow),
    );

    writeSheet(
      spreadsheet,
      CITY_SHEET,
      CITY_HEADERS,
      citySummaries.map(cityToRow),
    );

    appendSyncLog(spreadsheet, [
      value(payload.generatedAt),
      value(payload.syncBatchId),
      activityRows.length,
      citySummaries.length,
      DEVICE_SOURCE,
    ]);

    return jsonOutput({
      ok: true,
      activityRows: activityRows.length,
      citySummaries: citySummaries.length,
    });
  } catch (error) {
    return jsonOutput({ ok: false, error: String(error) });
  }
}

function activityToRow(row) {
  return [
    value(row.syncBatchId),
    value(row.syncedAt),
    value(row.latestActivityAt),
    value(row.clientId),
    value(row.trn),
    value(row.rtsNumber),
    value(row.recordType),
    value(row.fullName),
    value(row.mobileNumber),
    value(row.cityMunicipality),
    value(row.barangay),
    value(row.address),
    value(row.sourceStatus),
    value(row.callStatus),
    value(row.callAttempts),
    value(row.lastCalledAt),
    value(row.smsStatus),
    value(row.lastSmsAt),
    value(row.finalStatus),
    value(row.simPreference),
    value(row.notes),
    value(row.activityType),
    value(row.activityCount),
    value(row.latestActionType),
    value(row.latestActionValue),
    value(row.latestActionRemarks),
  ];
}

function cityToRow(row) {
  return [
    value(row.syncBatchId),
    value(row.syncedAt),
    value(row.recordType),
    value(row.cityMunicipality),
    value(row.activeClients),
    value(row.callActivities),
    value(row.smsActivities),
    value(row.calledClients),
    value(row.answered),
    value(row.wrongNumber),
    value(row.smsSent),
    value(row.forFollowUp),
    value(row.latestActivityAt),
  ];
}

function writeSheet(spreadsheet, sheetName, headers, rows) {
  const sheet = spreadsheet.getSheetByName(sheetName) || spreadsheet.insertSheet(sheetName);
  sheet.clearContents();
  sheet.getRange(1, 1, 1, headers.length).setValues([headers]);

  if (rows.length > 0) {
    sheet.getRange(2, 1, rows.length, headers.length).setValues(rows);
  }

  sheet.setFrozenRows(1);
  sheet.autoResizeColumns(1, headers.length);
}

function appendSyncLog(spreadsheet, row) {
  const sheet = spreadsheet.getSheetByName(SYNC_LOG_SHEET) || spreadsheet.insertSheet(SYNC_LOG_SHEET);

  if (sheet.getLastRow() === 0) {
    sheet.getRange(1, 1, 1, SYNC_LOG_HEADERS.length).setValues([SYNC_LOG_HEADERS]);
    sheet.setFrozenRows(1);
  }

  sheet.appendRow(row);
}

function value(input) {
  return input === null || input === undefined ? '' : input;
}

function jsonOutput(object) {
  return ContentService
    .createTextOutput(JSON.stringify(object))
    .setMimeType(ContentService.MimeType.JSON);
}
```

## Deploy The Web App

1. Copy the Sheet ID from the Google Sheet URL. It is the long value between `/d/` and `/edit`.
2. Paste it into `SPREADSHEET_ID`.
3. In Apps Script, click `Deploy > New deployment`.
4. Select `Web app`.
5. Set `Execute as` to `Me`.
6. Set access to `Anyone` if the Android app will sync without Google sign-in.
7. Copy the web app URL ending in `/exec`.

Keep the URL and token private. The token is a lightweight guard for this workflow, not bank-grade security.

## Configure The Android App

Add these lines to `local.properties`:

```properties
googleSheetWebAppUrl=https://script.google.com/macros/s/YOUR_DEPLOYMENT_ID/exec
googleSheetSyncToken=CHANGE_THIS_TO_THE_SAME_LONG_RANDOM_TOKEN
```

Then rebuild and reinstall the app.

## Sync Behavior

- The button is in the Reports tab.
- It syncs only clients with at least one row in `action_logs`.
- `Activity_Report` and `City_Summary` are refreshed as a clean snapshot every sync.
- `Sync_Log` is appended so you can see when syncs happened.
- If there is no activity, the app shows `No activity found. Nothing to sync yet.`

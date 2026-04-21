# RTS Notifier Web Control

Free browser-based control panel for the `RTS National ID Notifier` project.

This web app is designed to run on **Google Apps Script** and store its data in **Google Sheets**, while the source stays versioned in GitHub.

## What it includes

- summary dashboard for queue status
- filterable client table
- side-panel editor for client updates
- CSV import for new records
- editable SMS templates
- recent activity feed
- compatibility with the Android app's existing report sync payload

## Files

- `Code.gs` - app constants and server entry points
- `Dashboard.gs` - sheet logic, imports, template storage, activity logs
- `ReportSync.gs` - Android report sync handler
- `Index.html` - browser UI
- `Styles.html` - UI styling
- `Scripts.html` - client-side behavior
- `appsscript.json` - Apps Script manifest

## Deploy manually in Google Apps Script

1. Create a new Google Sheet.
2. Open `Extensions > Apps Script`.
3. Delete the default `Code.gs`.
4. Create files in Apps Script with the same names as the files in this folder.
5. Copy each file's contents from GitHub into the matching Apps Script file.
6. In Apps Script, open `Project Settings`.
7. Under `Script properties`, add:

```text
SYNC_TOKEN=your-long-random-token
```

8. Click `Deploy > New deployment`.
9. Choose `Web app`.
10. Set `Execute as` to `Me`.
11. Set access to the narrowest option you want:
    - `Only myself` for private use
    - or a restricted Google Workspace audience if your team shares one domain
12. Copy the deployed URL.

## Connect the Android app report sync

Use the same deployed Apps Script web app URL in your Android project's `local.properties`:

```properties
googleSheetWebAppUrl=https://script.google.com/macros/s/YOUR_DEPLOYMENT_ID/exec
googleSheetSyncToken=YOUR_LONG_RANDOM_TOKEN
```

That keeps the existing Android report sync working while the new browser dashboard uses the same spreadsheet.

## CSV import format

Best supported headers:

```text
TRN,RTS NO.,FULL NAME,ADDRESS,MUNICIPALITY,BARANGAY,CONTACT NUMBER,STATUS,IN-APP-STATUS,DATE CLAIMED
```

The importer also tries to understand:

- `FIRST NAME`
- `MIDDLE NAME`
- `LAST NAME`
- `SUFFIX`

Claimed rows are skipped automatically. Rows without a contact number are skipped so the queue remains actionable.

## Notes

- This setup is free to host, but still subject to Google Apps Script and Google Sheets quotas.
- The browser UI is hosted inside Apps Script, not GitHub Pages, to avoid cross-origin issues and keep the free stack simpler.
- If you want later, this can be upgraded to a Supabase or Render backend without losing the GitHub repo history.

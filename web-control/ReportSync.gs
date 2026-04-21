function doPost(e) {
  ensureSheets_();

  try {
    const payload = JSON.parse((e.postData && e.postData.contents) || '{}');

    if (payload && (payload.activityRows || payload.citySummaries)) {
      return handleAndroidReportSync_(payload);
    }

    return jsonOutput_({
      ok: false,
      error: 'Unsupported POST payload.',
    });
  } catch (error) {
    return jsonOutput_({
      ok: false,
      error: String(error),
    });
  }
}

function handleAndroidReportSync_(payload) {
  const configuredToken = PropertiesService
    .getScriptProperties()
    .getProperty('SYNC_TOKEN');

  if (configuredToken && sanitizeText_(payload.syncToken) !== configuredToken) {
    return jsonOutput_({
      ok: false,
      error: 'Unauthorized sync token.',
    });
  }

  const activityRows = Array.isArray(payload.activityRows) ? payload.activityRows : [];
  const citySummaries = Array.isArray(payload.citySummaries) ? payload.citySummaries : [];

  replaceSheetRows_(
    REPORT_ACTIVITY_SHEET,
    REPORT_ACTIVITY_HEADERS,
    activityRows.map(activityReportRowToValues_),
  );

  replaceSheetRows_(
    REPORT_CITY_SHEET,
    REPORT_CITY_HEADERS,
    citySummaries.map(citySummaryToValues_),
  );

  getSheetByName_(REPORT_SYNC_LOG_SHEET).appendRow([
    sanitizeText_(payload.generatedAt),
    sanitizeText_(payload.syncBatchId),
    activityRows.length,
    citySummaries.length,
    'RTS National ID Notifier',
  ]);

  return jsonOutput_({
    ok: true,
    activityRows: activityRows.length,
    citySummaries: citySummaries.length,
  });
}

function replaceSheetRows_(sheetName, headers, rows) {
  const sheet = getSheetByName_(sheetName);

  if (sheet.getLastRow() > 1) {
    sheet.getRange(2, 1, sheet.getLastRow() - 1, headers.length).clearContent();
  }

  if (rows.length > 0) {
    sheet.getRange(2, 1, rows.length, headers.length).setValues(rows);
  }

  sheet.setFrozenRows(1);
  sheet.autoResizeColumns(1, headers.length);
}

function activityReportRowToValues_(row) {
  return [
    sanitizeText_(row.syncBatchId),
    sanitizeText_(row.syncedAt),
    sanitizeText_(row.latestActivityAt),
    sanitizeText_(row.clientId),
    sanitizeText_(row.trn),
    sanitizeText_(row.rtsNumber),
    sanitizeText_(row.recordType),
    sanitizeText_(row.fullName),
    sanitizeText_(row.mobileNumber),
    sanitizeText_(row.cityMunicipality),
    sanitizeText_(row.barangay),
    sanitizeText_(row.address),
    sanitizeText_(row.sourceStatus),
    sanitizeText_(row.callStatus),
    sanitizeText_(row.callAttempts),
    sanitizeText_(row.lastCalledAt),
    sanitizeText_(row.smsStatus),
    sanitizeText_(row.lastSmsAt),
    sanitizeText_(row.finalStatus),
    sanitizeText_(row.simPreference),
    sanitizeText_(row.notes),
    sanitizeText_(row.activityType),
    sanitizeText_(row.activityCount),
    sanitizeText_(row.latestActionType),
    sanitizeText_(row.latestActionValue),
    sanitizeText_(row.latestActionRemarks),
  ];
}

function citySummaryToValues_(row) {
  return [
    sanitizeText_(row.syncBatchId),
    sanitizeText_(row.syncedAt),
    sanitizeText_(row.recordType),
    sanitizeText_(row.cityMunicipality),
    sanitizeText_(row.activeClients),
    sanitizeText_(row.callActivities),
    sanitizeText_(row.smsActivities),
    sanitizeText_(row.calledClients),
    sanitizeText_(row.answered),
    sanitizeText_(row.wrongNumber),
    sanitizeText_(row.smsSent),
    sanitizeText_(row.forFollowUp),
    sanitizeText_(row.latestActivityAt),
  ];
}

function jsonOutput_(object) {
  return ContentService
    .createTextOutput(JSON.stringify(object))
    .setMimeType(ContentService.MimeType.JSON);
}

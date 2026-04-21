function ensureSheets_() {
  ensureSheet_(CLIENT_SHEET, CLIENT_HEADERS);
  ensureSheet_(ACTIVITY_SHEET, ACTIVITY_HEADERS);
  ensureSheet_(TEMPLATE_SHEET, TEMPLATE_HEADERS);
  ensureSheet_(REPORT_ACTIVITY_SHEET, REPORT_ACTIVITY_HEADERS);
  ensureSheet_(REPORT_CITY_SHEET, REPORT_CITY_HEADERS);
  ensureSheet_(REPORT_SYNC_LOG_SHEET, REPORT_SYNC_LOG_HEADERS);
  ensureDefaultTemplates_();
}

function ensureSheet_(sheetName, headers) {
  const spreadsheet = SpreadsheetApp.getActiveSpreadsheet();
  const sheet = spreadsheet.getSheetByName(sheetName) || spreadsheet.insertSheet(sheetName);

  if (sheet.getLastRow() === 0) {
    sheet.getRange(1, 1, 1, headers.length).setValues([headers]);
    sheet.setFrozenRows(1);
    sheet.autoResizeColumns(1, headers.length);
    return sheet;
  }

  const currentHeaders = sheet.getRange(1, 1, 1, headers.length).getValues()[0];
  const needsHeaders = headers.some(function (header, index) {
    return String(currentHeaders[index] || '') !== header;
  });

  if (needsHeaders) {
    sheet.getRange(1, 1, 1, headers.length).setValues([headers]);
    sheet.setFrozenRows(1);
  }

  return sheet;
}

function ensureDefaultTemplates_() {
  const sheet = getSheetByName_(TEMPLATE_SHEET);
  const rows = getDataRows_(sheet);
  if (rows.length > 0) {
    return;
  }

  const now = new Date().toISOString();
  sheet.getRange(2, 1, 2, TEMPLATE_HEADERS.length).setValues([
    ['RTS_SMS', 'RTS National ID Claim Notice', DEFAULT_CLAIM_SMS_TEMPLATE, now],
    ['REPLACEMENT_SMS', 'Replacement NID Pickup Notice', DEFAULT_REPLACEMENT_SMS_TEMPLATE, now],
  ]);
}

function getClients_() {
  const sheet = getSheetByName_(CLIENT_SHEET);
  const rows = getDataRows_(sheet);

  return rows
    .filter(function (row) {
      return !isBlankRow_(row);
    })
    .map(function (row) {
      return {
        clientId: sanitizeText_(row[0]),
        trn: sanitizeText_(row[1]),
        rtsNumber: sanitizeText_(row[2]),
        recordType: sanitizeText_(row[3]) || RECORD_TYPE_OPTIONS[0],
        fullName: sanitizeText_(row[4]),
        mobileNumber: sanitizeText_(row[5]),
        cityMunicipality: sanitizeText_(row[6]),
        barangay: sanitizeText_(row[7]),
        address: sanitizeText_(row[8]),
        sourceStatus: sanitizeText_(row[9]),
        callStatus: sanitizeText_(row[10]) || CALL_STATUS_OPTIONS[0],
        smsStatus: sanitizeText_(row[11]) || SMS_STATUS_OPTIONS[0],
        finalStatus: sanitizeText_(row[12]) || FINAL_STATUS_OPTIONS[0],
        callAttempts: Number(row[13] || 0),
        lastCalledAt: sanitizeText_(row[14]),
        lastSmsAt: sanitizeText_(row[15]),
        simPreference: sanitizeText_(row[16]) || SIM_OPTIONS[0],
        notes: sanitizeText_(row[17]),
        assignedDevice: sanitizeText_(row[18]),
        createdAt: sanitizeText_(row[19]),
        updatedAt: sanitizeText_(row[20]),
      };
    })
    .sort(function (left, right) {
      const leftKey = [
        left.cityMunicipality,
        left.barangay,
        left.fullName,
      ].join('|');
      const rightKey = [
        right.cityMunicipality,
        right.barangay,
        right.fullName,
      ].join('|');
      return leftKey.localeCompare(rightKey);
    });
}

function getTemplates_() {
  const rows = getDataRows_(getSheetByName_(TEMPLATE_SHEET));
  return rows.filter(function (row) {
    return !isBlankRow_(row);
  }).map(function (row) {
    return {
      templateKey: sanitizeText_(row[0]),
      label: sanitizeText_(row[1]),
      body: String(row[2] || ''),
      updatedAt: sanitizeText_(row[3]),
    };
  });
}

function getRecentActivity_() {
  const rows = getDataRows_(getSheetByName_(ACTIVITY_SHEET));
  return rows
    .filter(function (row) {
      return !isBlankRow_(row);
    })
    .slice(-15)
    .reverse()
    .map(function (row) {
      return {
        loggedAt: sanitizeText_(row[0]),
        clientId: sanitizeText_(row[1]),
        trn: sanitizeText_(row[2]),
        fullName: sanitizeText_(row[3]),
        actionType: sanitizeText_(row[4]),
        actionValue: sanitizeText_(row[5]),
        remarks: sanitizeText_(row[6]),
        operator: sanitizeText_(row[7]),
        device: sanitizeText_(row[8]),
      };
    });
}

function buildSummary_(clients) {
  return {
    total: clients.length,
    pending: clients.filter(function (client) {
      return client.finalStatus === 'PENDING';
    }).length,
    followUp: clients.filter(function (client) {
      return client.finalStatus === 'FOR FOLLOW-UP';
    }).length,
    informed: clients.filter(function (client) {
      return client.finalStatus === 'INFORMED';
    }).length,
    resolved: clients.filter(function (client) {
      return client.finalStatus === 'RESOLVED';
    }).length,
    invalid: clients.filter(function (client) {
      return client.finalStatus === 'INVALID NUMBER';
    }).length,
    activeCities: uniqueValues_(clients.map(function (client) {
      return client.cityMunicipality;
    })).length,
  };
}

function upsertClient_(payload) {
  const existingClients = getClients_();
  const existingById = {};

  existingClients.forEach(function (client) {
    existingById[client.clientId] = client;
  });

  const current = existingById[payload.clientId] || null;
  const now = new Date().toISOString();

  const client = {
    clientId: sanitizeText_(payload.clientId) || createClientId_(),
    trn: sanitizeText_(pickProvided_(payload, 'trn', current && current.trn)),
    rtsNumber: sanitizeText_(pickProvided_(payload, 'rtsNumber', current && current.rtsNumber)),
    recordType: normalizeOption_(pickProvided_(payload, 'recordType', current && current.recordType), RECORD_TYPE_OPTIONS, RECORD_TYPE_OPTIONS[0]),
    fullName: sanitizeText_(pickProvided_(payload, 'fullName', current && current.fullName)),
    mobileNumber: sanitizePhoneNumber_(pickProvided_(payload, 'mobileNumber', current && current.mobileNumber)),
    cityMunicipality: sanitizeText_(pickProvided_(payload, 'cityMunicipality', current && current.cityMunicipality)),
    barangay: sanitizeText_(pickProvided_(payload, 'barangay', current && current.barangay)),
    address: sanitizeText_(pickProvided_(payload, 'address', current && current.address)),
    sourceStatus: sanitizeText_(pickProvided_(payload, 'sourceStatus', current && current.sourceStatus)),
    callStatus: normalizeOption_(pickProvided_(payload, 'callStatus', current && current.callStatus), CALL_STATUS_OPTIONS, CALL_STATUS_OPTIONS[0]),
    smsStatus: normalizeOption_(pickProvided_(payload, 'smsStatus', current && current.smsStatus), SMS_STATUS_OPTIONS, SMS_STATUS_OPTIONS[0]),
    finalStatus: normalizeOption_(pickProvided_(payload, 'finalStatus', current && current.finalStatus), FINAL_STATUS_OPTIONS, FINAL_STATUS_OPTIONS[0]),
    callAttempts: normalizeNumber_(pickProvided_(payload, 'callAttempts', current ? current.callAttempts : 0), current ? current.callAttempts : 0),
    lastCalledAt: sanitizeText_(pickProvided_(payload, 'lastCalledAt', current && current.lastCalledAt)),
    lastSmsAt: sanitizeText_(pickProvided_(payload, 'lastSmsAt', current && current.lastSmsAt)),
    simPreference: normalizeOption_(pickProvided_(payload, 'simPreference', current && current.simPreference), SIM_OPTIONS, SIM_OPTIONS[0]),
    notes: sanitizeText_(pickProvided_(payload, 'notes', current && current.notes)),
    assignedDevice: sanitizeText_(pickProvided_(payload, 'assignedDevice', current && current.assignedDevice)),
    createdAt: current ? current.createdAt : now,
    updatedAt: now,
  };

  if (!client.trn || !client.fullName || !client.cityMunicipality || !client.barangay) {
    throw new Error('TRN, full name, city/municipality, and barangay are required.');
  }

  const sheet = getSheetByName_(CLIENT_SHEET);
  const rows = getDataRows_(sheet);
  let updated = false;

  for (let index = 0; index < rows.length; index += 1) {
    if (String(rows[index][0]) === client.clientId) {
      sheet.getRange(index + 2, 1, 1, CLIENT_HEADERS.length).setValues([clientToRow_(client)]);
      updated = true;
      break;
    }
  }

  if (!updated) {
    sheet.appendRow(clientToRow_(client));
  }

  return client;
}

function writeClients_(clients, replaceAll) {
  const sheet = getSheetByName_(CLIENT_SHEET);

  if (replaceAll && sheet.getLastRow() > 1) {
    sheet.getRange(2, 1, sheet.getLastRow() - 1, CLIENT_HEADERS.length).clearContent();
  }

  if (clients.length === 0) {
    return;
  }

  const values = clients.map(clientToRow_);
  const startRow = replaceAll ? 2 : Math.max(sheet.getLastRow() + 1, 2);
  sheet.getRange(startRow, 1, values.length, CLIENT_HEADERS.length).setValues(values);
}

function clientToRow_(client) {
  return [
    client.clientId,
    client.trn,
    client.rtsNumber,
    client.recordType,
    client.fullName,
    client.mobileNumber,
    client.cityMunicipality,
    client.barangay,
    client.address,
    client.sourceStatus,
    client.callStatus,
    client.smsStatus,
    client.finalStatus,
    client.callAttempts,
    client.lastCalledAt,
    client.lastSmsAt,
    client.simPreference,
    client.notes,
    client.assignedDevice,
    client.createdAt,
    client.updatedAt,
  ];
}

function appendActivityLog_(entry) {
  const sheet = getSheetByName_(ACTIVITY_SHEET);
  sheet.appendRow([
    new Date().toISOString(),
    sanitizeText_(entry.clientId),
    sanitizeText_(entry.trn),
    sanitizeText_(entry.fullName),
    sanitizeText_(entry.actionType),
    sanitizeText_(entry.actionValue),
    sanitizeText_(entry.remarks),
    sanitizeText_(entry.operator),
    sanitizeText_(entry.device),
  ]);
}

function importClientsFromCsv_(payload) {
  const csvText = String(payload.csvText || '').trim();
  const recordType = normalizeOption_(payload.recordType, RECORD_TYPE_OPTIONS, RECORD_TYPE_OPTIONS[0]);
  const replaceAll = Boolean(payload.replaceAll);
  const operator = sanitizeText_(payload.operator || 'Web Import');

  if (!csvText) {
    throw new Error('Choose a CSV file before importing.');
  }

  const delimiter = detectDelimiter_(csvText);
  const parsed = Utilities.parseCsv(csvText, delimiter);

  if (parsed.length < 2) {
    throw new Error('The CSV file does not contain any data rows.');
  }

  const headerIndex = buildHeaderIndex_(parsed[0]);
  const now = new Date().toISOString();
  const existingClients = replaceAll ? [] : getClients_();
  const existingKeys = {};

  existingClients.forEach(function (client) {
    existingKeys[client.recordType + '|' + client.trn] = true;
  });

  const importedClients = [];
  let skippedNoNumber = 0;
  let skippedClaimed = 0;
  let duplicateRows = 0;
  let invalidRows = 0;

  for (let index = 1; index < parsed.length; index += 1) {
    const row = parsed[index];
    if (isBlankRow_(row)) {
      continue;
    }

    const trn = readField_(row, headerIndex, ['TRN']);
    const rtsNumber = readField_(row, headerIndex, ['RTS NO.', 'RTS NUMBER']);
    const fullName = readField_(row, headerIndex, ['FULL NAME']) || buildNameFromParts_(row, headerIndex);
    const mobileNumber = sanitizePhoneNumber_(readField_(row, headerIndex, ['CONTACT NUMBER', 'MOBILE NUMBER', 'CELLPHONE NUMBER']));
    const cityMunicipality = readField_(row, headerIndex, ['MUNICIPALITY', 'CITY/MUNICIPALITY', 'CITY']);
    const barangay = readField_(row, headerIndex, ['BARANGAY']) || 'UNSPECIFIED BARANGAY';
    const address = readField_(row, headerIndex, ['ADDRESS']);
    const sourceStatus = readField_(row, headerIndex, ['STATUS', 'SOURCE STATUS']);
    const dateClaimed = readField_(row, headerIndex, ['DATE CLAIMED']);
    const inAppStatus = readField_(row, headerIndex, ['IN-APP-STATUS', 'IN APP STATUS']);

    if (!trn || !fullName || !cityMunicipality) {
      invalidRows += 1;
      continue;
    }

    if (!mobileNumber) {
      skippedNoNumber += 1;
      continue;
    }

    if (isClaimedRow_(sourceStatus, inAppStatus, dateClaimed)) {
      skippedClaimed += 1;
      continue;
    }

    const dedupeKey = recordType + '|' + trn;
    if (existingKeys[dedupeKey]) {
      duplicateRows += 1;
      continue;
    }
    existingKeys[dedupeKey] = true;

    importedClients.push({
      clientId: createClientId_(),
      trn: trn,
      rtsNumber: rtsNumber,
      recordType: recordType,
      fullName: fullName,
      mobileNumber: mobileNumber,
      cityMunicipality: cityMunicipality,
      barangay: barangay,
      address: address,
      sourceStatus: sourceStatus,
      callStatus: CALL_STATUS_OPTIONS[0],
      smsStatus: SMS_STATUS_OPTIONS[0],
      finalStatus: FINAL_STATUS_OPTIONS[0],
      callAttempts: 0,
      lastCalledAt: '',
      lastSmsAt: '',
      simPreference: SIM_OPTIONS[0],
      notes: '',
      assignedDevice: '',
      createdAt: now,
      updatedAt: now,
    });
  }

  writeClients_(importedClients, replaceAll);
  appendActivityLog_({
    clientId: '',
    trn: '',
    fullName: '',
    actionType: 'CSV IMPORT',
    actionValue: importedClients.length + ' rows',
    remarks: replaceAll ? 'Import replaced existing records.' : 'Import appended new records.',
    operator: operator,
    device: '',
  });

  return {
    dashboard: getDashboardData(),
    importResult: {
      totalRows: parsed.length - 1,
      importedRows: importedClients.length,
      skippedNoNumber: skippedNoNumber,
      skippedClaimed: skippedClaimed,
      duplicateRows: duplicateRows,
      invalidRows: invalidRows,
      replaceAll: replaceAll,
    },
  };
}

function getSheetByName_(sheetName) {
  const sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(sheetName);
  if (!sheet) {
    throw new Error('Missing expected sheet: ' + sheetName);
  }
  return sheet;
}

function getDataRows_(sheet) {
  if (sheet.getLastRow() < 2) {
    return [];
  }
  return sheet
    .getRange(2, 1, sheet.getLastRow() - 1, sheet.getLastColumn())
    .getValues();
}

function clearSheetBody_(sheetName, columnCount) {
  const sheet = getSheetByName_(sheetName);
  if (sheet.getLastRow() < 2) {
    return;
  }

  sheet.getRange(2, 1, sheet.getLastRow() - 1, columnCount || sheet.getLastColumn()).clearContent();
}

function uniqueValues_(values) {
  const seen = {};
  return values
    .map(sanitizeText_)
    .filter(function (value) {
      return value && !seen[value] && (seen[value] = true);
    })
    .sort();
}

function normalizeOption_(value, allowedOptions, fallback) {
  const normalized = sanitizeText_(value).toUpperCase();
  for (let index = 0; index < allowedOptions.length; index += 1) {
    if (allowedOptions[index].toUpperCase() === normalized) {
      return allowedOptions[index];
    }
  }
  return fallback;
}

function normalizeNumber_(value, fallback) {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : fallback;
}

function sanitizeText_(value) {
  return String(value === null || value === undefined ? '' : value).trim();
}

function sanitizePhoneNumber_(value) {
  const raw = sanitizeText_(value);
  let output = '';

  for (let index = 0; index < raw.length; index += 1) {
    const character = raw.charAt(index);
    if ((character >= '0' && character <= '9') || (character === '+' && output.length === 0)) {
      output += character;
    }
  }

  return output;
}

function createClientId_() {
  return 'CLI-' + Utilities.getUuid().slice(0, 8).toUpperCase();
}

function pickProvided_(payload, key, fallback) {
  return Object.prototype.hasOwnProperty.call(payload, key) ? payload[key] : fallback;
}

function detectDelimiter_(csvText) {
  const firstLine = csvText.split(/\r?\n/, 1)[0] || '';
  const tabCount = (firstLine.match(/\t/g) || []).length;
  const commaCount = (firstLine.match(/,/g) || []).length;
  return tabCount > commaCount ? '\t' : ',';
}

function buildHeaderIndex_(headers) {
  const lookup = {};
  headers.forEach(function (header, index) {
    lookup[sanitizeText_(header).toUpperCase()] = index;
  });
  return lookup;
}

function readField_(row, headerIndex, candidates) {
  for (let index = 0; index < candidates.length; index += 1) {
    const rowIndex = headerIndex[candidates[index].toUpperCase()];
    if (rowIndex !== undefined) {
      return sanitizeText_(row[rowIndex]);
    }
  }
  return '';
}

function buildNameFromParts_(row, headerIndex) {
  return [
    readField_(row, headerIndex, ['FIRST NAME']),
    readField_(row, headerIndex, ['MIDDLE NAME']),
    readField_(row, headerIndex, ['LAST NAME']),
    readField_(row, headerIndex, ['SUFFIX']),
  ]
    .filter(Boolean)
    .join(' ')
    .trim();
}

function isClaimedRow_(status, inAppStatus, dateClaimed) {
  if (sanitizeText_(dateClaimed)) {
    return true;
  }

  const combined = [status, inAppStatus]
    .map(function (value) {
      return sanitizeText_(value).toUpperCase();
    })
    .join(' ');

  return combined.indexOf('CLAIMED') >= 0;
}

function isBlankRow_(row) {
  return row.every(function (value) {
    return sanitizeText_(value) === '';
  });
}

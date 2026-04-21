const APP_TITLE = 'RTS Notifier Control';

const CLIENT_SHEET = 'Clients';
const ACTIVITY_SHEET = 'Activity_Log';
const TEMPLATE_SHEET = 'Templates';
const REPORT_ACTIVITY_SHEET = 'Activity_Report';
const REPORT_CITY_SHEET = 'City_Summary';
const REPORT_SYNC_LOG_SHEET = 'Sync_Log';

const CLIENT_HEADERS = [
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
  'SMS Status',
  'Final Status',
  'Call Attempts',
  'Last Called At',
  'Last SMS At',
  'SIM Preference',
  'Notes',
  'Assigned Device',
  'Created At',
  'Updated At',
];

const ACTIVITY_HEADERS = [
  'Logged At',
  'Client ID',
  'TRN',
  'Full Name',
  'Action Type',
  'Action Value',
  'Remarks',
  'Operator',
  'Device',
];

const TEMPLATE_HEADERS = [
  'Template Key',
  'Label',
  'Body',
  'Updated At',
];

const REPORT_ACTIVITY_HEADERS = [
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

const REPORT_CITY_HEADERS = [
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

const REPORT_SYNC_LOG_HEADERS = [
  'Synced At',
  'Sync Batch ID',
  'Activity Rows',
  'City Summary Rows',
  'Device Source',
];

const CALL_STATUS_OPTIONS = [
  'NOT CALLED',
  'ANSWERED',
  'NO ANSWER',
  'MISSED',
  'DROPPED',
  'UNREACHABLE',
  'WRONG NUMBER',
  'CALLBACK LATER',
  'ALREADY CLAIMED',
];

const SMS_STATUS_OPTIONS = [
  'NOT SENT',
  'SENT',
  'NOT SENT AFTER ATTEMPT',
  'FOLLOW-UP',
];

const FINAL_STATUS_OPTIONS = [
  'PENDING',
  'INFORMED',
  'INVALID NUMBER',
  'RESOLVED',
  'FOR FOLLOW-UP',
];

const RECORD_TYPE_OPTIONS = [
  'RTS National ID',
  'Replacement NID',
];

const SIM_OPTIONS = [
  'DEVICE DEFAULT',
  'SMART',
  'GLOBE',
];

const DEFAULT_CLAIM_SMS_TEMPLATE = [
  'Good day {name}!',
  'This is to inform you that your National ID, which was returned to the PSA Cebu Office, is now available for claiming at the 3rd Floor, Gaisano Capital South, Colon Street, Cebu City, from Monday to Friday, 8:00 AM to 5:00 PM. No appointment is required.',
  '',
  'Please present this message upon claiming, as it shall serve as the basis for release. If your National ID will be claimed by an authorized representative, a signed authorization letter together with a valid ID or any supporting document must be presented.',
  '',
  'Reference Number: {referenceNumber}',
  '',
  'If you have already claimed or received your National ID, please disregard this message. Thank you.',
  '',
  '{personnelSignature}',
].join('\n');

const DEFAULT_REPLACEMENT_SMS_TEMPLATE = [
  'Good day {name}!',
  'This is to inform you that your National ID replacement is now available for pickup at the PSA Cebu National ID Fixed Registration Center, 3rd Floor, Gaisano Capital South, Colon Street, Cebu City, from Monday to Friday, 8:00 AM to 5:00 PM. No appointment is required.',
  '',
  'Please present this message upon claiming, as it shall serve as the basis for release. If your National ID replacement will be claimed by an authorized representative, a signed authorization letter together with a valid ID or any supporting document must be presented.',
  '',
  'Reference Number: {referenceNumber}',
  '',
  'If you have already claimed or received your National ID replacement, please disregard this message. Thank you.',
  '',
  '{personnelSignature}',
].join('\n');

function doGet() {
  ensureSheets_();
  const template = HtmlService.createTemplateFromFile('Index');
  template.appTitle = APP_TITLE;

  return template
    .evaluate()
    .setTitle(APP_TITLE)
    .addMetaTag('viewport', 'width=device-width, initial-scale=1')
    .setXFrameOptionsMode(HtmlService.XFrameOptionsMode.ALLOWALL);
}

function include(filename) {
  return HtmlService.createHtmlOutputFromFile(filename).getContent();
}

function getDashboardData() {
  ensureSheets_();

  const clients = getClients_();
  const templates = getTemplates_();
  const recentActivity = getRecentActivity_();

  return {
    appTitle: APP_TITLE,
    generatedAt: new Date().toISOString(),
    clients: clients,
    templates: templates,
    recentActivity: recentActivity,
    summary: buildSummary_(clients),
    options: {
      callStatuses: CALL_STATUS_OPTIONS.slice(),
      smsStatuses: SMS_STATUS_OPTIONS.slice(),
      finalStatuses: FINAL_STATUS_OPTIONS.slice(),
      recordTypes: RECORD_TYPE_OPTIONS.slice(),
      simOptions: SIM_OPTIONS.slice(),
      cities: uniqueValues_(clients.map(function (client) {
        return client.cityMunicipality;
      })),
      barangays: uniqueValues_(clients.map(function (client) {
        return client.barangay;
      })),
    },
  };
}

function saveClient(payload) {
  ensureSheets_();

  if (!payload || typeof payload !== 'object') {
    throw new Error('Client payload is required.');
  }

  const savedClient = upsertClient_(payload);

  if (payload.logAction !== false) {
    appendActivityLog_({
      clientId: savedClient.clientId,
      trn: savedClient.trn,
      fullName: savedClient.fullName,
      actionType: 'WEB UPDATE',
      actionValue: [
        'CALL=' + savedClient.callStatus,
        'SMS=' + savedClient.smsStatus,
        'FINAL=' + savedClient.finalStatus,
      ].join(' | '),
      remarks: savedClient.notes,
      operator: sanitizeText_(payload.operator || 'Web Operator'),
      device: sanitizeText_(savedClient.assignedDevice),
    });
  }

  return getDashboardData();
}

function saveTemplate(payload) {
  ensureSheets_();

  if (!payload || typeof payload !== 'object') {
    throw new Error('Template payload is required.');
  }

  const templateKey = sanitizeText_(payload.templateKey);
  const label = sanitizeText_(payload.label);
  const body = String(payload.body || '').trim();

  if (!templateKey || !label || !body) {
    throw new Error('Template key, label, and body are required.');
  }

  const sheet = getSheetByName_(TEMPLATE_SHEET);
  const rows = getDataRows_(sheet);
  const now = new Date().toISOString();
  let updated = false;

  for (let index = 0; index < rows.length; index += 1) {
    if (String(rows[index][0]) === templateKey) {
      sheet
        .getRange(index + 2, 1, 1, TEMPLATE_HEADERS.length)
        .setValues([[templateKey, label, body, now]]);
      updated = true;
      break;
    }
  }

  if (!updated) {
    sheet.appendRow([templateKey, label, body, now]);
  }

  return {
    templates: getTemplates_(),
    savedKey: templateKey,
  };
}

function importClientsCsv(payload) {
  ensureSheets_();

  if (!payload || typeof payload !== 'object') {
    throw new Error('Import payload is required.');
  }

  return importClientsFromCsv_(payload);
}

function seedDemoData() {
  ensureSheets_();

  const existing = getClients_();
  if (existing.length > 0) {
    return {
      dashboard: getDashboardData(),
      seedResult: {
        insertedCount: 0,
        skippedCount: existing.length,
        message: 'Demo data was skipped because the Clients sheet already has records.',
      },
    };
  }

  return resetToDemoData();
}

function resetToDemoData() {
  ensureSheets_();

  const existingCount = getClients_().length;
  clearSheetBody_(CLIENT_SHEET, CLIENT_HEADERS.length);
  clearSheetBody_(ACTIVITY_SHEET, ACTIVITY_HEADERS.length);
  clearSheetBody_(REPORT_ACTIVITY_SHEET, REPORT_ACTIVITY_HEADERS.length);
  clearSheetBody_(REPORT_CITY_SHEET, REPORT_CITY_HEADERS.length);

  const demoClients = buildDemoClients_();
  writeClients_(demoClients, true);
  appendActivityLog_({
    clientId: demoClients[0].clientId,
    trn: demoClients[0].trn,
    fullName: demoClients[0].fullName,
    actionType: 'SYSTEM',
    actionValue: 'DEMO RESET',
    remarks: existingCount > 0
      ? 'Replaced existing client queue with demo data.'
      : 'Seeded demo dashboard data.',
    operator: 'System',
    device: '',
  });

  return {
    dashboard: getDashboardData(),
    seedResult: {
      insertedCount: demoClients.length,
      replacedCount: existingCount,
      skippedCount: 0,
      message: existingCount > 0
        ? 'Existing client data was cleared and replaced with demo records.'
        : 'Demo records were added to the Clients sheet.',
    },
  };
}

function buildDemoClients_() {
  const now = new Date().toISOString();
  return [
    {
      clientId: createClientId_(),
      trn: '72200204900295420211014045504',
      rtsNumber: 'RTS-001',
      recordType: 'RTS National ID',
      fullName: 'JUAN DELA CRUZ',
      mobileNumber: '09171234567',
      cityMunicipality: 'CEBU CITY',
      barangay: 'MABOLO',
      address: 'PUROK 1 MABOLO CEBU CITY',
      sourceStatus: 'FOR DELIVERY',
      callStatus: 'NOT CALLED',
      smsStatus: 'NOT SENT',
      finalStatus: 'PENDING',
      callAttempts: 0,
      lastCalledAt: '',
      lastSmsAt: '',
      simPreference: 'DEVICE DEFAULT',
      notes: '',
      assignedDevice: 'Tablet-01',
      createdAt: now,
      updatedAt: now,
    },
    {
      clientId: createClientId_(),
      trn: '72200204900295420211014045505',
      rtsNumber: 'RTS-002',
      recordType: 'RTS National ID',
      fullName: 'MARIA SANTOS',
      mobileNumber: '09187654321',
      cityMunicipality: 'TALISAY CITY',
      barangay: 'DUMLOG',
      address: 'DUMLOG TALISAY CITY',
      sourceStatus: 'FOR FOLLOW-UP',
      callStatus: 'CALLBACK LATER',
      smsStatus: 'FOLLOW-UP',
      finalStatus: 'FOR FOLLOW-UP',
      callAttempts: 1,
      lastCalledAt: now,
      lastSmsAt: '',
      simPreference: 'SMART',
      notes: 'Requested callback after lunch.',
      assignedDevice: 'Tablet-02',
      createdAt: now,
      updatedAt: now,
    },
    {
      clientId: createClientId_(),
      trn: '72200204900295420211014045506',
      rtsNumber: '',
      recordType: 'Replacement NID',
      fullName: 'PEDRO REYES',
      mobileNumber: '09194567891',
      cityMunicipality: 'MANDAUE CITY',
      barangay: 'CENTRO',
      address: 'CENTRO MANDAUE CITY',
      sourceStatus: 'FOR DELIVERY',
      callStatus: 'ANSWERED',
      smsStatus: 'SENT',
      finalStatus: 'INFORMED',
      callAttempts: 1,
      lastCalledAt: now,
      lastSmsAt: now,
      simPreference: 'GLOBE',
      notes: 'Pickup location already explained.',
      assignedDevice: 'Tablet-01',
      createdAt: now,
      updatedAt: now,
    },
  ];
}

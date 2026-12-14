const LOG_SHEET_NAME = "Hareketler";
const CONFIG_SHEET_NAME = "Ayarlar";

function doPost(e) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const sheet = ensureLogsSheet(ss);
  const body = JSON.parse(e.postData.contents || "{}");
  const logs = body.logs || [];

  const lastRow = sheet.getLastRow();
  const existingUuids = new Set(
    lastRow > 1
      ? sheet.getRange(2, 1, lastRow - 1, 1).getValues().flat().filter(Boolean)
      : []
  );

  const nowIso = new Date().toISOString();
  logs.forEach(item => {
    if (!item.log_uuid || existingUuids.has(item.log_uuid)) return;
    sheet.appendRow([
      item.log_uuid,
      item.tc_last4 || "",
      item.full_name || "",
      item.department || "",
      item.event_type || "",
      item.date_str || "",
      item.time_str || "",
      Number(item.timestamp_epoch || 0),
      item.auth_method || "",
      false,
      nowIso
    ]);
    existingUuids.add(item.log_uuid);
  });

  return ContentService
    .createTextOutput(JSON.stringify({ ok: true, received: logs.length }))
    .setMimeType(ContentService.MimeType.JSON);
}

function sendOneHourAttendanceReports() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const sheet = ss.getSheetByName(LOG_SHEET_NAME);
  const adminEmail = getAdminEmail(ss);
  if (!sheet || !adminEmail) return;

  const lastRow = sheet.getLastRow();
  if (lastRow < 2) return;

  const rows = sheet.getRange(2, 1, lastRow - 1, 11).getValues();
  const nowMs = Date.now();
  const oneHourMs = 60 * 60 * 1000;
  const dueRows = [];

  rows.forEach((r, idx) => {
    const eventType = String(r[4] || "");
    const epochMs = Number(r[7] || 0);
    const alreadySent = Boolean(r[9]);

    if (!alreadySent && epochMs > 0 && (eventType === "IN" || eventType === "OUT")) {
      if (nowMs - epochMs >= oneHourMs) {
        dueRows.push({ rowNumber: idx + 2, values: r });
      }
    }
  });

  if (dueRows.length === 0) return;

  const lines = dueRows.map(d => {
    const v = d.values;
    const typeLabel = v[4] === "IN" ? "GİRİŞ" : "ÇIKIŞ";
    return `- ${v[2]} (Son 4: ${v[1]} | ${v[3]}): ${typeLabel} — ${v[5]} ${v[6]}`;
  });

  MailApp.sendEmail({
    to: adminEmail,
    subject: "Personel Giriş-Çıkış Raporu (+1 Saat Bildirimi)",
    body: `Son 1 saatlik penceresi tamamlanan giriş/çıkış kayıtları:\n\n${lines.join("\n")}`
  });

  dueRows.forEach(d => {
    sheet.getRange(d.rowNumber, 10).setValue(true);
  });
}

function ensureLogsSheet(ss) {
  let sheet = ss.getSheetByName(LOG_SHEET_NAME);
  if (!sheet) {
    sheet = ss.insertSheet(LOG_SHEET_NAME);
    sheet.appendRow([
      "log_uuid", "tc_last4", "full_name", "department",
      "event_type", "date_str", "time_str", "timestamp_epoch",
      "auth_method", "report_1h_sent", "synced_at"
    ]);
  }
  return sheet;
}

function getAdminEmail(ss) {
  const cfg = ss.getSheetByName(CONFIG_SHEET_NAME);
  if (!cfg) return "";
  const val = cfg.getRange("B1").getValue();
  return String(val || "").trim();
}

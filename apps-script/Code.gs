const LOG_SHEET_NAME = "Hareketler";
const EMP_SHEET_NAME = "Personeller";
const SCHED_SHEET_NAME = "Vardiyalar";
const HOL_SHEET_NAME = "Tatiller";
const LEAVE_SHEET_NAME = "Izinler";
const SHARED_CFG_SHEET_NAME = "PaylasilanAyarlar";
const CONFIG_SHEET_NAME = "Ayarlar";

function doPost(e) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const body = JSON.parse((e && e.postData && e.postData.contents) || "{}");
  const action = String(body.action || "UPSERT_LOGS");
  const nowEpoch = Date.now();

  if (action === "SYNC_MULTI_GATE") {
    const result = handleMultiGateSync(ss, body, nowEpoch);
    return jsonResponse(result);
  }

  const received = upsertLogsBatch(ss, body.logs || [], String(body.gate_label || ""));
  return jsonResponse({
    ok: true,
    received: received,
    server_epoch: nowEpoch
  });
}

function upsertLogsBatch(ss, logs, fallbackGate) {
  const sheet = ensureLogsSheet(ss);
  const lastRow = sheet.getLastRow();
  const existingUuids = new Set(
    lastRow > 1
      ? sheet.getRange(2, 1, lastRow - 1, 1).getValues().flat().filter(Boolean).map(String)
      : []
  );

  const nowIso = new Date().toISOString();
  const newRows = [];

  logs.forEach(item => {
    const uuid = String(item.log_uuid || "").trim();
    if (!uuid || existingUuids.has(uuid)) return;
    newRows.push([
      uuid,
      String(item.tc_last4 || ""),
      String(item.full_name || ""),
      String(item.department || ""),
      String(item.event_type || ""),
      String(item.date_str || ""),
      String(item.time_str || ""),
      Number(item.timestamp_epoch || 0),
      String(item.auth_method || ""),
      false,
      nowIso,
      String(item.gate_label || fallbackGate || ""),
      Boolean(item.is_auto_closed)
    ]);
    existingUuids.add(uuid);
  });

  if (newRows.length > 0) {
    sheet.getRange(sheet.getLastRow() + 1, 1, newRows.length, 13).setValues(newRows);
  }
  return newRows.length;
}

function handleMultiGateSync(ss, body, nowEpoch) {
  const sinceEpoch = Number(body.since_epoch || (nowEpoch - 35 * 24 * 60 * 60 * 1000));

  // 1. Vardiyaları birleştir
  const mergedSchedules = mergeEntitySheet(
    ss,
    SCHED_SHEET_NAME,
    ["name", "work_days_mask", "shift_start_minutes", "shift_end_minutes", "grace_minutes", "break_tracking_enabled", "is_default", "is_flexible_shift", "target_daily_minutes", "fixed_break_minutes", "auto_close_minutes", "updated_at_epoch", "is_deleted"],
    body.schedules || [],
    item => String(item.name || "").trim().toLowerCase(),
    row => String(row[0] || "").trim().toLowerCase(),
    row => Number(row[11] || 0),
    item => [
      String(item.name || ""),
      Number(item.work_days_mask || 31),
      Number(item.shift_start_minutes || 480),
      Number(item.shift_end_minutes || 1020),
      Number(item.grace_minutes || 10),
      Boolean(item.break_tracking_enabled),
      Boolean(item.is_default),
      Boolean(item.is_flexible_shift),
      Number(item.target_daily_minutes || 480),
      Number(item.fixed_break_minutes || 0),
      Number(item.auto_close_minutes || 0),
      Number(item.updated_at_epoch || 0),
      Boolean(item.is_deleted)
    ],
    row => ({
      name: String(row[0] || ""),
      work_days_mask: Number(row[1] || 31),
      shift_start_minutes: Number(row[2] || 480),
      shift_end_minutes: Number(row[3] || 1020),
      grace_minutes: Number(row[4] || 10),
      break_tracking_enabled: Boolean(row[5]),
      is_default: Boolean(row[6]),
      is_flexible_shift: Boolean(row[7]),
      target_daily_minutes: Number(row[8] || 480),
      fixed_break_minutes: Number(row[9] || 0),
      auto_close_minutes: Number(row[10] || 0),
      updated_at_epoch: Number(row[11] || 0),
      is_deleted: Boolean(row[12])
    })
  );

  // 2. Personelleri birleştir
  const mergedEmployees = mergeEntitySheet(
    ss,
    EMP_SHEET_NAME,
    ["full_name", "tc_last4", "pin_hash", "department", "shift_name", "nfc_tag_id", "qr_code", "is_active", "annual_leave_allowance", "custom_rest_day", "assignment_end_date", "updated_at_epoch", "is_deleted"],
    body.employees || [],
    item => `${String(item.full_name || "").trim().toLowerCase()}|${String(item.tc_last4 || "").trim()}`,
    row => `${String(row[0] || "").trim().toLowerCase()}|${String(row[1] || "").trim()}`,
    row => Number(row[11] || 0),
    item => [
      String(item.full_name || ""),
      String(item.tc_last4 || ""),
      String(item.pin_hash || ""),
      String(item.department || "Genel"),
      String(item.shift_name || "Standart Mesai"),
      String(item.nfc_tag_id || ""),
      String(item.qr_code || ""),
      Boolean(item.is_active),
      Number(item.annual_leave_allowance || 14),
      Number(item.custom_rest_day || 0),
      String(item.assignment_end_date || ""),
      Number(item.updated_at_epoch || 0),
      Boolean(item.is_deleted)
    ],
    row => ({
      full_name: String(row[0] || ""),
      tc_last4: String(row[1] || ""),
      pin_hash: String(row[2] || ""),
      department: String(row[3] || "Genel"),
      shift_name: String(row[4] || "Standart Mesai"),
      nfc_tag_id: String(row[5] || ""),
      qr_code: String(row[6] || ""),
      is_active: Boolean(row[7]),
      annual_leave_allowance: Number(row[8] || 14),
      custom_rest_day: Number(row[9] || 0),
      assignment_end_date: String(row[10] || ""),
      updated_at_epoch: Number(row[11] || 0),
      is_deleted: Boolean(row[12])
    })
  );

  // 3. Tatilleri birleştir
  const mergedHolidays = mergeEntitySheet(
    ss,
    HOL_SHEET_NAME,
    ["date", "type", "label", "is_half_day", "half_day_end_minutes", "updated_at_epoch"],
    body.holidays || [],
    item => String(item.date || "").trim(),
    row => String(row[0] || "").trim(),
    row => Number(row[5] || 0),
    item => [
      String(item.date || ""),
      String(item.type || "OFFICIAL"),
      String(item.label || "Tatil"),
      Boolean(item.is_half_day),
      Number(item.half_day_end_minutes || 780),
      Number(item.updated_at_epoch || 0)
    ],
    row => ({
      date: String(row[0] || ""),
      type: String(row[1] || "OFFICIAL"),
      label: String(row[2] || "Tatil"),
      is_half_day: Boolean(row[3]),
      half_day_end_minutes: Number(row[4] || 780),
      updated_at_epoch: Number(row[5] || 0)
    })
  );

  // 4. İzinleri birleştir
  const mergedLeaves = mergeEntitySheet(
    ss,
    LEAVE_SHEET_NAME,
    ["leave_uuid", "full_name", "tc_last4", "leave_type", "start_date", "end_date", "start_minutes", "end_minutes", "note", "updated_at_epoch", "is_deleted"],
    body.leaves || [],
    item => String(item.leave_uuid || "").trim(),
    row => String(row[0] || "").trim(),
    row => Number(row[9] || 0),
    item => [
      String(item.leave_uuid || ""),
      String(item.full_name || ""),
      String(item.tc_last4 || ""),
      String(item.leave_type || "ANNUAL"),
      String(item.start_date || ""),
      String(item.end_date || ""),
      Number(item.start_minutes || 0),
      Number(item.end_minutes || 0),
      String(item.note || ""),
      Number(item.updated_at_epoch || 0),
      Boolean(item.is_deleted)
    ],
    row => ({
      leave_uuid: String(row[0] || ""),
      full_name: String(row[1] || ""),
      tc_last4: String(row[2] || ""),
      leave_type: String(row[3] || "ANNUAL"),
      start_date: String(row[4] || ""),
      end_date: String(row[5] || ""),
      start_minutes: Number(row[6] || 0),
      end_minutes: Number(row[7] || 0),
      note: String(row[8] || ""),
      updated_at_epoch: Number(row[9] || 0),
      is_deleted: Boolean(row[10])
    })
  );

  // 5. Paylaşılan kurumsal ayarları birleştir
  const sharedSettings = mergeSharedSettings(ss, body.shared_settings || {});

  // 6. Son 35 günün hareketlerini tüm kapılara döndür
  const logSheet = ensureLogsSheet(ss);
  const logLast = logSheet.getLastRow();
  const recentLogsOut = [];
  if (logLast > 1) {
    const allLogRows = logSheet.getRange(2, 1, logLast - 1, 13).getValues();
    allLogRows.forEach(r => {
      const ep = Number(r[7] || 0);
      if (ep >= sinceEpoch) {
        recentLogsOut.push({
          log_uuid: String(r[0] || ""),
          tc_last4: String(r[1] || ""),
          full_name: String(r[2] || ""),
          department: String(r[3] || ""),
          event_type: String(r[4] || ""),
          timestamp_epoch: ep,
          auth_method: String(r[8] || "TC4_PIN"),
          gate_label: String(r[11] || ""),
          is_auto_closed: Boolean(r[12])
        });
      }
    });
  }

  return {
    ok: true,
    server_epoch: nowEpoch,
    schedules: mergedSchedules,
    employees: mergedEmployees,
    holidays: mergedHolidays,
    leaves: mergedLeaves,
    shared_settings: sharedSettings,
    logs: recentLogsOut
  };
}

function mergeEntitySheet(ss, sheetName, headers, incomingItems, keyFnIncoming, keyFnRow, updatedFnRow, toRowFn, toObjFn) {
  let sheet = ss.getSheetByName(sheetName);
  if (!sheet) {
    sheet = ss.insertSheet(sheetName);
    sheet.appendRow(headers);
  }
  const map = new Map();
  const lastRow = sheet.getLastRow();
  if (lastRow > 1) {
    const rows = sheet.getRange(2, 1, lastRow - 1, headers.length).getValues();
    rows.forEach(r => {
      const k = keyFnRow(r);
      if (k) map.set(k, r);
    });
  }
  incomingItems.forEach(item => {
    const k = keyFnIncoming(item);
    if (!k) return;
    const incUpd = Number(item.updated_at_epoch || 0);
    const existing = map.get(k);
    if (!existing || incUpd > updatedFnRow(existing)) {
      map.set(k, toRowFn(item));
    }
  });
  const finalRows = Array.from(map.values());
  if (lastRow > 1) {
    sheet.getRange(2, 1, lastRow - 1, headers.length).clearContent();
  }
  if (finalRows.length > 0) {
    sheet.getRange(2, 1, finalRows.length, headers.length).setValues(finalRows);
  }
  return finalRows.map(toObjFn);
}

function mergeSharedSettings(ss, incomingObj) {
  let sheet = ss.getSheetByName(SHARED_CFG_SHEET_NAME);
  if (!sheet) {
    sheet = ss.insertSheet(SHARED_CFG_SHEET_NAME);
    sheet.appendRow(["key", "value"]);
  }
  const map = new Map();
  const lastRow = sheet.getLastRow();
  if (lastRow > 1) {
    sheet.getRange(2, 1, lastRow - 1, 2).getValues().forEach(r => {
      if (r[0]) map.set(String(r[0]), String(r[1] || ""));
    });
  }
  Object.keys(incomingObj || {}).forEach(k => {
    const val = String(incomingObj[k] || "");
    if (val !== "") {
      map.set(k, val);
    }
  });
  const rows = Array.from(map.entries());
  if (lastRow > 1) sheet.getRange(2, 1, lastRow - 1, 2).clearContent();
  if (rows.length > 0) sheet.getRange(2, 1, rows.length, 2).setValues(rows);

  const out = {};
  map.forEach((v, k) => { out[k] = v; });
  return out;
}

function sendOneHourAttendanceReports() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const sheet = ss.getSheetByName(LOG_SHEET_NAME);
  const adminEmail = getAdminEmail(ss);
  if (!sheet || !adminEmail) return;

  const lastRow = sheet.getLastRow();
  if (lastRow < 2) return;

  const rows = sheet.getRange(2, 1, lastRow - 1, 13).getValues();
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
    const gateStr = v[11] ? ` [${v[11]}]` : "";
    return `- ${v[2]} (Son 4: ${v[1]} | ${v[3]}): ${typeLabel} — ${v[5]} ${v[6]}${gateStr}`;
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
      "auth_method", "report_1h_sent", "synced_at",
      "gate_label", "is_auto_closed"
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

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}

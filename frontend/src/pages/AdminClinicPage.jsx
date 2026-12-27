import React, { useEffect, useMemo, useState } from 'react';
import { useClinic } from '../context/ClinicContext.jsx';
import { parseApiError } from '../api/client.js';
import Alert from '../components/Alert.jsx';
import ConfirmModal from '../components/ConfirmModal.jsx';
import Spinner from '../components/Spinner.jsx';

const DAYS = [
  { key: 'mon', label: 'Mon' },
  { key: 'tue', label: 'Tue' },
  { key: 'wed', label: 'Wed' },
  { key: 'thu', label: 'Thu' },
  { key: 'fri', label: 'Fri' },
  { key: 'sat', label: 'Sat' },
  { key: 'sun', label: 'Sun' },
];

const DEFAULT_DAY_HOURS = {
  mon: { open: true, start: '09:00', end: '20:00' },
  tue: { open: true, start: '09:00', end: '20:00' },
  wed: { open: true, start: '09:00', end: '20:00' },
  thu: { open: true, start: '09:00', end: '20:00' },
  fri: { open: true, start: '09:00', end: '20:00' },
  sat: { open: true, start: '09:00', end: '20:00' },
  sun: { open: false, start: '09:00', end: '13:00' },
};

const PHONE_REGEX = /^\+?[1-9][0-9]{6,14}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function str(val, fallback = '') {
  return val == null ? fallback : String(val);
}

function parseRange(rangeStr) {
  if (typeof rangeStr !== 'string') return null;
  const trimmed = rangeStr.trim().toLowerCase();
  if (!trimmed || trimmed === 'closed' || trimmed === 'off') {
    return { open: false };
  }
  const match = trimmed.match(/^(\d{2}:\d{2})\s*-\s*(\d{2}:\d{2})$/);
  if (!match) return null;
  return { open: true, start: match[1], end: match[2] };
}

function parseWorkingHoursState(rawJson) {
  const next = Object.fromEntries(
    DAYS.map(({ key }) => [key, { ...DEFAULT_DAY_HOURS[key] }])
  );
  if (!rawJson) return next;

  let parsed = rawJson;
  if (typeof rawJson === 'string') {
    try {
      parsed = JSON.parse(rawJson);
    } catch {
      return next;
    }
  }
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return next;

  if (typeof parsed.mon_sat === 'string') {
    const range = parseRange(parsed.mon_sat);
    if (range) {
      for (const key of ['mon', 'tue', 'wed', 'thu', 'fri', 'sat']) {
        next[key] = range.open
          ? { open: true, start: range.start, end: range.end }
          : { ...next[key], open: false };
      }
    }
  }

  for (const { key } of DAYS) {
    const val = parsed[key] ?? parsed[key.toUpperCase()];
    if (typeof val === 'string') {
      const range = parseRange(val);
      if (range) {
        next[key] = range.open
          ? { open: true, start: range.start, end: range.end }
          : { ...next[key], open: false };
      }
    } else if (val && typeof val === 'object') {
      const open = val.open !== undefined ? Boolean(val.open) : !val.closed;
      next[key] = {
        open,
        start: typeof val.start === 'string' ? val.start : next[key].start,
        end: typeof val.end === 'string' ? val.end : next[key].end,
      };
    }
  }

  return next;
}

function serializeWorkingHoursState(hoursState) {
  const payload = {};
  for (const { key } of DAYS) {
    const entry = hoursState?.[key] || DEFAULT_DAY_HOURS[key];
    payload[key] = entry.open ? `${entry.start}-${entry.end}` : 'closed';
  }
  return JSON.stringify(payload);
}

function isValidIanaTimezone(tz) {
  if (!tz || !String(tz).trim()) return false;
  try {
    Intl.DateTimeFormat(undefined, { timeZone: String(tz).trim() });
    return true;
  } catch {
    return false;
  }
}

function toFormValues(clinic) {
  return {
    name: str(clinic?.name),
    address: str(clinic?.address),
    contactNumber: str(clinic?.contactNumber),
    email: str(clinic?.email),
    timezone: str(clinic?.timezone, 'Asia/Kolkata'),
    workingHoursJson: str(clinic?.workingHoursJson, '{"mon_sat":"09:00-20:00"}'),
    slotHoldDurationMinutes: String(clinic?.slotHoldDurationMinutes ?? 10),
    earlyCheckInMinutes: String(clinic?.earlyCheckInMinutes ?? 30),
    lateCheckInGraceMinutes: String(clinic?.lateCheckInGraceMinutes ?? 15),
    defaultMaxWalkInsPerDay: String(clinic?.defaultMaxWalkInsPerDay ?? 20),
    onlinePaymentEnabled: Boolean(clinic?.onlinePaymentEnabled),
    payAtClinicEnabled: Boolean(clinic?.payAtClinicEnabled),
    cancellationCutoffHours: String(clinic?.cancellationCutoffHours ?? 2),
    walkInAgingThresholdMinutes: String(clinic?.walkInAgingThresholdMinutes ?? 30),
  };
}

export function buildClinicPatchPayload(baseline, form, hours, rawJsonMode) {
  const patch = {};
  if (!baseline || !form) return patch;

  const trimmedName = str(form.name).trim();
  if (trimmedName !== str(baseline.name).trim()) patch.name = trimmedName;

  const trimmedAddress = str(form.address).trim();
  if (trimmedAddress !== str(baseline.address).trim()) patch.address = trimmedAddress;

  const normalizedContact = str(form.contactNumber).replace(/[\s\-()]/g, '').trim();
  const baseContact = str(baseline.contactNumber).replace(/[\s\-()]/g, '').trim();
  if (normalizedContact !== baseContact) {
    patch.contactNumber = normalizedContact || '';
  }

  const trimmedEmail = str(form.email).trim();
  if (trimmedEmail !== str(baseline.email).trim()) patch.email = trimmedEmail;

  const trimmedTz = str(form.timezone).trim();
  if (trimmedTz !== str(baseline.timezone).trim()) patch.timezone = trimmedTz;

  const effectiveHours = rawJsonMode
    ? str(form.workingHoursJson).trim()
    : serializeWorkingHoursState(hours);
  if (rawJsonMode) {
    if (effectiveHours !== str(baseline.workingHoursJson).trim()) {
      patch.workingHoursJson = effectiveHours;
    }
  } else {
    const baseSerialized = serializeWorkingHoursState(
      parseWorkingHoursState(baseline.workingHoursJson)
    );
    if (effectiveHours !== baseSerialized) {
      patch.workingHoursJson = effectiveHours;
    }
  }

  const numericKeys = [
    'slotHoldDurationMinutes',
    'earlyCheckInMinutes',
    'lateCheckInGraceMinutes',
    'defaultMaxWalkInsPerDay',
    'cancellationCutoffHours',
    'walkInAgingThresholdMinutes',
  ];
  for (const key of numericKeys) {
    if (str(form[key]).trim() !== str(baseline[key]).trim()) {
      patch[key] = Number(form[key]);
    }
  }

  if (Boolean(form.onlinePaymentEnabled) !== Boolean(baseline.onlinePaymentEnabled)) {
    patch.onlinePaymentEnabled = Boolean(form.onlinePaymentEnabled);
  }
  if (Boolean(form.payAtClinicEnabled) !== Boolean(baseline.payAtClinicEnabled)) {
    patch.payAtClinicEnabled = Boolean(form.payAtClinicEnabled);
  }

  return patch;
}

export default function AdminClinicPage() {
  const { clinic, loading, error: loadError, refreshClinic, patchClinic } = useClinic();

  const [baseline, setBaseline] = useState(null);
  const [form, setForm] = useState(null);
  const [hours, setHours] = useState(() => parseWorkingHoursState('{"mon_sat":"09:00-20:00"}'));
  const [rawJsonMode, setRawJsonMode] = useState(false);

  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [message, setMessage] = useState('');
  const [saving, setSaving] = useState(false);
  const [discardOpen, setDiscardOpen] = useState(false);

  useEffect(() => {
    if (!clinic) return;
    const values = toFormValues(clinic);
    setBaseline(values);
    setForm(values);
    setHours(parseWorkingHoursState(values.workingHoursJson));
  }, [clinic]);

  const pendingPatch = useMemo(
    () => buildClinicPatchPayload(baseline, form, hours, rawJsonMode),
    [baseline, form, hours, rawJsonMode]
  );
  const isDirty = Object.keys(pendingPatch).length > 0;

  const updateField = (key, value) => {
    setForm((prev) => ({ ...prev, [key]: value }));
    setFieldErrors((prev) => {
      if (!prev[key]) return prev;
      const next = { ...prev };
      delete next[key];
      return next;
    });
  };

  const updateDay = (key, patch) => {
    setHours((prev) => ({
      ...prev,
      [key]: { ...prev[key], ...patch },
    }));
  };

  const copyMonToWeekdays = () => {
    const mon = hours.mon;
    setHours((prev) => ({
      ...prev,
      tue: { ...mon },
      wed: { ...mon },
      thu: { ...mon },
      fri: { ...mon },
    }));
  };

  const handleToggleJsonMode = () => {
    if (!rawJsonMode) {
      updateField('workingHoursJson', serializeWorkingHoursState(hours));
      setRawJsonMode(true);
    } else {
      try {
        JSON.parse(form.workingHoursJson);
        setHours(parseWorkingHoursState(form.workingHoursJson));
        setRawJsonMode(false);
        setFieldErrors((prev) => {
          const next = { ...prev };
          delete next.workingHoursJson;
          return next;
        });
      } catch {
        setFieldErrors((prev) => ({
          ...prev,
          workingHoursJson: 'Fix invalid JSON before switching back to the schedule editor.',
        }));
      }
    }
  };

  const handleDiscard = () => {
    if (!baseline) return;
    setForm(baseline);
    setHours(parseWorkingHoursState(baseline.workingHoursJson));
    setFieldErrors({});
    setError('');
    setMessage('');
    setRawJsonMode(false);
    setDiscardOpen(false);
  };

  const validate = () => {
    const errs = {};

    if (!form.name.trim()) {
      errs.name = 'Clinic name is required.';
    } else if (form.name.trim().length > 150) {
      errs.name = 'Clinic name must be at most 150 characters.';
    }

    if (!isValidIanaTimezone(form.timezone)) {
      errs.timezone = 'Must be a valid IANA timezone (e.g., Asia/Kolkata, UTC).';
    }

    const normalizedContact = form.contactNumber.replace(/[\s\-()]/g, '').trim();
    if (normalizedContact && !PHONE_REGEX.test(normalizedContact)) {
      errs.contactNumber = 'Contact number must be a valid number (7–15 digits, optional +).';
    }

    if (form.email.trim() && !EMAIL_REGEX.test(form.email.trim())) {
      errs.email = 'Enter a valid email address.';
    }

    if (rawJsonMode) {
      try {
        const parsed = JSON.parse(form.workingHoursJson);
        if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
          errs.workingHoursJson = 'Working hours JSON must be a JSON object.';
        }
      } catch {
        errs.workingHoursJson = 'Working hours must be valid JSON.';
      }
    } else {
      for (const { key, label } of DAYS) {
        const entry = hours[key];
        if (!entry.open) continue;
        if (!entry.start || !entry.end || entry.start >= entry.end) {
          errs.workingHoursJson = `${label}: closing time must be after opening time.`;
          break;
        }
      }
    }

    const checkIntRange = (key, min, max, label) => {
      const raw = String(form[key]).trim();
      const num = Number(raw);
      if (raw === '' || !Number.isInteger(num) || num < min || num > max) {
        errs[key] = `${label} must be an integer between ${min} and ${max}.`;
      }
    };

    checkIntRange('slotHoldDurationMinutes', 1, 120, 'Slot hold duration');
    checkIntRange('earlyCheckInMinutes', 0, 240, 'Early check-in window');
    checkIntRange('lateCheckInGraceMinutes', 0, 240, 'Late check-in grace');
    checkIntRange('defaultMaxWalkInsPerDay', 0, 500, 'Default max walk-ins per day');
    checkIntRange('cancellationCutoffHours', 0, 168, 'Cancellation cutoff hours');
    checkIntRange(
      'walkInAgingThresholdMinutes',
      5,
      240,
      'Walk-in aging threshold'
    );

    return errs;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (saving) return;
    setError('');
    setMessage('');

    const validationErrors = validate();
    if (Object.keys(validationErrors).length > 0) {
      setFieldErrors(validationErrors);
      setError('Please fix the highlighted fields before saving.');
      return;
    }

    if (!isDirty) {
      setMessage('No changes to save.');
      return;
    }

    setFieldErrors({});
    setSaving(true);
    try {
      const updated = await patchClinic(pendingPatch);
      const nextBaseline = updated
        ? toFormValues(updated)
        : {
            ...baseline,
            ...form,
            workingHoursJson: rawJsonMode
              ? form.workingHoursJson.trim()
              : serializeWorkingHoursState(hours),
          };
      setBaseline(nextBaseline);
      setForm(nextBaseline);
      setHours(parseWorkingHoursState(nextBaseline.workingHoursJson));
      setMessage(
        `Saved ${Object.keys(pendingPatch).length} updated setting${Object.keys(pendingPatch).length === 1 ? '' : 's'}.`
      );
    } catch (err) {
      const parsed = parseApiError(err);
      setError(parsed.message || 'Failed to save clinic configuration.');
      setFieldErrors(parsed.fieldErrors || {});
    } finally {
      setSaving(false);
    }
  };

  if (!form) {
    return (
      <main className="container">
        <section className="card">
          <h1>Clinic Settings &amp; Policies</h1>
          {loading ? (
            <Spinner label="Loading clinic configuration..." />
          ) : (
            <Alert variant="error" onRetry={refreshClinic}>
              {loadError || 'Clinic configuration unavailable.'}
            </Alert>
          )}
        </section>
      </main>
    );
  }

  return (
    <main className="container">
      <section className="card">
        <div className="row-between">
          <div>
            <h1>Clinic Settings &amp; Policies</h1>
            <p className="muted" style={{ marginBottom: 0 }}>
              Singleton clinic configuration (ADMIN only). Only modified fields are sent via PATCH.
            </p>
          </div>
          {isDirty && <span className="badge badge-warning">Unsaved changes</span>}
        </div>

        {(error || loadError) && (
          <Alert
            variant="error"
            onRetry={!error && loadError ? refreshClinic : undefined}
            className="section-gap"
          >
            {error || loadError}
          </Alert>
        )}
        {message && (
          <Alert
            variant="success"
            onDismiss={() => setMessage('')}
            className="section-gap"
          >
            {message}
          </Alert>
        )}

        <form onSubmit={handleSubmit} className="form section-gap" noValidate>
          <div className="grid-2">
            <div className="form-field">
              <label htmlFor="clinic-name">Clinic name</label>
              <input
                id="clinic-name"
                value={form.name}
                onChange={(e) => updateField('name', e.target.value)}
                aria-invalid={Boolean(fieldErrors.name || fieldErrors.clinicName)}
              />
              {(fieldErrors.name || fieldErrors.clinicName) && (
                <span className="field-error" role="alert">
                  {fieldErrors.name || fieldErrors.clinicName}
                </span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="clinic-timezone">Timezone (IANA)</label>
              <input
                id="clinic-timezone"
                value={form.timezone}
                onChange={(e) => updateField('timezone', e.target.value)}
                placeholder="Asia/Kolkata"
                aria-invalid={Boolean(fieldErrors.timezone)}
              />
              {fieldErrors.timezone && (
                <span className="field-error" role="alert">
                  {fieldErrors.timezone}
                </span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="clinic-contact">Contact number</label>
              <input
                id="clinic-contact"
                type="tel"
                value={form.contactNumber}
                onChange={(e) => updateField('contactNumber', e.target.value)}
                placeholder="+919876543210"
                aria-invalid={Boolean(fieldErrors.contactNumber)}
              />
              {fieldErrors.contactNumber && (
                <span className="field-error" role="alert">
                  {fieldErrors.contactNumber}
                </span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="clinic-email">Email</label>
              <input
                id="clinic-email"
                type="email"
                value={form.email}
                onChange={(e) => updateField('email', e.target.value)}
                aria-invalid={Boolean(fieldErrors.email)}
              />
              {fieldErrors.email && (
                <span className="field-error" role="alert">
                  {fieldErrors.email}
                </span>
              )}
            </div>
          </div>

          <div className="form-field">
            <label htmlFor="clinic-address">Address</label>
            <input
              id="clinic-address"
              type="text"
              value={form.address}
              onChange={(e) => updateField('address', e.target.value)}
              aria-invalid={Boolean(fieldErrors.address)}
            />
            {fieldErrors.address && (
              <span className="field-error" role="alert">
                {fieldErrors.address}
              </span>
            )}
          </div>

          <fieldset className="card hours-fieldset">
            <div className="row-between">
              <legend>Working hours</legend>
              <div className="actions">
                {!rawJsonMode && (
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={copyMonToWeekdays}
                    disabled={saving}
                  >
                    Copy Mon to Tue–Fri
                  </button>
                )}
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={handleToggleJsonMode}
                  disabled={saving}
                >
                  {rawJsonMode ? 'Schedule editor' : 'Edit raw JSON'}
                </button>
              </div>
            </div>

            {rawJsonMode ? (
              <div className="form-field">
                <label htmlFor="clinic-working-hours-json">Working hours JSON</label>
                <textarea
                  id="clinic-working-hours-json"
                  rows={5}
                  className="mono"
                  value={form.workingHoursJson}
                  onChange={(e) => updateField('workingHoursJson', e.target.value)}
                  aria-invalid={Boolean(fieldErrors.workingHoursJson)}
                />
              </div>
            ) : (
              <div className="hours-grid">
                {DAYS.map(({ key, label }) => {
                  const entry = hours[key];
                  return (
                    <div key={key} className="hours-row">
                      <label className="checkbox">
                        <input
                          type="checkbox"
                          checked={entry.open}
                          onChange={(e) => updateDay(key, { open: e.target.checked })}
                          disabled={saving}
                        />
                        <span>
                          {label} ({entry.open ? 'open' : 'closed'})
                        </span>
                      </label>
                      <input
                        type="time"
                        value={entry.start}
                        disabled={!entry.open || saving}
                        onChange={(e) => updateDay(key, { start: e.target.value })}
                        aria-label={`${label} opening time`}
                      />
                      <input
                        type="time"
                        value={entry.end}
                        disabled={!entry.open || saving}
                        onChange={(e) => updateDay(key, { end: e.target.value })}
                        aria-label={`${label} closing time`}
                      />
                    </div>
                  );
                })}
              </div>
            )}

            {fieldErrors.workingHoursJson && (
              <span className="field-error" role="alert" style={{ marginTop: 8, display: 'block' }}>
                {fieldErrors.workingHoursJson}
              </span>
            )}
          </fieldset>

          <div className="grid-3">
            <div className="form-field">
              <label htmlFor="clinic-slot-hold">Slot hold (minutes)</label>
              <input
                id="clinic-slot-hold"
                type="number"
                min={1}
                max={120}
                value={form.slotHoldDurationMinutes}
                onChange={(e) => updateField('slotHoldDurationMinutes', e.target.value)}
                aria-invalid={Boolean(fieldErrors.slotHoldDurationMinutes)}
              />
              {fieldErrors.slotHoldDurationMinutes && (
                <span className="field-error" role="alert">
                  {fieldErrors.slotHoldDurationMinutes}
                </span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="clinic-early-checkin">Early check-in (minutes)</label>
              <input
                id="clinic-early-checkin"
                type="number"
                min={0}
                max={240}
                value={form.earlyCheckInMinutes}
                onChange={(e) => updateField('earlyCheckInMinutes', e.target.value)}
                aria-invalid={Boolean(fieldErrors.earlyCheckInMinutes)}
              />
              {fieldErrors.earlyCheckInMinutes && (
                <span className="field-error" role="alert">
                  {fieldErrors.earlyCheckInMinutes}
                </span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="clinic-late-grace">Late arrival grace (minutes)</label>
              <input
                id="clinic-late-grace"
                type="number"
                min={0}
                max={240}
                value={form.lateCheckInGraceMinutes}
                onChange={(e) => updateField('lateCheckInGraceMinutes', e.target.value)}
                aria-invalid={Boolean(fieldErrors.lateCheckInGraceMinutes)}
              />
              {fieldErrors.lateCheckInGraceMinutes && (
                <span className="field-error" role="alert">
                  {fieldErrors.lateCheckInGraceMinutes}
                </span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="clinic-max-walkins">Max walk-ins / day</label>
              <input
                id="clinic-max-walkins"
                type="number"
                min={0}
                max={500}
                value={form.defaultMaxWalkInsPerDay}
                onChange={(e) => updateField('defaultMaxWalkInsPerDay', e.target.value)}
                aria-invalid={Boolean(fieldErrors.defaultMaxWalkInsPerDay)}
              />
              {fieldErrors.defaultMaxWalkInsPerDay && (
                <span className="field-error" role="alert">
                  {fieldErrors.defaultMaxWalkInsPerDay}
                </span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="clinic-cancel-cutoff">Cancellation cutoff (hours)</label>
              <input
                id="clinic-cancel-cutoff"
                type="number"
                min={0}
                max={168}
                value={form.cancellationCutoffHours}
                onChange={(e) => updateField('cancellationCutoffHours', e.target.value)}
                aria-invalid={Boolean(fieldErrors.cancellationCutoffHours)}
              />
              {fieldErrors.cancellationCutoffHours && (
                <span className="field-error" role="alert">
                  {fieldErrors.cancellationCutoffHours}
                </span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="clinic-aging-threshold">Walk-in aging threshold (minutes)</label>
              <input
                id="clinic-aging-threshold"
                type="number"
                min={5}
                max={240}
                value={form.walkInAgingThresholdMinutes}
                onChange={(e) => updateField('walkInAgingThresholdMinutes', e.target.value)}
                aria-invalid={Boolean(fieldErrors.walkInAgingThresholdMinutes)}
              />
              {fieldErrors.walkInAgingThresholdMinutes && (
                <span className="field-error" role="alert">
                  {fieldErrors.walkInAgingThresholdMinutes}
                </span>
              )}
            </div>
          </div>

          <div className="checkbox-row">
            <label className="checkbox">
              <input
                type="checkbox"
                checked={form.onlinePaymentEnabled}
                onChange={(e) => updateField('onlinePaymentEnabled', e.target.checked)}
              />
              Online payment enabled
            </label>
            <label className="checkbox">
              <input
                type="checkbox"
                checked={form.payAtClinicEnabled}
                onChange={(e) => updateField('payAtClinicEnabled', e.target.checked)}
              />
              Pay at clinic enabled
            </label>
          </div>

          <div className="actions">
            <button
              type="submit"
              className="btn btn-primary"
              disabled={saving || !isDirty}
            >
              {saving ? 'Saving...' : 'Save changes'}
            </button>
            <button
              type="button"
              className="btn btn-secondary"
              disabled={saving || !isDirty}
              onClick={() => setDiscardOpen(true)}
            >
              Discard changes
            </button>
          </div>
        </form>
      </section>

      <ConfirmModal
        open={discardOpen}
        title="Discard unsaved clinic edits?"
        message="All unsaved changes to clinic configuration will be reverted to the last saved values."
        confirmLabel="Discard changes"
        onConfirm={handleDiscard}
        onCancel={() => setDiscardOpen(false)}
      />
    </main>
  );
}
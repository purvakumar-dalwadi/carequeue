import React, { useEffect, useState } from 'react';
import { useClinic } from '../context/ClinicContext.jsx';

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

  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
    return next;
  }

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
    const entry = hoursState[key];
    payload[key] = entry.open ? `${entry.start}-${entry.end}` : 'closed';
  }
  return JSON.stringify(payload);
}

export default function AdminClinicPage() {
  const { clinic, loading, error: loadError, updateClinic } = useClinic();
  const [form, setForm] = useState(null);
  const [hours, setHours] = useState(() => parseWorkingHoursState('{"mon_sat":"09:00-20:00"}'));
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!clinic) return;
    const rawHours = clinic.workingHoursJson || '{"mon_sat":"09:00-20:00"}';
    setHours(parseWorkingHoursState(rawHours));
    setForm({
      name: clinic.name || '',
      address: clinic.address || '',
      contactNumber: clinic.contactNumber || '',
      email: clinic.email || '',
      timezone: clinic.timezone || 'Asia/Kolkata',
      workingHoursJson: rawHours,
      slotHoldDurationMinutes: clinic.slotHoldDurationMinutes ?? 10,
      earlyCheckInMinutes: clinic.earlyCheckInMinutes ?? 30,
      lateCheckInGraceMinutes: clinic.lateCheckInGraceMinutes ?? 15,
      defaultMaxWalkInsPerDay: clinic.defaultMaxWalkInsPerDay ?? 20,
      onlinePaymentEnabled: Boolean(clinic.onlinePaymentEnabled),
      payAtClinicEnabled: Boolean(clinic.payAtClinicEnabled),
      cancellationCutoffHours: clinic.cancellationCutoffHours ?? 2,
      walkInAgingThresholdMinutes: clinic.walkInAgingThresholdMinutes ?? 30,
    });
  }, [clinic]);

  const updateField = (key, value) => {
    setForm((prev) => ({ ...prev, [key]: value }));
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

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (saving) return;
    setError('');
    setMessage('');

    for (const { key, label } of DAYS) {
      const entry = hours[key];
      if (!entry.open) continue;
      if (!entry.start || !entry.end || entry.start >= entry.end) {
        setError(`${label}: end time must be after start time.`);
        return;
      }
    }

    const normalizedContact = (form.contactNumber || '').replace(/[\s\-()]/g, '').trim();
    if (normalizedContact && !/^\+?[1-9][0-9]{6,14}$/.test(normalizedContact)) {
      setError('Contact number must be a valid international or local number (7–15 digits).');
      return;
    }

    const serializedHours = serializeWorkingHoursState(hours);
    const payload = {
      ...form,
      contactNumber: normalizedContact || null,
      workingHoursJson: serializedHours,
      slotHoldDurationMinutes: Number(form.slotHoldDurationMinutes),
      earlyCheckInMinutes: Number(form.earlyCheckInMinutes),
      lateCheckInGraceMinutes: Number(form.lateCheckInGraceMinutes),
      defaultMaxWalkInsPerDay: Number(form.defaultMaxWalkInsPerDay),
      cancellationCutoffHours: Number(form.cancellationCutoffHours),
      walkInAgingThresholdMinutes: Number(form.walkInAgingThresholdMinutes),
    };

    setSaving(true);
    try {
      await updateClinic(payload);
      setForm((prev) => ({ ...prev, workingHoursJson: serializedHours }));
      setMessage('Clinic configuration saved successfully.');
    } catch (err) {
      setError(err?.message || 'Failed to save clinic configuration.');
    } finally {
      setSaving(false);
    }
  };

  if (!form) {
    return (
      <main className="container">
        <p className="muted">
          {loadError || (loading ? 'Loading clinic configuration...' : 'Clinic configuration unavailable.')}
        </p>
      </main>
    );
  }

  return (
    <main className="container">
      <section className="card">
        <h1>Clinic Settings &amp; Policies</h1>
        <p className="muted">
          Singleton clinic configuration (ADMIN only). Changing timezone affects interpretation of
          all clinic business dates.
        </p>

        {(error || loadError) && (
          <div className="alert alert-error" role="alert" aria-live="polite">
            {error || loadError}
          </div>
        )}
        {message && (
          <div className="alert alert-success" role="status" aria-live="polite">
            {message}
          </div>
        )}

        <form onSubmit={handleSubmit} className="form">
          <div className="grid-2">
            <label>
              Clinic name
              <input
                value={form.name}
                onChange={(e) => updateField('name', e.target.value)}
                required
              />
            </label>
            <label>
              Timezone (IANA)
              <input
                value={form.timezone}
                onChange={(e) => updateField('timezone', e.target.value)}
                required
              />
            </label>
            <label>
              Contact number
              <input
                value={form.contactNumber}
                onChange={(e) => updateField('contactNumber', e.target.value)}
              />
            </label>
            <label>
              Email
              <input
                type="email"
                value={form.email}
                onChange={(e) => updateField('email', e.target.value)}
              />
            </label>
          </div>

          <label>
            Address
            <input
              value={form.address}
              onChange={(e) => updateField('address', e.target.value)}
            />
          </label>

          <fieldset className="card">
            <div className="flex-between">
              <legend>Working hours</legend>
              <button
                type="button"
                className="btn"
                onClick={copyMonToWeekdays}
                disabled={saving}
              >
                Copy Mon to Tue–Fri
              </button>
            </div>

            {DAYS.map(({ key, label }) => {
              const entry = hours[key];
              return (
                <div key={key} className="grid-3" style={{ alignItems: 'center' }}>
                  <label className="checkbox">
                    <input
                      type="checkbox"
                      checked={entry.open}
                      onChange={(e) => updateDay(key, { open: e.target.checked })}
                      disabled={saving}
                    />
                    {label} {entry.open ? 'open' : 'closed'}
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
          </fieldset>

          <div className="grid-3">
            <label>
              Slot hold (minutes)
              <input
                type="number"
                min={1}
                max={120}
                value={form.slotHoldDurationMinutes}
                onChange={(e) => updateField('slotHoldDurationMinutes', e.target.value)}
                required
              />
            </label>
            <label>
              Early check-in (minutes)
              <input
                type="number"
                min={0}
                max={240}
                value={form.earlyCheckInMinutes}
                onChange={(e) => updateField('earlyCheckInMinutes', e.target.value)}
                required
              />
            </label>
            <label>
              Late arrival grace (minutes)
              <input
                type="number"
                min={0}
                max={240}
                value={form.lateCheckInGraceMinutes}
                onChange={(e) => updateField('lateCheckInGraceMinutes', e.target.value)}
                required
              />
            </label>
            <label>
              Max walk-ins / day
              <input
                type="number"
                min={0}
                max={500}
                value={form.defaultMaxWalkInsPerDay}
                onChange={(e) => updateField('defaultMaxWalkInsPerDay', e.target.value)}
                required
              />
            </label>
            <label>
              Cancellation cutoff (hours)
              <input
                type="number"
                min={0}
                max={168}
                value={form.cancellationCutoffHours}
                onChange={(e) => updateField('cancellationCutoffHours', e.target.value)}
                required
              />
            </label>
            <label>
              Walk-in aging threshold (minutes)
              <input
                type="number"
                min={5}
                max={240}
                value={form.walkInAgingThresholdMinutes}
                onChange={(e) => updateField('walkInAgingThresholdMinutes', e.target.value)}
                required
              />
            </label>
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

          <button type="submit" className="btn btn-primary" disabled={saving}>
            {saving ? 'Saving...' : 'Save configuration'}
          </button>
        </form>
      </section>
    </main>
  );
}

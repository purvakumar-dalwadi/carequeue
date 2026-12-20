import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { clinicApi } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';

const DAYS = [
  { key: 'mon', short: 'Mon', label: 'Monday' },
  { key: 'tue', short: 'Tue', label: 'Tuesday' },
  { key: 'wed', short: 'Wed', label: 'Wednesday' },
  { key: 'thu', short: 'Thu', label: 'Thursday' },
  { key: 'fri', short: 'Fri', label: 'Friday' },
  { key: 'sat', short: 'Sat', label: 'Saturday' },
  { key: 'sun', short: 'Sun', label: 'Sunday' },
];

function to12Hour(hhmm) {
  const [hStr, mStr] = hhmm.split(':');
  const h = Number(hStr);
  const m = Number(mStr);
  if (Number.isNaN(h) || Number.isNaN(m)) return hhmm;
  const period = h >= 12 ? 'PM' : 'AM';
  const hour12 = h % 12 || 12;
  return `${hour12}:${String(m).padStart(2, '0')} ${period}`;
}

function toMinutes(hhmm) {
  const [h, m] = hhmm.split(':').map(Number);
  return h * 60 + m;
}

function normalizeDayHours(rawJson) {
  const result = {};
  if (!rawJson) return result;

  let parsed = rawJson;
  if (typeof rawJson === 'string') {
    try {
      parsed = JSON.parse(rawJson);
    } catch {
      return result;
    }
  }
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return result;

  if (typeof parsed.mon_sat === 'string' && !parsed.mon) {
    const m = parsed.mon_sat.match(/^(\d{2}:\d{2})\s*-\s*(\d{2}:\d{2})$/);
    if (m) {
      for (const k of ['mon', 'tue', 'wed', 'thu', 'fri', 'sat']) {
        result[k] = { open: true, start: m[1], end: m[2] };
      }
    }
  }

  for (const { key } of DAYS) {
    const val = parsed[key] ?? parsed[key.toUpperCase()];
    if (!val) continue;
    if (typeof val === 'string') {
      const lower = val.trim().toLowerCase();
      if (lower === 'closed' || lower === 'off') {
        result[key] = { open: false };
      } else {
        const m = lower.match(/^(\d{2}:\d{2})\s*-\s*(\d{2}:\d{2})$/);
        if (m) result[key] = { open: true, start: m[1], end: m[2] };
      }
    } else if (typeof val === 'object') {
      const open = val.open !== undefined ? Boolean(val.open) : !val.closed;
      result[key] = open
        ? { open: true, start: val.start || val.open, end: val.end || val.close }
        : { open: false };
    }
  }

  return result;
}

function getClinicNow(timezone) {
  try {
    const now = new Date();
    const dayStr = new Intl.DateTimeFormat('en-US', {
      timeZone: timezone || 'Asia/Kolkata',
      weekday: 'short',
    })
      .format(now)
      .toLowerCase();
    const parts = new Intl.DateTimeFormat('en-GB', {
      timeZone: timezone || 'Asia/Kolkata',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    }).formatToParts(now);
    const hour = Number(parts.find((p) => p.type === 'hour')?.value ?? 0);
    const minute = Number(parts.find((p) => p.type === 'minute')?.value ?? 0);
    return { dayKey: dayStr.slice(0, 3), minutesNow: hour * 60 + minute };
  } catch {
    return { dayKey: 'mon', minutesNow: 0 };
  }
}

export default function HomePage() {
  const { user, hasRole } = useAuth();
  const [clinic, setClinic] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    clinicApi
      .get()
      .then((data) => {
        if (active) setClinic(data);
      })
      .catch((err) => {
        if (active) setError(err.message || 'Unable to load clinic configuration.');
      });
    return () => {
      active = false;
    };
  }, []);

  const dayMap = normalizeDayHours(clinic?.workingHoursJson);
  const { dayKey: todayKey, minutesNow } = getClinicNow(clinic?.timezone);
  const todayEntry = dayMap[todayKey];
  const isOpenNow =
    Boolean(todayEntry?.open) &&
    minutesNow >= toMinutes(todayEntry.start) &&
    minutesNow < toMinutes(todayEntry.end);
  const hasHours = Object.keys(dayMap).length > 0;

  return (
    <main className="container">
      <section className="card hero-card">
        <h1>Skip the Waiting Room Guesswork</h1>
        <p className="muted">
          Book outpatient appointments, check in on arrival, and track your live queue position at{' '}
          <strong>{clinic?.name || 'CareQueue Outpatient Clinic'}</strong>.
        </p>

        <div className="actions">
          {user ? (
            <>
              <Link to="/sessions" className="btn btn-primary">
                Manage Active Sessions
              </Link>
              {hasRole('ADMIN') && (
                <Link to="/admin/clinic" className="btn btn-secondary">
                  Update Clinic Settings
                </Link>
              )}
            </>
          ) : (
            <>
              <Link to="/register" className="btn btn-primary">
                Create Patient Account
              </Link>
              <Link to="/login" className="btn btn-secondary">
                Sign In to Your Account
              </Link>
            </>
          )}
        </div>
      </section>

      {error && <div className="alert alert-error">{error}</div>}

      {clinic && (
        <>
          <section className="card section-gap">
            <h2>Clinic Hours &amp; Contact</h2>
            <dl className="details-grid">
              <div>
                <dt>Clinic Name</dt>
                <dd>{clinic.name}</dd>
              </div>
              <div>
                <dt>Timezone</dt>
                <dd>{clinic.timezone}</dd>
              </div>
              <div>
                <dt>Contact Number</dt>
                <dd>{clinic.contactNumber || 'Not configured'}</dd>
              </div>
              <div>
                <dt>Email</dt>
                <dd>{clinic.email || 'Not configured'}</dd>
              </div>
              <div>
                <dt>Address</dt>
                <dd>{clinic.address || 'Not configured'}</dd>
              </div>
              <div>
                <dt>Payment Options</dt>
                <dd>
                  {[
                    clinic.onlinePaymentEnabled ? 'Online Payment' : null,
                    clinic.payAtClinicEnabled ? 'Pay at Clinic' : null,
                  ]
                    .filter(Boolean)
                    .join(' · ') || 'None enabled'}
                </dd>
              </div>
            </dl>

            {hasHours && (
              <div style={{ marginTop: '1.5rem' }}>
                <div
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    marginBottom: '0.75rem',
                    gap: '0.5rem',
                  }}
                >
                  <h3 style={{ margin: 0 }}>Weekly Working Hours</h3>
                  <span
                    style={{
                      fontSize: '0.8rem',
                      fontWeight: 600,
                      padding: '0.2rem 0.6rem',
                      borderRadius: '999px',
                      backgroundColor: isOpenNow ? '#dcfce7' : '#fee2e2',
                      color: isOpenNow ? '#166534' : '#991b1b',
                    }}
                  >
                    {isOpenNow ? 'Open now' : 'Closed now'}
                  </span>
                </div>

                <div
                  style={{
                    border: '1px solid rgba(148, 163, 184, 0.35)',
                    borderRadius: '10px',
                    overflow: 'hidden',
                  }}
                >
                  {DAYS.map(({ key, label }, idx) => {
                    const entry = dayMap[key];
                    const isToday = key === todayKey;
                    return (
                      <div
                        key={key}
                        style={{
                          display: 'flex',
                          justifyContent: 'space-between',
                          alignItems: 'center',
                          padding: '0.6rem 0.9rem',
                          borderTop: idx === 0 ? 'none' : '1px solid rgba(148, 163, 184, 0.25)',
                          backgroundColor: isToday ? 'rgba(59, 130, 246, 0.08)' : 'transparent',
                          fontWeight: isToday ? 600 : 400,
                        }}
                      >
                        <span>
                          {label}
                          {isToday && (
                            <span
                              style={{
                                marginLeft: '0.5rem',
                                fontSize: '0.72rem',
                                opacity: 0.75,
                              }}
                            >
                              (Today)
                            </span>
                          )}
                        </span>
                        <span style={{ color: entry?.open ? 'inherit' : '#dc2626' }}>
                          {entry?.open
                            ? `${to12Hour(entry.start)} – ${to12Hour(entry.end)}`
                            : 'Closed'}
                        </span>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}
          </section>

          <section className="card section-gap">
            <h2>Key Clinic Policies</h2>
            <ul className="policy-list">
              <li>
                <strong>Early check-in:</strong> Up to {clinic.earlyCheckInMinutes} minutes before
                your scheduled slot.
              </li>
              <li>
                <strong>Late arrival grace:</strong> Up to {clinic.lateCheckInGraceMinutes} minutes
                after your scheduled slot.
              </li>
              <li>
                <strong>Cancellation cutoff:</strong> Cancel or reschedule up to{' '}
                {clinic.cancellationCutoffHours} hours before your visit.
              </li>
              <li>
                <strong>Walk-in availability:</strong> Up to {clinic.defaultMaxWalkInsPerDay}{' '}
                walk-in tokens per day.
              </li>
              <li>
                <strong>Online payment slot hold:</strong> Slots are held for{' '}
                {clinic.slotHoldDurationMinutes} minutes while you complete payment.
              </li>
              <li>
                <strong>Walk-in fairness threshold:</strong> Waiting walk-ins receive aged priority
                after {clinic.walkInAgingThresholdMinutes} minutes.
              </li>
            </ul>
          </section>
        </>
      )}
    </main>
  );
}
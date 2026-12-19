import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { clinicApi } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';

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

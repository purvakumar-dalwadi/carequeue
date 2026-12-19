import React, { useEffect, useState } from 'react';
import { clinicApi } from '../api/client.js';

export default function AdminClinicPage() {
  const [form, setForm] = useState(null);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    clinicApi
      .get()
      .then((data) => {
        setForm({
          name: data.name || '',
          address: data.address || '',
          contactNumber: data.contactNumber || '',
          email: data.email || '',
          timezone: data.timezone || 'Asia/Kolkata',
          workingHoursJson: data.workingHoursJson || '{"mon_sat":"09:00-20:00"}',
          slotHoldDurationMinutes: data.slotHoldDurationMinutes ?? 10,
          earlyCheckInMinutes: data.earlyCheckInMinutes ?? 30,
          lateCheckInGraceMinutes: data.lateCheckInGraceMinutes ?? 15,
          defaultMaxWalkInsPerDay: data.defaultMaxWalkInsPerDay ?? 20,
          onlinePaymentEnabled: Boolean(data.onlinePaymentEnabled),
          payAtClinicEnabled: Boolean(data.payAtClinicEnabled),
          cancellationCutoffHours: data.cancellationCutoffHours ?? 2,
          walkInAgingThresholdMinutes: data.walkInAgingThresholdMinutes ?? 30,
        });
      })
      .catch((err) => setError(err.message || 'Unable to load clinic configuration.'));
  }, []);

  const updateField = (key, value) => {
    setForm((prev) => ({ ...prev, [key]: value }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setMessage('');

    try {
      JSON.parse(form.workingHoursJson);
    } catch {
      setError('Working hours must be valid JSON.');
      return;
    }

    setSaving(true);
    try {
      await clinicApi.update({
        ...form,
        slotHoldDurationMinutes: Number(form.slotHoldDurationMinutes),
        earlyCheckInMinutes: Number(form.earlyCheckInMinutes),
        lateCheckInGraceMinutes: Number(form.lateCheckInGraceMinutes),
        defaultMaxWalkInsPerDay: Number(form.defaultMaxWalkInsPerDay),
        cancellationCutoffHours: Number(form.cancellationCutoffHours),
        walkInAgingThresholdMinutes: Number(form.walkInAgingThresholdMinutes),
      });
      setMessage('Clinic configuration saved successfully.');
    } catch (err) {
      setError(err.message || 'Failed to save clinic configuration.');
    } finally {
      setSaving(false);
    }
  };

  if (!form) {
    return (
      <main className="container">
        <p className="muted">{error || 'Loading clinic configuration...'}</p>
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

        {error && <div className="alert alert-error">{error}</div>}
        {message && <div className="alert alert-success">{message}</div>}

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

          <label>
            Working hours JSON
            <input
              value={form.workingHoursJson}
              onChange={(e) => updateField('workingHoursJson', e.target.value)}
              required
            />
          </label>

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

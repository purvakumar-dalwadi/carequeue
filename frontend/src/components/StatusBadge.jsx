import React from 'react';

const TONE_MAP = {
  ACTIVE: 'success',
  SUSPENDED: 'danger',
  INACTIVE: 'neutral',
  CURRENT: 'primary',
  ADMIN: 'info',
  DOCTOR: 'success',
  RECEPTIONIST: 'warning',
  PATIENT: 'neutral',
};

export default function StatusBadge({ value, label }) {
  const key = String(value || '').toUpperCase();
  const tone = TONE_MAP[key] || 'neutral';
  return <span className={`badge badge-${tone}`}>{label || value}</span>;
}

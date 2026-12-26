import React from 'react';

export default function Spinner({ label = 'Loading...', inline = false }) {
  return (
    <div
      className={inline ? 'spinner-wrap inline' : 'spinner-wrap'}
      role="status"
      aria-live="polite"
    >
      <span className="spinner" aria-hidden="true" />
      <span className="spinner-label">{label}</span>
    </div>
  );
}

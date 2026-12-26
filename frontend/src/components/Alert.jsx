import React from 'react';

export default function Alert({
  variant = 'info',
  children,
  onRetry,
  retryLabel = 'Retry',
  onDismiss,
  className = '',
}) {
  const isUrgent = variant === 'error' || variant === 'warning';
  return (
    <div
      className={`alert alert-${variant} ${className}`.trim()}
      role={isUrgent ? 'alert' : 'status'}
      aria-live={isUrgent ? 'assertive' : 'polite'}
    >
      <div className="alert-body">{children}</div>
      {(onRetry || onDismiss) && (
        <div className="alert-actions">
          {onRetry && (
            <button type="button" className="btn btn-secondary btn-sm" onClick={onRetry}>
              {retryLabel}
            </button>
          )}
          {onDismiss && (
            <button
              type="button"
              className="alert-dismiss"
              onClick={onDismiss}
              aria-label="Dismiss notification"
            >
              ×
            </button>
          )}
        </div>
      )}
    </div>
  );
}

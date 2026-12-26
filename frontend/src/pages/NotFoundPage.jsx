import React from 'react';
import { Link } from 'react-router-dom';

export default function NotFoundPage() {
  return (
    <main className="container narrow">
      <section className="card">
        <p className="status-code-eyebrow">404 Not Found</p>
        <h1>Page Not Found</h1>
        <p className="muted">
          The page you requested does not exist or may have moved.
        </p>
        <Link to="/" className="btn btn-primary">
          Back to home
        </Link>
      </section>
    </main>
  );
}

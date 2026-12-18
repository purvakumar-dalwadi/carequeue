import React from 'react';
import { TopBar } from '../components/TopBar.jsx';

export function HomePage() {
  return (
    <>
      <TopBar />
      <main className="container">
        <section className="card">
          <h1 style={{ marginTop: 0 }}>CareQueue Skeleton Ready</h1>
          <p>
            React 19 + Vite (JSX) frontend and Spring Boot 3.5 + PostgreSQL backend
            project structure is initialized.
          </p>
        </section>
      </main>
    </>
  );
}

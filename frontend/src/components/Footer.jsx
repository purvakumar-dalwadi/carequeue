import React from 'react';
import { useClinic } from '../context/ClinicContext.jsx';

export default function Footer() {
  const { clinic } = useClinic();
  const clinicName = clinic?.name || 'CareQueue Outpatient Clinic';

  return (
    <footer className="footer">
      <div className="footer-inner">
        <p>
          <strong>{clinicName}</strong> — Appointment and live queue management only.
          This platform is not an electronic medical record and does not provide medical advice,
          diagnosis, or prescriptions. For medical emergencies, contact emergency services
          immediately.
        </p>
      </div>
    </footer>
  );
}

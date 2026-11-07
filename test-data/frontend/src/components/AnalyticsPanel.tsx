import React, { useEffect, useState } from 'react';

export const AnalyticsPanel: React.FC = () => {
  const [data, setData] = useState<any>(null);

  useEffect(() => {
    // MATCHES backend: GET /api/v2/reports/analytics
    fetch('/api/v2/reports/analytics?startDate=2024-01-01&endDate=2024-12-31')
      .then(res => res.json())
      .then(setData);
  }, []);

  // ORPHAN: Old analytics endpoint
  const loadOldAnalytics = async () => {
    return fetch('/api/v1/analytics/old').then(r => r.json());
  };

  return <div>Analytics Panel</div>;
};

export default AnalyticsPanel;

import React, { useEffect, useState } from 'react';
import axios from 'axios';

interface User {
  id: string;
  name: string;
  email: string;
}

export const UserDashboard: React.FC = () => {
  const [users, setUsers] = useState<User[]>([]);

  useEffect(() => {
    fetch('/api/v2/users?page=1&limit=20')
      .then(res => res.json())
      .then(data => setUsers(data));
  }, []);

  const createUser = async (name: string, email: string) => {
    await axios.post('/api/v2/users', { name, email });
  };

  const deleteUser = async (id: string) => {
    await fetch(`/api/v2/users/${id}`, { method: 'DELETE' });
  };

  const loadLegacyUsers = async () => {
    const response = await fetch('/api/v1/users/legacy');
    return response.json();
  };

  const fetchUserProfile = async (id: string) => {
    const response = await fetch(`/api/v1/users/${id}/profile`);
    return response.json();
  };

  return (
    <div>
      <h1>User Dashboard</h1>
      <ul>
        {users.map(user => (
          <li key={user.id}>{user.name} ({user.email})</li>
        ))}
      </ul>
    </div>
  );
};

export default UserDashboard;

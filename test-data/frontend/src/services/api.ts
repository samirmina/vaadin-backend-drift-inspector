import axios from 'axios';

const API_BASE = '/api/v2';

export const userService = {
  getAll: () => axios.get(`${API_BASE}/users`),
  getById: (id: string) => axios.get(`${API_BASE}/users/${id}`),
  create: (data: { name: string; email: string }) => axios.post(`${API_BASE}/users`, data),
  update: (id: string, data: Partial<{ name: string; email: string }>) => 
    axios.put(`${API_BASE}/users/${id}`, data),
  delete: (id: string) => axios.delete(`${API_BASE}/users/${id}`),
};

// DUPLICATE: Same endpoint called from multiple places
export const fetchUsers = () => axios.get('/api/v2/users');
export const loadUserList = () => axios.get('/api/v2/users');
export const getUsersForAdmin = () => axios.get('/api/v2/users');
export const getUsersForDashboard = () => axios.get('/api/v2/users');
export const getUsersForReport = () => axios.get('/api/v2/users');

export const productService = {
  getAll: () => axios.get(`${API_BASE}/products`),
};

export const orderService = {
  create: (data: any) => axios.post(`${API_BASE}/orders`, data),
};

// ORPHAN: Old v1 endpoints
export const legacyService = {
  getUsers: () => axios.get('/api/v1/users'),
  getUserProfile: (id: string) => axios.get(`/api/v1/users/${id}/profile`),
  getAnalytics: () => axios.get('/api/v1/analytics'),
  getReports: () => axios.get('/api/v1/reports'),
};

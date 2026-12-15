import { useEffect, useState } from 'react';
import { api } from '../api/client';
import Avatar from '../components/Avatar';

export default function AdminDashboard({ me, onLogout }) {
  const [stats, setStats] = useState(null);
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  async function load() {
    setLoading(true);
    setError('');
    try {
      const [s, u] = await Promise.all([api('/api/admin/stats'), api('/api/admin/users')]);
      setStats(s);
      setUsers(u || []);
    } catch (e) {
      setError(e.message || 'Failed to load admin data');
    } finally {
      setLoading(false);
    }
  }

  async function deleteUser(u) {
    if (!window.confirm(`Delete user "${u.name}" (${u.handle})? This will also delete their messages.`)) return;
    try {
      await api(`/api/admin/users/${u.id}`, { method: 'DELETE' });
      setUsers(prev => prev.filter(x => x.id !== u.id));
      setStats(prev => prev ? { ...prev, users: Math.max(0, (prev.users || 1) - 1), onlineUsers: u.online ? Math.max(0, (prev.onlineUsers || 1) - 1) : prev.onlineUsers } : prev);
    } catch (e) {
      alert(e.message || 'Failed to delete user');
    }
  }

  async function blockUser(u) {
    const mins = window.prompt('Block for how many minutes?', '60');
    if (mins === null) return;
    const minutes = parseInt(mins, 10);
    if (!minutes || minutes <= 0) return alert('Enter a valid number of minutes.');
    try {
      const updated = await api(`/api/admin/users/${u.id}/block`, { method: 'POST', body: JSON.stringify({ minutes }) });
      setUsers(prev => prev.map(x => x.id === u.id ? updated : x));
    } catch (e) {
      alert(e.message || 'Failed to block user');
    }
  }

  async function unblockUser(u) {
    try {
      const updated = await api(`/api/admin/users/${u.id}/unblock`, { method: 'POST' });
      setUsers(prev => prev.map(x => x.id === u.id ? updated : x));
    } catch (e) {
      alert(e.message || 'Failed to unblock user');
    }
  }

  useEffect(() => { load(); }, []);

  return (
    <div style={{ minHeight: '100%', background: 'var(--bg)', color: 'var(--text)' }}>
      <div style={{ maxWidth: 1100, margin: '0 auto', padding: 20 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, marginBottom: 20, flexWrap: 'wrap' }}>
          <div>
            <h1 style={{ margin: 0, color: 'var(--accent)' }}>NarsiConnect Admin</h1>
            <div style={{ color: 'var(--muted)', marginTop: 4 }}>Signed in as {me?.name} ({me?.handle})</div>
          </div>
          <div style={{ flex: 1 }} />
          <button className="btn" onClick={load} style={{ width: 'auto', marginTop: 0, padding: '10px 16px' }}>Refresh</button>
          <button className="btn g" onClick={onLogout} style={{ width: 'auto', marginTop: 0, padding: '10px 16px', background: 'var(--line)', color: 'var(--text)' }}>Log out</button>
        </div>

        {error && <div className="err" style={{ marginBottom: 12 }}>{error}</div>}

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: 12, marginBottom: 20 }}>
          <StatCard label="Total users" value={stats?.users ?? (loading ? '…' : 0)} />
          <StatCard label="Online users" value={stats?.onlineUsers ?? (loading ? '…' : 0)} />
          <StatCard label="Total messages" value={stats?.messages ?? (loading ? '…' : 0)} />
        </div>

        <div style={{ background: 'var(--panel)', borderRadius: 14, boxShadow: '0 4px 24px #0001', overflow: 'hidden' }}>
          <div style={{ padding: '14px 16px', borderBottom: '1px solid var(--line)', fontWeight: 700 }}>Users</div>
          {loading ? (
            <div style={{ padding: 20, color: 'var(--muted)' }}>Loading…</div>
          ) : users.length === 0 ? (
            <div style={{ padding: 20, color: 'var(--muted)' }}>No users found.</div>
          ) : (
            <div style={{ overflowX: 'auto' }}>
              <table style={{ width: '100%', borderCollapse: 'collapse', minWidth: 720 }}>
                <thead>
                  <tr style={{ textAlign: 'left', color: 'var(--muted)', fontSize: 13 }}>
                    <th style={th}>User</th>
                    <th style={th}>Email / Phone</th>
                    <th style={th}>Role</th>
                    <th style={th}>Status</th>
                    <th style={th}>Last seen</th>
                    <th style={th}>Block</th>
                    <th style={th}>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {users.map(u => (
                    <tr key={u.id} style={{ borderTop: '1px solid var(--line)' }}>
                      <td style={td}>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                          <Avatar user={u} size={36} />
                          <div>
                            <div style={{ fontWeight: 600 }}>{u.name}</div>
                            <div style={{ fontSize: 12, color: 'var(--muted)' }}>{u.about || ''}</div>
                          </div>
                        </div>
                      </td>
                      <td style={td}>{u.handle}</td>
                      <td style={td}>
                        <span style={{ padding: '4px 8px', borderRadius: 999, fontSize: 12, background: u.role === 'ADMIN' ? '#e7f8f2' : 'var(--bg)', color: u.role === 'ADMIN' ? 'var(--accent)' : 'var(--muted)', fontWeight: 600 }}>
                          {u.role || 'USER'}
                        </span>
                      </td>
                      <td style={td}>
                        <span style={{ color: u.online ? '#1a9a5c' : 'var(--muted)', fontWeight: 600 }}>
                          {u.online ? 'Online' : 'Offline'}
                        </span>
                      </td>
                      <td style={td}>{u.lastSeen ? new Date(u.lastSeen).toLocaleString() : '—'}</td>
                      <td style={td}>
                        {u.blocked ? (
                          <div>
                            <div style={{ color: '#d97706', fontSize: 12, fontWeight: 600, marginBottom: 6 }}>Blocked until {new Date(u.blockedUntil).toLocaleString()}</div>
                            <button onClick={() => unblockUser(u)} style={{ background:'#f59e0b', color:'#fff', border:0, borderRadius:8, padding:'8px 10px', cursor:'pointer', fontWeight:600 }}>Unblock</button>
                          </div>
                        ) : (
                          <button onClick={() => blockUser(u)} style={{ background:'#6b7280', color:'#fff', border:0, borderRadius:8, padding:'8px 10px', cursor:'pointer', fontWeight:600 }}>Temp block</button>
                        )}
                      </td>
                      <td style={td}>
                        <button onClick={() => deleteUser(u)} style={{ background:'#e53935', color:'#fff', border:0, borderRadius:8, padding:'8px 10px', cursor:'pointer', fontWeight:600 }}>
                          Delete
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

function StatCard({ label, value }) {
  return (
    <div style={{ background: 'var(--panel)', borderRadius: 14, padding: 18, boxShadow: '0 4px 24px #0001' }}>
      <div style={{ color: 'var(--muted)', fontSize: 13, marginBottom: 6 }}>{label}</div>
      <div style={{ fontSize: 30, fontWeight: 700, color: 'var(--accent)' }}>{value}</div>
    </div>
  );
}

const th = { padding: '12px 16px', fontWeight: 600 };
const td = { padding: '12px 16px', verticalAlign: 'middle' };

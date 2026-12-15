import { useState } from 'react';
import { api, setToken, setStoredUser } from '../api/client';

export default function AuthPage({ onAuth }) {
  const [mode, setMode] = useState('login');
  const [name, setName] = useState('');
  const [handle, setHandle] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const isRegister = mode === 'register';

  async function submit(e) {
    e.preventDefault();
    setError('');
    if (!handle.trim() || !password) return setError('Please fill in all fields.');
    if (isRegister && !name.trim()) return setError('Please enter your name.');
    if (isRegister && password.length < 4) return setError('Password needs at least 4 characters.');
    setLoading(true);
    try {
      const path = isRegister ? '/api/auth/register' : '/api/auth/login';
      const body = isRegister
        ? { name: name.trim(), handle: handle.trim(), password }
        : { handle: handle.trim(), password };
      const data = await api(path, { method: 'POST', body: JSON.stringify(body) });
      setToken(data.token);
      setStoredUser(data.user);
      onAuth(data.user);
    } catch (err) {
      setError(err.message || 'Something went wrong.');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div id="auth">
      <div className="card">
        <h1>NarsiConnect</h1>
        <p>{isRegister ? 'Create your account' : 'Log in to continue'}</p>
        <form onSubmit={submit}>
          {isRegister && (
            <>
              <label>Your name</label>
              <input value={name} onChange={e => setName(e.target.value)} autoComplete="name" />
            </>
          )}
          <label>Email or phone</label>
          <input value={handle} onChange={e => setHandle(e.target.value)} autoComplete="username" />
          <label>Password</label>
          <input type="password" value={password} onChange={e => setPassword(e.target.value)} autoComplete={isRegister ? 'new-password' : 'current-password'} />
          <div className="err">{error}</div>
          <button className="btn" type="submit" disabled={loading}>
            {loading ? 'Please wait…' : (isRegister ? 'Create account' : 'Log in')}
          </button>
        </form>
        <button className="link" type="button" onClick={() => { setMode(isRegister ? 'login' : 'register'); setError(''); }}>
          {isRegister ? 'Have an account? Log in' : 'New here? Create an account'}
        </button>
      </div>
    </div>
  );
}

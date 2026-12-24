import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { homeFor, useAuth } from '../auth';
import Icon from '../components/Icons';

// Demo accounts created by the backend seeder (APP_SEED_DEMO_DATA=true).
// Hidden by default in production; set VITE_SHOW_DEMO_LOGIN=true to display.
const SHOW_DEMO = import.meta.env.VITE_SHOW_DEMO_LOGIN === 'true';
const DEMO = [
  { username: 'admin', password: 'Admin@123', label: 'Admin', note: 'All bases' },
  { username: 'commander.alpha', password: 'Commander@123', label: 'Base Commander', note: 'Fort Alpha' },
  { username: 'logistics.alpha', password: 'Logistics@123', label: 'Logistics Officer', note: 'Fort Alpha' },
];

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function doLogin(u, p) {
    setBusy(true);
    setError('');
    try {
      const user = await login(u, p);
      navigate(homeFor(user), { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="login-page">
      <div className="login-panel">
        <div className="login-brand">
          <span className="brand-mark lg"><Icon name="shield" size={28} /></span>
          <h1>Military Asset Management</h1>
          <p className="muted">Track stock, movements, assignments and expenditure across every base.</p>
        </div>

        <form
          className="card login-card"
          onSubmit={(e) => {
            e.preventDefault();
            doLogin(username, password);
          }}
        >
          <h2>Sign in</h2>
          <label className="field">
            <span>Username</span>
            <input autoFocus autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)} required />
          </label>
          <label className="field">
            <span>Password</span>
            <input type="password" autoComplete="current-password" value={password}
              onChange={(e) => setPassword(e.target.value)} required />
          </label>
          {error && <div className="alert alert-error">{error}</div>}
          <button className="btn btn-primary btn-block" disabled={busy}>
            {busy ? <span className="spinner sm" /> : 'Sign in'}
          </button>

          {SHOW_DEMO && (
            <div className="demo">
              <div className="demo-title">Demo accounts</div>
              <div className="demo-grid">
                {DEMO.map((d) => (
                  <button type="button" key={d.username} className="demo-btn" disabled={busy}
                    onClick={() => doLogin(d.username, d.password)}>
                    <strong>{d.label}</strong>
                    <span>{d.note}</span>
                  </button>
                ))}
              </div>
            </div>
          )}
        </form>
      </div>
    </div>
  );
}

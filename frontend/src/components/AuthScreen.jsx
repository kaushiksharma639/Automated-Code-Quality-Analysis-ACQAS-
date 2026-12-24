import { useState } from 'react';
import { ShieldCheck, Sparkles, Lock, GitCompare } from 'lucide-react';
import { api, setStoredToken } from '../api';

export default function AuthScreen({ onAuthenticated }) {
  const [mode, setMode] = useState('login');
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [usernameOrEmail, setUsernameOrEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const data =
        mode === 'login'
          ? await api.login({ usernameOrEmail, password })
          : await api.register({ username, email, password });
      setStoredToken(data.token);
      onAuthenticated(data.user);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="auth-page">
      <section className="auth-hero">
        <div className="brand-pill">
          <ShieldCheck size={16} />
          ACQAS • Automated Code Quality Analysis
        </div>
        <h1>Inspect code health and fix issues in seconds.</h1>
        <p>
          Paste code or upload any source file. ACQAS auto-detects the language, scores code
          health from 0 to 100, and gives plain-language fixes mapped straight to the exact line.
        </p>

        <div className="feature-grid">
          <div className="feature-item">
            <strong>
              <Sparkles size={14} style={{ verticalAlign: 'middle', marginRight: 6 }} />
              Any Language AI + Heuristic
            </strong>
            <span>Python, Java, JS/TS, C/C++, Go, Rust, SQL, and more with zero setup.</span>
          </div>
          <div className="feature-item">
            <strong>
              <Lock size={14} style={{ verticalAlign: 'middle', marginRight: 6 }} />
              Private Saved History
            </strong>
            <span>Your account keeps every past scan private in MySQL so only you can reopen it.</span>
          </div>
          <div className="feature-item">
            <strong>Pass / Warning / Fail Health Bar</strong>
            <span>Clear 0–100 score with breakdowns across Bugs, Security, Design, and Style.</span>
          </div>
          <div className="feature-item">
            <strong>
              <GitCompare size={14} style={{ verticalAlign: 'middle', marginRight: 6 }} />
              Compare Runs
            </strong>
            <span>Diff previous scans against new runs to verify fixed issues and score gains.</span>
          </div>
        </div>
      </section>

      <section className="auth-card-wrap">
        <div className="auth-card">
          <div className="auth-tabs">
            <button
              type="button"
              className={`auth-tab ${mode === 'login' ? 'active' : ''}`}
              onClick={() => {
                setMode('login');
                setError('');
              }}
            >
              Sign In
            </button>
            <button
              type="button"
              className={`auth-tab ${mode === 'register' ? 'active' : ''}`}
              onClick={() => {
                setMode('register');
                setError('');
              }}
            >
              Create Account
            </button>
          </div>

          {error && <div className="error-banner">{error}</div>}

          <form onSubmit={handleSubmit}>
            {mode === 'register' ? (
              <>
                <div className="field">
                  <label htmlFor="reg-username">Username</label>
                  <input
                    id="reg-username"
                    type="text"
                    required
                    minLength={3}
                    placeholder="dev_kaush"
                    value={username}
                    onChange={(e) => setUsername(e.target.value)}
                  />
                </div>
                <div className="field">
                  <label htmlFor="reg-email">Email</label>
                  <input
                    id="reg-email"
                    type="email"
                    required
                    placeholder="you@example.com"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                  />
                </div>
              </>
            ) : (
              <div className="field">
                <label htmlFor="login-identifier">Username or Email</label>
                <input
                  id="login-identifier"
                  type="text"
                  required
                  placeholder="Enter username or email"
                  value={usernameOrEmail}
                  onChange={(e) => setUsernameOrEmail(e.target.value)}
                />
              </div>
            )}

            <div className="field">
              <label htmlFor="auth-password">Password</label>
              <input
                id="auth-password"
                type="password"
                required
                minLength={6}
                placeholder="At least 6 characters"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
            </div>

            <button className="btn btn-primary btn-full" type="submit" disabled={loading}>
              {loading
                ? 'Please wait...'
                : mode === 'login'
                  ? 'Sign In to Dashboard'
                  : 'Create Private Account'}
            </button>
          </form>
        </div>
      </section>
    </div>
  );
}

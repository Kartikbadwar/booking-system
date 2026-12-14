import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { errMsg } from '../api';
import { useAuth } from '../auth.jsx';
import Message from '../components/Message.jsx';

export default function Account() {
  const { logout } = useAuth();
  const navigate = useNavigate();
  const [me, setMe] = useState(null);
  const [form, setForm] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [msg, setMsg] = useState(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api.get('/api/v1/account/me').then((r) => setMe(r.data)).catch((e) => setMsg({ type: 'error', text: errMsg(e) }));
  }, []);

  const submit = async (e) => {
    e.preventDefault();
    if (form.newPassword !== form.confirm) {
      setMsg({ type: 'error', text: 'New password and confirmation do not match' });
      return;
    }
    setBusy(true);
    try {
      await api.post('/api/v1/account/change-password', {
        currentPassword: form.currentPassword,
        newPassword: form.newPassword,
      });
      await logout(); // password changed: sign in again with the new one
      navigate('/login');
    } catch (err) {
      setMsg({ type: 'error', text: errMsg(err) });
    } finally {
      setBusy(false);
    }
  };

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  return (
    <div>
      <div className="card">
        <h2>My account</h2>
        {me && (
          <p className="muted">
            {me.name} · {me.email} · {me.role === 'ADMIN' ? 'Administrator' : 'Customer'}
          </p>
        )}
      </div>
      <form className="card form" onSubmit={submit}>
        <h3>Change password</h3>
        <Message msg={msg} />
        <input type="password" placeholder="Current password" required value={form.currentPassword} onChange={set('currentPassword')} />
        <input type="password" placeholder="New password (min 8 characters)" required minLength={8} value={form.newPassword} onChange={set('newPassword')} />
        <input type="password" placeholder="Confirm new password" required minLength={8} value={form.confirm} onChange={set('confirm')} />
        <button className="btn" disabled={busy}>{busy ? 'Saving...' : 'Change password'}</button>
        <p className="muted">You will be signed out and need to log in again.</p>
      </form>
    </div>
  );
}

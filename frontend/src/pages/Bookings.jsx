import { useEffect, useState } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import api, { errMsg } from '../api';
import Message from '../components/Message.jsx';

function Countdown({ until }) {
  const [left, setLeft] = useState(() => new Date(until) - Date.now());
  useEffect(() => {
    const t = setInterval(() => setLeft(new Date(until) - Date.now()), 1000);
    return () => clearInterval(t);
  }, [until]);
  if (left <= 0) return <span className="error-text">Hold expired</span>;
  const m = Math.floor(left / 60000), s = Math.floor((left % 60000) / 1000);
  return <span className="muted">Pay within {m}:{String(s).padStart(2, '0')}</span>;
}

export default function Bookings() {
  const [data, setData] = useState(null);
  const [page, setPage] = useState(0);
  const [msg, setMsg] = useState(null);
  const [method, setMethod] = useState('UPI');
  const [fail, setFail] = useState(false);

  const load = () => api.get('/api/v1/bookings', { params: { page, size: 10 } })
    .then((r) => setData(r.data))
    .catch((e) => setMsg({ type: 'error', text: errMsg(e) }));
  useEffect(() => { load(); }, [page]);

  const pay = async (b) => {
    try {
      const r = await api.post(`/api/v1/bookings/${b.id}/pay`, { method, idempotencyKey: crypto.randomUUID(), simulateFailure: fail });
      setMsg(r.data.status === 'SUCCESS'
        ? { type: 'success', text: `Booking confirmed! Transaction ${r.data.transactionId}` }
        : { type: 'error', text: 'Payment failed. Your seats are still held, you can try again.' });
      load();
    } catch (e) { setMsg({ type: 'error', text: errMsg(e) }); load(); }
  };

  const cancel = async (b) => {
    try {
      await api.post(`/api/v1/bookings/${b.id}/cancel`);
      setMsg({ type: 'success', text: `Booking #${b.id} cancelled` });
      load();
    } catch (e) { setMsg({ type: 'error', text: errMsg(e) }); }
  };

  const upcoming = (b) => new Date(b.startTime) > new Date();

  return (
    <>
      <h2>My bookings</h2>
      <Message msg={msg} />
      <div className="card row">
        <label>Payment method
          <select value={method} onChange={(e) => setMethod(e.target.value)}>
            <option>UPI</option><option>CARD</option><option>NETBANKING</option>
          </select>
        </label>
        <label><input type="checkbox" checked={fail} onChange={(e) => setFail(e.target.checked)} /> Simulate a declined payment (demo)</label>
      </div>
      {data?.content.length === 0 && <p className="muted">No bookings yet.</p>}
      {data?.content.map((b) => (
        <div className="card" key={b.id}>
          <div className="row between">
            <strong>{b.movieTitle}</strong>
            <span className={`status ${b.status}`}>{b.status.replace('_', ' ')}</span>
          </div>
          <p className="muted">{b.theatreName}, {b.city} · {new Date(b.startTime).toLocaleString()}</p>
          <p>Seats: <strong>{b.seatLabels}</strong> · Total ₹{Number(b.totalAmount).toFixed(0)}</p>
          <div className="row">
            {b.status === 'PENDING_PAYMENT' && (
              <>
                <Countdown until={b.holdExpiresAt} />
                <button className="btn small" onClick={() => pay(b)}>Pay now</button>
                <button className="btn small danger" onClick={() => cancel(b)}>Cancel</button>
              </>
            )}
            {b.status === 'CONFIRMED' && upcoming(b) && (
              <button className="btn small danger" onClick={() => cancel(b)}>Cancel and refund</button>
            )}
            {b.status === 'CONFIRMED' && (
              <button className="btn small secondary" onClick={() => window.print()}>Print ticket</button>
            )}
          </div>
          {b.status === 'CONFIRMED' && (
            <div className="ticket">
              <span>Booking reference</span>
              <strong>CB-{String(b.id).padStart(6, '0')}</strong>
              <QRCodeSVG value={`CB-${String(b.id).padStart(6, '0')}`} size={84} />
              <span>Show this at the cinema entrance</span>
            </div>
          )}
        </div>
      ))}
      {data && data.totalPages > 1 && (
        <div className="pager">
          <button className="btn secondary small" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
          <span>Page {data.page + 1} of {data.totalPages}</span>
          <button className="btn secondary small" disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Next</button>
        </div>
      )}
    </>
  );
}

import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import api, { errMsg } from '../api';
import { useAuth } from '../auth.jsx';
import Message from '../components/Message.jsx';

const MAX_SEATS = 6;

export default function Seats() {
  const { id } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [show, setShow] = useState(null);
  const [seats, setSeats] = useState([]);
  const [selected, setSelected] = useState(new Set());
  const [msg, setMsg] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = () => Promise.all([api.get(`/api/v1/shows/${id}`), api.get(`/api/v1/shows/${id}/seats`)])
    .then(([s, st]) => {
      setShow(s.data);
      setSeats(st.data);
      // forget selected seats that somebody else took in the meantime
      const free = new Set(st.data.filter((x) => x.status === 'AVAILABLE').map((x) => x.id));
      setSelected((prev) => new Set([...prev].filter((sid) => free.has(sid))));
    })
    .catch((e) => setMsg({ type: 'error', text: errMsg(e) }));
  useEffect(() => {
    load();
    const t = setInterval(load, 10000); // live seat map: refresh every 10 seconds
    return () => clearInterval(t);
  }, [id]);

  const rows = useMemo(() => {
    const grouped = {};
    seats.forEach((s) => (grouped[s.rowLabel] ||= []).push(s));
    return Object.entries(grouped);
  }, [seats]);

  const toggle = (seat) => {
    if (seat.status !== 'AVAILABLE') return;
    const next = new Set(selected);
    if (next.has(seat.id)) next.delete(seat.id);
    else if (next.size >= MAX_SEATS) return setMsg({ type: 'error', text: `You can select at most ${MAX_SEATS} seats` });
    else next.add(seat.id);
    setMsg(null);
    setSelected(next);
  };

  const book = async () => {
    if (!user) return navigate('/login');
    setBusy(true);
    try {
      await api.post('/api/v1/bookings', { showId: Number(id), seatIds: [...selected] });
      navigate('/bookings');
    } catch (e) {
      setMsg({ type: 'error', text: errMsg(e) });
      setSelected(new Set());
      load(); // somebody may have taken a seat: show the fresh seat map
    } finally {
      setBusy(false);
    }
  };

  if (!show) return <Message msg={msg} />;
  const labels = seats.filter((s) => selected.has(s.id)).map((s) => s.label).join(', ');
  const total = Number(show.price) * selected.size;

  return (
    <div className="card">
      <h2>{show.movieTitle}</h2>
      <p className="muted">{show.theatreName}, {show.city} · {new Date(show.startTime).toLocaleString()} · ₹{Number(show.price).toFixed(0)} per seat</p>
      <Message msg={msg} />

      <div className="screen">SCREEN</div>
      <div className="seatmap">
        {rows.map(([row, list]) => (
          <div className="seat-row" key={row}>
            <span className="row-label">{row}</span>
            {list.map((s) => (
              <button key={s.id} type="button" title={s.label}
                      className={`seat ${selected.has(s.id) ? 'selected' : s.status.toLowerCase()}`}
                      disabled={s.status !== 'AVAILABLE'} onClick={() => toggle(s)}>
                {s.seatNumber}
              </button>
            ))}
          </div>
        ))}
      </div>

      <div className="legend">
        <span><i className="seat available" /> Available</span>
        <span><i className="seat selected" /> Selected</span>
        <span><i className="seat held" /> Held by someone</span>
        <span><i className="seat booked" /> Booked</span>
      </div>

      <div className="row between summary">
        <div>
          {selected.size === 0 ? <span className="muted">Select up to {MAX_SEATS} seats</span>
            : <><strong>{labels}</strong> <span className="muted">({selected.size} seat{selected.size > 1 ? 's' : ''})</span></>}
        </div>
        <button className="btn" disabled={selected.size === 0 || busy} onClick={book}>
          {busy ? 'Holding seats...' : `Book ${selected.size || ''} seat${selected.size === 1 ? '' : 's'} · ₹${total.toFixed(0)}`}
        </button>
      </div>
      <p className="muted">Your seats are held for 5 minutes while you pay.</p>
    </div>
  );
}

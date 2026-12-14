import { useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import api, { errMsg } from '../api';
import Message from '../components/Message.jsx';
import Poster from '../components/Poster.jsx';

export default function MovieDetail() {
  const { id } = useParams();
  const [movie, setMovie] = useState(null);
  const [shows, setShows] = useState([]);
  const [city, setCity] = useState('');
  const [msg, setMsg] = useState(null);

  useEffect(() => {
    api.get(`/api/v1/movies/${id}`).then((r) => setMovie(r.data)).catch((e) => setMsg({ type: 'error', text: errMsg(e) }));
    api.get('/api/v1/shows', { params: { movieId: id } }).then((r) => setShows(r.data)).catch(() => {});
  }, [id]);

  const cities = useMemo(() => [...new Set(shows.map((s) => s.city))], [shows]);
  const byDate = useMemo(() => {
    const groups = {};
    shows.filter((s) => !city || s.city === city).forEach((s) => {
      const day = new Date(s.startTime).toDateString();
      (groups[day] ||= []).push(s);
    });
    return groups;
  }, [shows, city]);

  if (!movie) return <Message msg={msg} />;

  return (
    <>
      <div className="card detail-row">
        <Poster movie={movie} large />
        <div>
          <h2>{movie.title}</h2>
          <p className="muted">{movie.genre} · {movie.language} · {movie.durationMinutes} min</p>
          <p>{movie.description || 'No description provided.'}</p>
        </div>
      </div>

      <div className="card">
        <div className="row between">
          <h2>Showtimes</h2>
          <select value={city} onChange={(e) => setCity(e.target.value)}>
            <option value="">All cities</option>
            {cities.map((c) => <option key={c}>{c}</option>)}
          </select>
        </div>
        {Object.keys(byDate).length === 0 && <p className="muted">No upcoming shows.</p>}
        {Object.entries(byDate).map(([day, list]) => (
          <div key={day}>
            <h4>{day}</h4>
            <div className="row">
              {list.map((s) => (
                <Link to={`/shows/${s.id}`} key={s.id} className={`showtime${s.seatsLeft === 0 ? ' soldout' : ''}`}>
                  <strong>{new Date(s.startTime).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</strong>
                  <span>{s.theatreName}, {s.city}</span>
                  <span>₹{Number(s.price).toFixed(0)} · {s.seatsLeft === 0 ? 'Sold out' : `${s.seatsLeft} seats left`}</span>
                </Link>
              ))}
            </div>
          </div>
        ))}
      </div>
    </>
  );
}

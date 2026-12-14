import { useEffect, useState } from 'react';
import api, { errMsg } from '../api';
import Message from '../components/Message.jsx';

const blankMovie = { title: '', description: '', durationMinutes: '', language: 'English', genre: 'Drama', posterUrl: '' };
const blankTheatre = { name: '', city: '', seatRows: 8, seatsPerRow: 10 };
const blankShow = { movieId: '', theatreId: '', startTime: '', price: '' };
const GENRES = ['Action', 'Comedy', 'Drama', 'Horror', 'Romance', 'Sci-Fi', 'Thriller'];

export default function Admin() {
  const [movies, setMovies] = useState([]);
  const [theatres, setTheatres] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [movie, setMovie] = useState(blankMovie);
  const [editingId, setEditingId] = useState(null);
  const [theatre, setTheatre] = useState(blankTheatre);
  const [show, setShow] = useState(blankShow);
  const [stats, setStats] = useState(null);
  const [shows, setShows] = useState([]);
  const [msg, setMsg] = useState(null);
  const ok = (text) => setMsg({ type: 'success', text });
  const fail = (e) => setMsg({ type: 'error', text: errMsg(e) });

  const loadMovies = () => api.get('/api/v1/movies', { params: { size: 50 } }).then((r) => setMovies(r.data.content));
  const loadTheatres = () => api.get('/api/v1/theatres').then((r) => setTheatres(r.data));
  const loadBookings = () => api.get('/api/v1/admin/bookings', { params: { size: 20 } }).then((r) => setBookings(r.data.content)).catch(fail);
  const loadStats = () => api.get('/api/v1/admin/stats').then((r) => setStats(r.data)).catch(fail);
  const loadShows = () => api.get('/api/v1/shows').then((r) => setShows(r.data)).catch(fail);
  useEffect(() => { loadMovies(); loadTheatres(); loadBookings(); loadStats(); loadShows(); }, []);

  const bind = (state, setState) => (k) => (e) => setState({ ...state, [k]: e.target.value });

  const saveMovie = async (e) => {
    e.preventDefault();
    const body = { ...movie, durationMinutes: Number(movie.durationMinutes) };
    try {
      if (editingId) {
        await api.put(`/api/v1/movies/${editingId}`, body);
        ok('Movie updated');
      } else {
        await api.post('/api/v1/movies', body);
        ok('Movie added');
      }
      setMovie(blankMovie); setEditingId(null); loadMovies();
    } catch (err) { fail(err); }
  };
  const editMovie = (x) => {
    setEditingId(x.id);
    setMovie({ title: x.title, description: x.description || '', durationMinutes: x.durationMinutes, language: x.language, genre: x.genre, posterUrl: x.posterUrl || '' });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };
  const cancelEdit = () => { setEditingId(null); setMovie(blankMovie); };
  const addTheatre = async (e) => {
    e.preventDefault();
    try { await api.post('/api/v1/theatres', { ...theatre, seatRows: Number(theatre.seatRows), seatsPerRow: Number(theatre.seatsPerRow) }); ok('Theatre added'); setTheatre(blankTheatre); loadTheatres(); } catch (err) { fail(err); }
  };
  const addShow = async (e) => {
    e.preventDefault();
    try {
      await api.post('/api/v1/shows', {
        movieId: Number(show.movieId), theatreId: Number(show.theatreId),
        startTime: new Date(show.startTime).toISOString(), price: Number(show.price),
      });
      ok('Show created, seats generated from the theatre layout'); setShow(blankShow); loadShows(); loadStats();
    } catch (err) { fail(err); }
  };
  const removeMovie = async (m) => {
    if (!window.confirm(`Remove "${m.title}"? Existing bookings are kept.`)) return;
    try { await api.delete(`/api/v1/movies/${m.id}`); ok('Movie removed'); loadMovies(); } catch (err) { fail(err); }
  };

  const m = bind(movie, setMovie), t = bind(theatre, setTheatre), s = bind(show, setShow);

  return (
    <>
      <h2>Admin</h2>
      <Message msg={msg} />
      {stats && (
        <div className="stats">
          <div className="card"><span className="muted">Revenue</span><strong>₹{Number(stats.revenue).toFixed(0)}</strong></div>
          <div className="card"><span className="muted">Tickets sold</span><strong>{stats.ticketsSold}</strong></div>
          <div className="card"><span className="muted">Paid bookings</span><strong>{stats.confirmedBookings}</strong></div>
          <div className="card"><span className="muted">Movies</span><strong>{stats.activeMovies}</strong></div>
          <div className="card"><span className="muted">Upcoming shows</span><strong>{stats.upcomingShows}</strong></div>
        </div>
      )}
      <div className="admin-grid">
        <form className="card form" onSubmit={saveMovie}>
          <h3>{editingId ? 'Edit movie' : 'Add movie'}</h3>
          <input placeholder="Title" required value={movie.title} onChange={m('title')} />
          <textarea placeholder="Description" value={movie.description} onChange={m('description')} />
          <input type="number" min="1" placeholder="Duration (minutes)" required value={movie.durationMinutes} onChange={m('durationMinutes')} />
          <input placeholder="Language" required value={movie.language} onChange={m('language')} />
          <select value={movie.genre} onChange={m('genre')}>{GENRES.map((g) => <option key={g}>{g}</option>)}</select>
          <input type="url" placeholder="Poster image link (https://...) - optional" value={movie.posterUrl} onChange={m('posterUrl')} />
          <div className="row">
            <button className="btn">{editingId ? 'Save changes' : 'Add movie'}</button>
            {editingId && <button type="button" className="btn secondary" onClick={cancelEdit}>Cancel</button>}
          </div>
        </form>

        <form className="card form" onSubmit={addTheatre}>
          <h3>Add theatre</h3>
          <input placeholder="Name" required value={theatre.name} onChange={t('name')} />
          <input placeholder="City" required value={theatre.city} onChange={t('city')} />
          <input type="number" min="1" max="26" placeholder="Rows (A, B, C...)" required value={theatre.seatRows} onChange={t('seatRows')} />
          <input type="number" min="1" max="30" placeholder="Seats per row" required value={theatre.seatsPerRow} onChange={t('seatsPerRow')} />
          <button className="btn">Add theatre</button>
        </form>

        <form className="card form" onSubmit={addShow}>
          <h3>Schedule a show</h3>
          <select required value={show.movieId} onChange={s('movieId')}>
            <option value="">Select movie</option>
            {movies.map((x) => <option key={x.id} value={x.id}>{x.title}</option>)}
          </select>
          <select required value={show.theatreId} onChange={s('theatreId')}>
            <option value="">Select theatre</option>
            {theatres.map((x) => <option key={x.id} value={x.id}>{x.name} ({x.city}, {x.seatRows * x.seatsPerRow} seats)</option>)}
          </select>
          <input type="datetime-local" required value={show.startTime} onChange={s('startTime')} />
          <input type="number" min="1" step="0.01" placeholder="Ticket price (₹)" required value={show.price} onChange={s('price')} />
          <button className="btn">Create show</button>
        </form>
      </div>

      <div className="card">
        <h3>Movies</h3>
        <table>
          <thead><tr><th>Title</th><th>Genre</th><th>Language</th><th /></tr></thead>
          <tbody>
            {movies.map((x) => (
              <tr key={x.id}><td>{x.title}</td><td>{x.genre}</td><td>{x.language}</td>
                <td className="row">
                  <button className="btn small secondary" onClick={() => editMovie(x)}>Edit</button>
                  <button className="btn small danger" onClick={() => removeMovie(x)}>Remove</button>
                </td></tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card">
        <h3>Upcoming shows</h3>
        <table>
          <thead><tr><th>Movie</th><th>Theatre</th><th>Time</th><th>Price</th><th>Seats left</th></tr></thead>
          <tbody>
            {shows.map((x) => (
              <tr key={x.id}><td>{x.movieTitle}</td><td>{x.theatreName}, {x.city}</td>
                <td>{new Date(x.startTime).toLocaleString()}</td><td>₹{Number(x.price).toFixed(0)}</td><td>{x.seatsLeft}</td></tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card">
        <h3>All bookings</h3>
        <table>
          <thead><tr><th>ID</th><th>Movie</th><th>Seats</th><th>Status</th><th>Total</th><th>Show time</th></tr></thead>
          <tbody>
            {bookings.map((b) => (
              <tr key={b.id}>
                <td>{b.id}</td><td>{b.movieTitle}</td><td>{b.seatLabels}</td>
                <td><span className={`status ${b.status}`}>{b.status.replace('_', ' ')}</span></td>
                <td>₹{Number(b.totalAmount).toFixed(0)}</td><td>{new Date(b.startTime).toLocaleString()}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

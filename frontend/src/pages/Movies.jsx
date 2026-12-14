import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errMsg } from '../api';
import Message from '../components/Message.jsx';
import Poster from '../components/Poster.jsx';

export default function Movies() {
  const [q, setQ] = useState('');
  const [applied, setApplied] = useState('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [msg, setMsg] = useState(null);

  useEffect(() => {
    setLoading(true);
    api.get('/api/v1/movies', { params: { q: applied || undefined, page, size: 12 } })
      .then((r) => setData(r.data))
      .catch((e) => setMsg({ type: 'error', text: errMsg(e) }))
      .finally(() => setLoading(false));
  }, [applied, page]);

  const search = (e) => { e.preventDefault(); setPage(0); setApplied(q); };

  return (
    <>
      <section className="hero">
        <h1>Now showing</h1>
        <p>Pick a movie, choose your seats and book in under a minute.</p>
      </section>

      <form className="card row" onSubmit={search}>
        <input style={{ flex: 1 }} placeholder="Search movies..." value={q} onChange={(e) => setQ(e.target.value)} />
        <button className="btn">Search</button>
      </form>

      <Message msg={msg} />
      {loading && <p className="muted">Loading...</p>}
      {!loading && data?.content.length === 0 && <p className="muted">No movies found.</p>}

      <div className="grid">
        {data?.content.map((m) => (
          <Link to={`/movies/${m.id}`} className="card movie" key={m.id}>
            <Poster movie={m} />
            <h3>{m.title}</h3>
            <p className="muted">{m.genre} · {m.language} · {m.durationMinutes} min</p>
            <span className="btn small">Book tickets</span>
          </Link>
        ))}
      </div>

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

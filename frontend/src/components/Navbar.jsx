import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth.jsx';

export default function Navbar() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  return (
    <nav className="navbar">
      <Link to="/" className="brand">🎬 CineBook</Link>
      <div className="nav-links">
        <Link to="/">Movies</Link>
        {user && <Link to="/bookings">My bookings</Link>}
        {user?.role === 'ADMIN' && <Link to="/admin">Admin</Link>}
        {user ? (
          <>
            <Link to="/account" className="muted">{user.email}</Link>
            <button className="btn small secondary" onClick={async () => { await logout(); navigate('/'); }}>Logout</button>
          </>
        ) : (
          <>
            <Link to="/login">Login</Link>
            <Link to="/register">Register</Link>
          </>
        )}
      </div>
    </nav>
  );
}

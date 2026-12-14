import { useState } from 'react';

const ICONS = { Thriller: '🕵️', Romance: '💞', 'Sci-Fi': '🚀', Drama: '🎭', Comedy: '😂', Horror: '👻', Action: '💥' };
const HUES = { Thriller: 215, Romance: 335, 'Sci-Fi': 265, Drama: 30, Comedy: 48, Horror: 0, Action: 15 };

/** Real poster image when the movie has a posterUrl, otherwise a colourful genre placeholder. */
export default function Poster({ movie, large }) {
  const [broken, setBroken] = useState(false);
  const cls = `poster${large ? ' large' : ''}`;
  if (movie.posterUrl && !broken) {
    return (
      <img className={`${cls} poster-img`} src={movie.posterUrl} alt={`${movie.title} poster`}
           loading="lazy" referrerPolicy="no-referrer" onError={() => setBroken(true)} />
    );
  }
  const hue = HUES[movie.genre] ?? 200;
  return (
    <div className={cls}
         style={{ background: `linear-gradient(145deg, hsl(${hue} 70% 35%), hsl(${(hue + 40) % 360} 70% 20%))` }}>
      <span>{ICONS[movie.genre] || '🎬'}</span>
    </div>
  );
}

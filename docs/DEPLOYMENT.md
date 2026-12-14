# Deploy it and get a live link

A live link in the README is worth more than extra features: recruiters click it.
Free tiers and prices change often, so check each provider's current plan before choosing.

## Option A: one cheap Linux server (VPS) with Docker, simplest and closest to production
1. Create a small Ubuntu server (1-2 GB RAM is enough: PostgreSQL + Java + nginx).
2. Install Docker, then:
   ```bash
   git clone https://github.com/YOUR-USERNAME/cinebook.git && cd cinebook
   cp .env.example .env && nano .env     # new passwords, new JWT_SECRET, CORS_ORIGINS=https://your-domain
   docker compose up -d --build
   ```
3. Change the frontend port in `docker-compose.yml` from `"3000:80"` to `"80:80"` and open ports 80 and 443 in the firewall.
4. HTTPS: point a domain at the server and put Caddy or Cloudflare in front (both give free HTTPS). Never run a login page over plain HTTP.
5. Remove `ports: ["8080:8080"]` from the backend service so only nginx is public.
6. Keep `SEED_DEMO_DATA=true` for a demo site (the demo shows are created relative to the first start, so restart with `docker compose down -v` before an important demo if the dates have passed, or add shows in the Admin page).

## Option B: managed services (no server to maintain)
| Piece | What to use | Notes |
|---|---|---|
| Backend | Any Docker host (Render, Railway, Fly.io, Google Cloud Run) | deploy `backend/Dockerfile`, set `SPRING_PROFILES_ACTIVE=prod` plus every variable from `.env.example` |
| PostgreSQL | the host's managed Postgres, or Neon / Supabase / Aiven | `DB_URL=jdbc:postgresql://HOST:5432/DBNAME` (add `?sslmode=require` if the provider needs SSL) |
| Frontend | Netlify / Vercel / Cloudflare Pages, or `frontend/Dockerfile` | build with env var `VITE_API_URL=https://your-backend-url`, and set the backend's `CORS_ORIGINS` to the frontend URL |

The first request after a free-tier sleep can take 30-60 seconds. Mention that in your README.

## Checklist before you share the link
- [ ] `ADMIN_PASSWORD`, `DB_PASSWORD` and `JWT_SECRET` are new, long and not in Git (`.env` is git-ignored)
- [ ] You can register, book, pay and cancel from your phone over HTTPS
- [ ] `/actuator/health` returns `{"status":"UP"}`
- [ ] Database backup: `docker compose exec postgres pg_dump -U booking booking > backup.sql` (schedule it, and test a restore once)
- [ ] The live link, GitHub link and 3-4 screenshots are in the README

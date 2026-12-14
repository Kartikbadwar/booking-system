#!/usr/bin/env python3
"""Measures the numbers for the README / resume of the booking system. Needs only Python 3 (no installs).

  python scripts/measure.py                 # concurrency test + seat lookup speed (about 1 minute)
  python scripts/measure.py --expiry        # also measure how fast an expired hold is released (about 6 minutes)

Start the app first (docker compose up --build) with SEED_DEMO_DATA=true so there is a show with free seats.
Write down the numbers you actually get. Do not round them up.
"""
import argparse, json, random, statistics, sys, time, urllib.request, urllib.error
from concurrent.futures import ThreadPoolExecutor

ap = argparse.ArgumentParser()
ap.add_argument("--base", default="http://localhost:8080")
ap.add_argument("--requests", type=int, default=1000)
ap.add_argument("--workers", type=int, default=100)
ap.add_argument("--seats", type=int, default=10, help="how many different seats the requests fight over")
ap.add_argument("--expiry", action="store_true")
ap.add_argument("--hold-minutes", type=float, default=5, help="app.booking.hold-minutes in application.yml")
args = ap.parse_args()


def call(method, path, token=None, body=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(args.base + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            raw = r.read()
            return r.status, (json.loads(raw) if raw else None)
    except urllib.error.HTTPError as e:
        raw = e.read()
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, None


def user(i, run):
    email = f"load-{run}-{i}@test.com"
    call("POST", "/api/v1/auth/register", body={"name": f"Load {i}", "email": email, "password": "Password@123"})
    status, body = call("POST", "/api/v1/auth/login", body={"email": email, "password": "Password@123"})
    if status != 200:
        sys.exit(f"login failed ({status}) - is the app running?")
    return body["accessToken"]


run = int(time.time())
print("Creating 20 test users ...")
tokens = [user(i, run) for i in range(20)]

status, shows = call("GET", "/api/v1/shows")
shows = shows if isinstance(shows, list) else (shows or {}).get("content", [])
if status != 200 or not shows:
    sys.exit("No upcoming shows found. Start the app with SEED_DEMO_DATA=true.")
show = shows[0]
print(f"Using show {show['id']}: {show.get('movieTitle')} at {show.get('theatreName')}")

# ---------- 1. seat lookup speed ----------
times = []
for _ in range(200):
    t = time.perf_counter()
    status, seats = call("GET", f"/api/v1/shows/{show['id']}/seats")
    times.append((time.perf_counter() - t) * 1000)
times.sort()
p95 = times[int(len(times) * 0.95) - 1]
print(f"\n[Seat lookup] {len(seats)} seats, 200 requests: median {statistics.median(times):.1f} ms, "
      f"p95 {p95:.1f} ms, max {times[-1]:.1f} ms   (target: under 100 ms)")

# ---------- 2. concurrent booking of the same seats ----------
free = [s["id"] for s in seats if s["status"] == "AVAILABLE"]
if len(free) < args.seats:
    sys.exit("Not enough free seats on this show. Restart with a fresh database.")
pool = free[: args.seats]
ok_per_seat = {sid: 0 for sid in pool}
codes = {}


def attempt(i):
    sid = random.choice(pool)
    token = tokens[i % len(tokens)]
    status, _ = call("POST", "/api/v1/bookings", token, {"showId": show["id"], "seatIds": [sid]})
    return sid, status


print(f"\n[Concurrency] {args.requests} requests, {args.workers} at a time, fighting for {len(pool)} seats ...")
start = time.time()
with ThreadPoolExecutor(max_workers=args.workers) as ex:
    for sid, status in ex.map(attempt, range(args.requests)):
        codes[status] = codes.get(status, 0) + 1
        if status == 201:
            ok_per_seat[sid] += 1
elapsed = time.time() - start
double = sum(max(0, n - 1) for n in ok_per_seat.values())
print(f"  finished in {elapsed:.1f}s ({args.requests / elapsed:.0f} requests/sec)")
print(f"  response codes: {codes}   (201 = seat held, 409 = seat already taken)")
print(f"  successful holds per seat: {list(ok_per_seat.values())}")
print(f"  DOUBLE BOOKINGS: {double}   (target: 0)")
if any(c not in (201, 409) for c in codes):
    print("  note: other codes appeared (for example 429/500); look at the backend logs before trusting the result")

# ---------- 3. expiry (optional, slow) ----------
if args.expiry:
    target = next((s["id"] for s in seats if s["status"] == "AVAILABLE" and s["id"] not in pool), None)
    if target is None:
        sys.exit("No spare seat for the expiry test.")
    status, _ = call("POST", "/api/v1/bookings", tokens[0], {"showId": show["id"], "seatIds": [target]})
    if status != 201:
        sys.exit(f"could not hold the test seat ({status})")
    t0 = time.time()
    print(f"\n[Expiry] seat {target} held. Waiting for the hold ({args.hold_minutes} min) to expire and be released ...")
    while time.time() - t0 < args.hold_minutes * 60 + 180:
        time.sleep(5)
        _, now = call("GET", f"/api/v1/shows/{show['id']}/seats")
        state = next(s["status"] for s in now if s["id"] == target)
        if state == "AVAILABLE":
            late = time.time() - t0 - args.hold_minutes * 60
            print(f"  seat was available again {late:.0f} s after its hold expired   (target: under 60 s)")
            break
    else:
        print("  seat was NOT released within 3 minutes after expiry - check BookingExpiryScheduler")

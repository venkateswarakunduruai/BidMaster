# BidLive – Real-Time Online Auction Platform

Production-ready full-stack real-time auction platform built with **Java 21 / Spring Boot 3.4**, **WebSocket + STOMP**, **PostgreSQL + Flyway**, **JWT + Spring Security**, **Razorpay**, and **React + Vite + Bootstrap 5**.

---

## Complete Folder Structure

```text
Bidding/
├── .env.example
├── .gitignore
├── render.yaml
├── README.md
├── backend/
│   ├── Dockerfile
│   ├── .dockerignore
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/
│       ├── main/
│       │   ├── java/com/bidlive/
│       │   │   ├── BidLiveApplication.java
│       │   │   ├── config/          # DatabaseUrlEnvironmentPostProcessor, SampleDataSeeder
│       │   │   ├── controller/      # Auth, Auction, Bidding, Favorite, Seller, Admin, Notification, Payment
│       │   │   ├── dto/             # Request/Response/WebSocket DTOs
│       │   │   ├── entity/          # User, Auction, Bid, Favorite, Notification, Payment
│       │   │   ├── exception/       # GlobalExceptionHandler & typed exceptions
│       │   │   ├── repository/      # Spring Data JPA repositories + Pessimistic locking
│       │   │   ├── scheduler/       # AuctionLifecycleScheduler (auto start/expire + winner)
│       │   │   ├── security/        # JwtService, SecurityConfig, RateLimiterService
│       │   │   ├── service/         # Auth, Auction, Bidding, Favorite, Admin, Notification, Payment
│       │   │   ├── validation/      # ImageUploadValidator (MIME + magic bytes)
│       │   │   └── websocket/       # WebSocketConfig, StompAuthChannelInterceptor, AuctionEventPublisher
│       │   └── resources/
│       │       ├── application.properties
│       │       ├── application-prod.properties
│       │       ├── META-INF/spring.factories
│       │       └── db/migration/V1__init_schema.sql
│       └── test/                    # JUnit 5 + Mockito + Integration tests
└── frontend/
    ├── package.json
    ├── vite.config.js
    ├── vercel.json
    ├── index.html
    └── src/
        ├── api/axiosClient.js
        ├── components/              # Navbar, AuctionCard, ProtectedRoute
        ├── context/AuthContext.jsx
        ├── pages/                   # All 15 application pages
        ├── services/websocket.js    # STOMP + SockJS auto-reconnecting client
        └── styles/app.css
```

---

## REST API & WebSocket Reference

### Authentication
- `POST /api/auth/register` — Register as `BUYER` or `SELLER`
- `POST /api/auth/login` — Authenticate and receive JWT
- `GET /api/auth/me` — Fetch current user profile
- `POST /api/auth/logout` — Logout endpoint

### Auctions & Products
- `GET /api/auctions` — Paginated search (`search`, `category`, `status`, `minPrice`, `maxPrice`, `featured`)
- `GET /api/auctions/live` | `/upcoming` | `/completed`
- `GET /api/auctions/{id}` — Auction details
- `POST /api/auctions` — Create auction (`SELLER` / `ADMIN`)
- `PUT /api/auctions/{id}` — Edit own auction (`SELLER` owner / `ADMIN`)
- `DELETE /api/auctions/{id}` — Delete or cancel listing (`SELLER` owner / `ADMIN`)
- `POST /api/auctions/upload-image` — Validated image upload (`JPG`, `PNG`, `WebP`, max 5 MB)

### Bidding, Favorites & Buyer
- `POST /api/auctions/{id}/bids` — Place bid (`Idempotency-Key` + `PESSIMISTIC_WRITE` DB lock)
- `GET /api/auctions/{id}/bids` — Bid history
- `GET /api/users/me/bids` — My bids
- `GET /api/users/me/won-auctions` — Won auctions
- `GET /api/favorites` | `POST /api/favorites/{auctionId}` | `DELETE /api/favorites/{auctionId}`

### Seller, Admin, Notifications & Payments
- `GET /api/seller/auctions` | `GET /api/seller/dashboard`
- `GET /api/admin/users` | `PATCH /api/admin/users/{id}/status` | `GET /api/admin/auctions` | `GET /api/admin/bids` | `GET /api/admin/statistics`
- `GET /api/notifications` | `PATCH /api/notifications/{id}/read`
- `POST /api/payments/orders` | `POST /api/payments/verify` | `POST /api/payments/webhook` | `GET /api/payments/my`

### WebSocket STOMP (`/ws`)
- Public topic: `/topic/auctions/{auctionId}` and `/topic/auctions`
- Private user queue: `/user/queue/notifications` (JWT verified on `CONNECT`)

---

## Full-Stack Docker Deployment (Frontend + Backend + PostgreSQL)

Run the entire application (PostgreSQL + Spring Boot + Nginx React Frontend) with one command:

```bash
docker compose up -d --build
```

- **Frontend:** http://localhost:3000 (Nginx proxies `/api/*` and `/ws` WebSockets to `backend:8080`)
- **Backend API:** http://localhost:8080
- **Health Check:** http://localhost:8080/actuator/health

---

## Local Installation & Running

1. **PostgreSQL Setup**:
   ```sql
   CREATE DATABASE bidlive;
   ```
2. **Backend**:
   ```powershell
   cd backend
   $env:DATABASE_URL="jdbc:postgresql://localhost:5432/bidlive"
   $env:DATABASE_USERNAME="postgres"
   $env:DATABASE_PASSWORD="your_postgres_password"
   $env:JWT_SECRET="replace-with-random-64-char-secret-key-at-least-32-bytes"
   $env:FRONTEND_URL="http://localhost:5173"
   $env:RAZORPAY_KEY_ID="rzp_test_xxxxxxxxxxxx"
   $env:RAZORPAY_KEY_SECRET="xxxxxxxxxxxxxxxxxxxxxxxx"
   .\mvnw.cmd spring-boot:run
   ```
   *(Optional dev sample data: set `$env:SEED_SAMPLE_DATA="true"` for local testing only; keep `false` in production.)*
3. **Frontend**:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
   Open `http://localhost:5173`.

---

## Testing Instructions

Run all backend unit + concurrency + integration tests:
```powershell
cd backend
.\mvnw.cmd clean test
```

---

## GitHub Upload Commands

```bash
git init
git add .
git commit -m "Initial commit: BidLive real-time online auction platform"
git branch -M main
git remote add origin https://github.com/<your-username>/bidlive.git
git push -u origin main
```

---

## Render Deployment (Backend + PostgreSQL)

1. Push this repository to GitHub.
2. In **Render Dashboard → New + → Blueprint**, connect your GitHub repo (`render.yaml` provisions `bidlive-db` PostgreSQL and `bidlive-backend` Docker service).
3. Configure environment variables on `bidlive-backend`:
   - `FRONTEND_URL`: your Vercel production URL (e.g. `https://bidlive.vercel.app`)
   - `BACKEND_URL`: your Render service URL (e.g. `https://bidlive-backend.onrender.com`)
   - `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`
4. Verify health at `https://<your-backend>.onrender.com/actuator/health`.

---

## Vercel Deployment (Frontend)

1. In **Vercel Dashboard → Add New Project**, import your GitHub repository.
2. Set **Root Directory** to `frontend`.
3. Framework Preset: **Vite**.
4. Add Environment Variable:
   - `VITE_API_BASE_URL` = `https://<your-backend>.onrender.com`
5. Deploy (`vercel.json` handles SPA client-side routing).

---

## Enabling Live Razorpay Payments

1. Complete Razorpay KYC and activate Live Mode in your Razorpay Dashboard.
2. Replace `RAZORPAY_KEY_ID` (`rzp_live_...`), `RAZORPAY_KEY_SECRET`, and `RAZORPAY_WEBHOOK_SECRET` in Render.
3. Configure the Razorpay webhook URL to `https://<your-backend>.onrender.com/api/payments/webhook` subscribed to `payment.captured` and `payment.failed`.

---

## Troubleshooting

- **WebSocket fails on Vercel → Render**: Ensure `FRONTEND_URL` in Render matches your exact Vercel HTTPS origin (`https://...vercel.app`) with no trailing slash, and `VITE_API_BASE_URL` uses `https://` in production.
- **Database connection fails on Render**: Confirm `DATABASE_URL` is linked from `bidlive-db` (Render `postgres://` URLs are converted automatically by `DatabaseUrlEnvironmentPostProcessor`).
- **403 / 401 on Razorpay order creation**: Verify the logged-in user is the auction's `winnerId`, the auction status is `COMPLETED`, and `RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET` are set.

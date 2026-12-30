# RUML Parfums — Backend API (`perfumes-back`)

Production-hardened e-commerce backend for **RUML Bespoke Parfums Amman**, built with **Spring Boot 3.2.5**, **Java 21**, **PostgreSQL 16**, and a modular hexagonal architecture.

Companion frontend repository: [`gimohc/perfumes-front`](https://github.com/gimohc/perfumes-front).

---

## Key Capabilities

- **Catalog & Customizations:** Perfumes, bottle variants/SKUs, scent families, fragrance notes, car fresheners (MOQ support), seasonal offers, and verified-buyer reviews.
- **Orders & Pricing Integrity:** Server-authoritative cart quotes (JOD/USD FX, tax, regional delivery fees, volume tiers, promo codes), transactional inventory reservation/restock, and strict order state machine (`PENDING_PAYMENT` → `AWAITING_CLIQ_VERIFICATION` / `PAID` → `PROCESSING` → `SHIPPED` → `DELIVERED` / `CANCELLED` / `REFUNDED`).
- **Payments:** Tap Payments (cards + Apple Pay) with constant-time HMAC webhook verification and Jordan CliQ instant transfer verification.
- **Auth & Security:** Stateless HS256 JWT stored in `HttpOnly` cookies, CSRF protection, `@PreAuthorize` RBAC (`USER`, `ADMIN`, `SALES_ADMIN`, `CONTENT_ADMIN`, `FULFILLMENT_ADMIN`), Bucket4j IP rate limiting, BOLA ownership enforcement, and automatic admin audit logging (`@AuditedAdminAction`).
- **Database Migrations:** Automatic Liquibase changelog execution on startup with Hibernate `ddl-auto: validate`.
- **Transactional Email:** Async SMTP delivery (order confirmations, shipping updates, password resets, admin contact replies, welcome promo codes).
- **Production Hardening:** Swagger/OpenAPI disabled automatically in `prod` (`application-prod.yml`); Actuator exposes only `/actuator/health` with `show-details: never`.

---

## Architecture Overview

```text
Internet (HTTPS :443)
        │
     [Caddy]  ── auto Let's Encrypt TLS + single-origin routing
    ├── /api/*, /actuator/health ──▶ [Spring Boot Backend :8080] ──▶ [PostgreSQL 16]
    └── /*                       ──▶ [Next.js Frontend :3000]         (internal only)
```

> **Why single-origin routing?** Routing `/api/*` and `/*` through the same domain lets `HttpOnly` JWT cookies work as first-party cookies for both browser API calls and Next.js `/admin` SSR route guards without cross-domain cookie headaches.

---

## Environment Variables

Copy `.env.example` to `.env` and fill in strong secrets. Generate a JWT secret with:

```bash
openssl rand -base64 48
```

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `DOMAIN` | Prod | `rumlparfum.jo` | Public domain served by Caddy (no `https://`). |
| `SPRING_PROFILES_ACTIVE` | Yes | `prod` | Use `prod` in production (disables Swagger/OpenAPI). |
| `POSTGRES_DB` | Compose | `ruml_db` | PostgreSQL database name. |
| `POSTGRES_USER` | Compose | `ruml_app` | PostgreSQL username. |
| `POSTGRES_PASSWORD` | Compose | — | PostgreSQL password. |
| `DB_URL` | Yes | `jdbc:postgresql://localhost:5432/ruml_db` | JDBC URL (`postgres:5432` inside Compose). |
| `DB_USER` | Yes | `postgres` | Database user for Spring Boot. |
| `DB_PASS` | Yes | — | Database password for Spring Boot. |
| `JWT_SECRET` | **Yes** | — | Min 32-byte secret. **MUST match `perfumes-front` `JWT_SECRET`**. |
| `JWT_EXPIRATION_MS` | No | `900000` | Access token TTL (15 min). |
| `JWT_REFRESH_EXPIRATION_MS` | No | `604800000` | Refresh token TTL (7 days). |
| `JWT_ISSUER` | No | `ruml-api` | JWT `iss` claim. |
| `COOKIE_SECURE` | Yes | `true` | Keep `true` in production HTTPS; set `false` only for local HTTP dev. |
| `CORS_ALLOWED_ORIGINS` | Yes | — | Comma-separated storefront origin(s), e.g. `https://rumlparfum.jo`. |
| `FRONTEND_BASE_URL` | Yes | `http://localhost:3000` | Used in verification/reset email links. |
| `ADMIN_BOOTSTRAP_EMAIL` | First boot | — | Creates initial admin account if missing. **Unset after first login.** |
| `ADMIN_BOOTSTRAP_PASSWORD` | First boot | — | Initial admin password. **Unset after first login.** |
| `TAP_SECRET_KEY` | Payments | — | Tap Payments secret key (`sk_live_...` / `sk_test_...`). |
| `TAP_WEBHOOK_SECRET` | Payments | — | Tap webhook HMAC signing secret. |
| `TAP_API_BASE_URL` | No | `https://api.tap.company/v2` | Tap API base URL. |
| `TAP_REDIRECT_URL` | Payments | — | e.g. `https://rumlparfum.jo/checkout`. |
| `TAP_POST_URL` | Payments | — | e.g. `https://rumlparfum.jo/api/payments/tap/webhook`. |
| `CLIQ_ALIAS` | No | `RUMLPARFUM` | Jordan CliQ instant transfer alias shown at checkout. |
| `SMTP_HOST` | Email | — | SMTP server host (e.g. `smtp.resend.com`). |
| `SMTP_PORT` | Email | `587` | SMTP port (`587` STARTTLS / `465` SSL / `1025` Mailpit). |
| `SMTP_USER` / `SMTP_PASS` | Email | — | SMTP credentials. |
| `SMTP_AUTH` / `SMTP_STARTTLS` | No | `true` | Set `false` for local Mailpit dev. |
| `MAIL_FROM` | No | `concierge@rumlparfum.jo` | Sender email (must be verified with SPF/DKIM). |
| `SMTP_HEALTH_ENABLED` | No | `false` | Optional Actuator mail health indicator. |
| `NEXT_PUBLIC_API_URL` | Build arg | `https://${DOMAIN}` | Inlined into Next.js bundle at **build time**. |
| `NEXT_PUBLIC_SITE_URL` | Build arg | `https://${DOMAIN}` | Canonical SEO URL for Next.js. |
| `NEXT_PUBLIC_TAP_PUBLIC_KEY` | Build arg | — | Tap Payments public key for client tokenization. |
| `FRONTEND_CONTEXT` | No | `../perfumes-front` | Path to sibling frontend repo when building via Compose. |

---

## Option A: Deploy Full Stack with Docker Compose + Caddy (Recommended)

Best for simplicity, lowest monthly cost, automatic HTTPS, and zero cross-domain cookie friction.

### 1. Clone Both Repos Side-by-Side on Your VPS

```bash
mkdir -p /opt/ruml && cd /opt/ruml
git clone https://github.com/gimohc/perfumes-back.git
git clone https://github.com/gimohc/perfumes-front.git
# Optional: check out the redesigned storefront
git -C perfumes-front checkout v1.1.0-redesign
```

### 2. Configure DNS & Firewall

- Point an `A` record for `yourdomain.com` (and optionally `www`) to your VPS public IP.
- Open only ports `22` (SSH), `80` (HTTP), and `443` (HTTPS) in your firewall (`ufw allow 22,80,443/tcp`). Do **not** expose `5432`, `8080`, or `3000`.

### 3. Create `.env` & Launch

```bash
cd /opt/ruml/perfumes-back
cp .env.example .env
nano .env   # Fill DOMAIN, POSTGRES_PASSWORD, DB_PASS, JWT_SECRET, ADMIN_BOOTSTRAP_*, TAP_*, SMTP_*

docker compose up -d --build
```

### 4. Verify & Lock Down First Boot

```bash
docker compose ps
curl -fsS https://yourdomain.com/actuator/health   # Expect: {"status":"UP"}
```

1. Sign in at `https://yourdomain.com/admin` with `ADMIN_BOOTSTRAP_EMAIL` / `ADMIN_BOOTSTRAP_PASSWORD`.
2. Immediately remove `ADMIN_BOOTSTRAP_EMAIL` and `ADMIN_BOOTSTRAP_PASSWORD` from `.env`, then restart backend:
   ```bash
   docker compose up -d backend
   ```
3. Configure Tap Payments webhook URL to `https://yourdomain.com/api/payments/tap/webhook`.

### Updating & Backups

```bash
# Deploy updates
git -C /opt/ruml/perfumes-back pull
git -C /opt/ruml/perfumes-front pull
cd /opt/ruml/perfumes-back && docker compose up -d --build

# Daily PostgreSQL backup (add to crontab)
docker compose exec -T postgres pg_dump -U ruml_app ruml_db | gzip > /var/backups/ruml-$(date +%F).sql.gz
```

---

## Option B: Managed PaaS Split

If you prefer managed hosting instead of a single VPS:

1. **PostgreSQL:** Provision managed Postgres (Neon / Supabase / DigitalOcean Managed DB / Railway Postgres).
2. **Backend:** Deploy `perfumes-back` using `Dockerfile` on **Railway**, **Render**, **Fly.io**, or **DigitalOcean App Platform** with `SPRING_PROFILES_ACTIVE=prod` and all env vars above.
3. **Frontend:** Deploy `perfumes-front` on **Vercel** or **Cloudflare** (see frontend README).
4. **Cookie Caution:** Keep API and storefront on the same registrable domain (e.g. `rumlparfum.jo` and `api.rumlparfum.jo`, or rewrite `/api/*` via frontend proxy) and ensure both services share the exact same `JWT_SECRET`, so `HttpOnly` auth cookies remain valid for `/admin` SSR guards.

---

## Recommended Production Services (Jordan & MENA)

| Category | Recommended Provider | Why It Fits |
| --- | --- | --- |
| **VPS (Docker Compose)** | [Hetzner Cloud](https://www.hetzner.com/cloud) (Frankfurt `fsn1`/`nbg1`) or [DigitalOcean](https://www.digitalocean.com/) | Low latency to Jordan, predictable ~€5–12/mo pricing, reliable NVMe for Postgres + Spring Boot + Next.js. |
| **Managed PaaS (No-Ops)** | [Railway](https://railway.app/) or [Render](https://render.com/) | Easy GitHub auto-deploys, managed Postgres, zero VPS patching. |
| **Managed PostgreSQL** | [Neon](https://neon.tech/), [Supabase](https://supabase.com/), or DigitalOcean Managed DB | Automated daily backups & point-in-time recovery (PITR). |
| **Transactional Email (SMTP)** | [Resend](https://resend.com/), [Postmark](https://postmarkapp.com/), [Amazon SES](https://aws.amazon.com/ses/) (`me-south-1` / `eu-central-1`), or [Brevo](https://www.brevo.com/) | High inbox deliverability for order confirmations & password resets (configure SPF, DKIM & DMARC DNS records). |
| **Payments** | [Tap Payments](https://www.tap.company/) + Jordan **CliQ** | Supports JOD/USD cards & Apple Pay with HMAC webhooks; built-in CliQ alias flow for instant local Jordan transfers. |
| **DNS / CDN / WAF** | [Cloudflare](https://www.cloudflare.com/) | Free DNS, DDoS protection, WAF rules, and Full (Strict) TLS in front of Caddy. |
| **Uptime Monitoring** | [Better Stack](https://betterstack.com/) or [UptimeRobot](https://uptimerobot.com/) | Poll `https://yourdomain.com/actuator/health` every 60s. |
| **Off-Site Backups** | [Cloudflare R2](https://www.cloudflare.com/developer-platform/r2/) or AWS S3 | Zero-egress off-site storage for daily encrypted `pg_dump` archives. |

---

## Local Development & Verification

```bash
# Start local Postgres + Mailpit (UI: http://localhost:8025, SMTP: localhost:1025)
docker compose --profile dev up -d postgres mailpit

# Run backend unit & integration tests (Java 21 + Maven 3.9 via Docker)
docker run --rm \
  -v "$PWD":/workspace -w /workspace \
  -v ruml-m2-cache:/root/.m2 \
  -v /var/run/docker.sock:/var/run/docker.sock \
  maven:3.9-eclipse-temurin-21 mvn clean verify -B
```

For quick local runs without TLS, set `SPRING_PROFILES_ACTIVE=dev`, `COOKIE_SECURE=false`, `SMTP_AUTH=false`, `SMTP_STARTTLS=false`, `SMTP_HOST=localhost`, `SMTP_PORT=1025`.

---

## Release Tags & Rollback

| Tag | Description |
| --- | --- |
| `v1.0.0` | Production-hardened backend release with README, Docker Compose & Caddy deployment guide. |
| `pre-audit-backup` | Pre-audit rollback checkpoint before security & compatibility fixes. |

```bash
git checkout v1.0.0
```

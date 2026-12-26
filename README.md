<img src="docs/assets/banner.svg" width="100%" alt="Brightforth Funding Service">

# <img src="docs/assets/icons/target.svg" width="28" height="28" alt="">&nbsp;Brightforth Funding Service

[![CI](https://github.com/peacemakerbill/brightforth-funding-service/actions/workflows/ci.yml/badge.svg)](https://github.com/peacemakerbill/brightforth-funding-service/actions/workflows/ci.yml) ![Java 21](https://img.shields.io/badge/Java-21-FF5A36?labelColor=101014) ![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-1F7A4D?labelColor=101014) ![MongoDB database](https://img.shields.io/badge/MongoDB-database-1F7A4D?labelColor=101014) ![Port 9104](https://img.shields.io/badge/Port-9104-4B4B57?labelColor=101014)

This service runs the lifecycle of a campaign, for a project or for clearing a debt. It decides what state a campaign is in and when money may move, then asks the wallet service to move it. It never changes a balance itself.

It needs the auth service (to check that the owner is verified) and the wallet service (for contributions, releases and refunds).

Java 21, Spring Boot 4.2, MongoDB. Runs on port `9104`.

## <img src="docs/assets/icons/bolt.svg" width="22" height="22" alt="">&nbsp;Contents

- [What it does](#what-it-does)
- [How it works](#how-it-works)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [API](#api)
- [The console and Postman](#the-console-and-postman)
- [Project layout](#project-layout)
- [Testing](#testing)
- [Deployment](#deployment)
- [Troubleshooting](#troubleshooting)

## <img src="docs/assets/icons/target.svg" width="22" height="22" alt="">&nbsp;What it does

<img src="docs/assets/flow.svg" width="100%" alt="How the Funding Service works">

- Two campaign types: `PROJECT` and `DEBT`
- Targets are the sum of the milestones, and cannot be overfunded even by simultaneous contributions
- Contributions are idempotent on the `Idempotency-Key` header
- Milestones unlock in order, each after evidence and staff review
- Debt campaigns release to a creditor account, never to the applicant
- Full refund while no milestone has been released

<img src="docs/assets/divider.svg" width="100%" alt="">

## <img src="docs/assets/icons/map.svg" width="22" height="22" alt="">&nbsp;How it works

A campaign goes through three stages: it is approved, it raises money, and then it earns that money back to its owner one milestone at a time. The funding service decides what is allowed. The wallet service moves the money.

### Creating and approving a campaign

<img src="docs/assets/seq-create.svg" width="100%" alt="Sequence: create a campaign and get it approved">

A campaign is either a `PROJECT` or a `DEBT`. It is made of milestones, and its target is simply the sum of them. To create one, the person must be a verified identity (`kycStatus VERIFIED`), and when the platform requires sponsors, a `SPONSOR` or an approved sponsor application as well.

### Contributing

<img src="docs/assets/seq-contribute.svg" width="100%" alt="Sequence: a contribution with an idempotency key and a reservation">

Three things make this safe to retry:

1. The `Idempotency-Key` header is part of the contribution id (`userId:key`), so sending the same request twice finds the same contribution and never charges twice.
2. Room under the target is reserved with one atomic update before any money moves, so two people cannot push a campaign past its target.
3. A reconciliation job keeps retrying contributions that are still `PENDING`, waiting 30 seconds after the first failure and doubling up to an hour. A wallet answer of `410` abandons the contribution, and `422` makes the service ask the wallet to settle it.

The smallest contribution is 100 cents.

### Evidence and release

<img src="docs/assets/seq-release.svg" width="100%" alt="Sequence: submit evidence and release a milestone">

Money is released by milestone, and only after staff have seen the evidence. Staff cannot review a campaign they created. A `DEBT` campaign pays the creditor (`creditor:<campaign id>`) and a `PROJECT` pays the owner (`user:<owner id>`).

### Refunds

Staff can refund a campaign while no milestone is `RELEASING` or `RELEASED`. Each `DONE` contribution is returned to its supporter through the wallet ledger, and the campaign goes `REFUNDING` and then `REFUNDED`.

### Drafts and documents

A campaign can be saved as a `DRAFT` while it is being written. A draft is private to its owner, staff cannot see it, it never appears in the browse list, and it is not checked until it is submitted. Up to ten drafts per person. Submitting checks the whole campaign, asks the auth service whether the owner's identity is verified, and moves it to `UNDER_REVIEW`.

Owners can attach documents that help staff and supporters trust the campaign: a business registration, a certificate, a quote, a lease, a letter from a creditor. Files are kept in GridFS, only the owner and staff can open them, and every link expires after five minutes. Staff verify a document or refuse it with a reason. Supporters never get the file. They see only that a document of that kind was verified, and only when the owner chose to show it.

### The states

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> UNDER_REVIEW : submitted
    [*] --> UNDER_REVIEW : created directly
    UNDER_REVIEW --> LIVE : approved
    UNDER_REVIEW --> REJECTED : rejected
    LIVE --> FUNDED : raised equals the target
    FUNDED --> COMPLETED : every milestone released
    LIVE --> REFUNDING : refund
    FUNDED --> REFUNDING : refund
    REFUNDING --> REFUNDED : every contribution returned
```

```mermaid
stateDiagram-v2
    [*] --> LOCKED
    LOCKED --> IN_REVIEW : evidence submitted
    IN_REVIEW --> RELEASING : staff release
    RELEASING --> RELEASED : the wallet paid out
```

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> DONE : the wallet moved the money
    PENDING --> FAILED : abandoned
    DONE --> REFUNDED : campaign refunded
```

Anyone can browse campaigns that are `LIVE`, `FUNDED` or `COMPLETED`, 20 to a page.

### What is stored

| Collection | Holds |
|---|---|
| `campaigns` | Type, status, milestones and their states, `raised`, the `reservations` that hold room under the target |
| `contributions` | Amount, status, attempts, the last error and when to try again (`nextCheckAt`) |

## <img src="docs/assets/icons/rocket.svg" width="22" height="22" alt="">&nbsp;Getting started

To run the whole platform at once, start with the [root repository](https://github.com/peacemakerbill/brightforth). The steps below run this service by itself.

### 1. Install the requirements

- JDK 21 (`java -version` should say 21)
- MongoDB 7 or 8, as a replica set
- Git

Maven is not needed. The wrapper (`./mvnw`) downloads it.

### 2. Start MongoDB

Brightforth needs MongoDB running as a replica set (a single node is fine). If you do not have one, Docker is the quickest way:

```bash
docker run -d --name brightforth-mongo -p 27017:27017 -v brightforth-mongo:/data/db mongo:8 --replSet rs0
sleep 5
docker exec brightforth-mongo mongosh --quiet --eval 'rs.initiate()'
```

If you already run `mongod` yourself, add `replication: { replSetName: rs0 }` to `/etc/mongod.conf`, restart it and run `mongosh --eval 'rs.initiate()'` once.

### 3. Create the keys

```bash
git clone https://github.com/peacemakerbill/brightforth-funding-service.git
cd brightforth-funding-service
cp .env.example .env
```

Copy `JWT_PUBLIC_KEY` and `INTERNAL_API_KEY` from the auth service's `.env`. They must be identical. If you have not created them yet, the commands are in the [auth service setup](https://github.com/peacemakerbill/brightforth-auth-service#3-create-the-keys).

### 4. Point it at your database

In `.env`, set `JWT_PUBLIC_KEY` and `INTERNAL_API_KEY` as above. `MONGODB_URI` already points at the MongoDB from step 2:

```
MONGODB_URI=mongodb://localhost:27017/brightforth_funding?replicaSet=rs0&directConnection=true
```

Start the auth and wallet services first. Both must share this service's `INTERNAL_API_KEY`.

### 5. Run it

```bash
./mvnw spring-boot:run
```

On Windows use `mvnw.cmd spring-boot:run`. Check that it is up:

```bash
curl http://localhost:9104/health
```

Then open **http://localhost:9104/console** to try the API from the browser. The same page is also served on its own at **http://localhost:9204** by `./dev.sh start` (Python's `http.server` on the console folder).

## <img src="docs/assets/icons/sliders.svg" width="22" height="22" alt="">&nbsp;Configuration

Settings are read from environment variables, or from `.env` in the project root. `.env` is git-ignored.

| Variable | Required | Default | Description |
|---|---|---|---|
| `MONGODB_URI` | yes | `mongodb://localhost:27017/brightforth_funding?replicaSet=rs0&directConnection=true` | MongoDB connection string. Must be a replica set |
| `JWT_PUBLIC_KEY` | yes |  | RSA public key that verifies tokens. Base64 DER. Same value in all six services |
| `INTERNAL_API_KEY` | yes |  | Key for service-to-service calls. At least 32 characters. Same value in all six services |
| `SERVER_PORT` | no | `9104` | HTTP port |
| `ALLOWED_ORIGINS` | production | `http://localhost:*,http://127.0.0.1:*` | Origins allowed by CORS, comma separated |
| `CAMPAIGNS_REQUIRE_SPONSOR` | no | `false` | Any verified person can start a campaign. Set it to `true` and only approved sponsors can. The approval is checked with the auth service on every attempt |
| `RECONCILE_AFTER_SECONDS` | no | `300` | How long a contribution may stay `PENDING` before funding asks the wallet whether it happened |
| `RECONCILE_EVERY_SECONDS` | no | `60` | How often the reconciliation job runs |
| `CONSOLE_ENABLED` | no | `true` | Serves the test console at `/console`. **Set to `false` in production** |
| `AUTH_SERVICE_URL` | yes | `http://localhost:9101` | Base URL of the auth service |
| `WALLET_SERVICE_URL` | yes | `http://localhost:9105` | Base URL of the wallet service |

## <img src="docs/assets/icons/route.svg" width="22" height="22" alt="">&nbsp;API

All `/api/v1` endpoints expect `Authorization: Bearer <access token>` unless they are part of signing in. `/internal` endpoints are for other Brightforth services and must not be exposed to the internet.

The endpoints you will use most:

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/v1/campaigns` | Create a campaign and send it for review at once |
| `POST` | `/api/v1/campaigns/drafts` | Save a campaign as a draft. Needs only a sign-in and is private to its owner |
| `PUT` | `/api/v1/campaigns/{id}/draft` | Save changes to a draft |
| `POST` | `/api/v1/campaigns/{id}/submit` | Check a draft in full and send it for review. Needs a verified identity |
| `DELETE` | `/api/v1/campaigns/{id}` | Delete a draft and its documents |
| `POST` | `/api/v1/campaigns/{id}/documents?title=&kind=&shared=` | Attach a PDF, JPG or PNG (up to 8 MB, ten per campaign) as the raw request body |
| `GET` | `/api/v1/campaigns/{id}/documents` | List the documents and where each stands (owner and staff) |
| `GET` | `/api/v1/campaigns/{id}/documents/{docId}/link` | A link that opens the file for five minutes (owner and staff) |
| `PUT` | `/api/v1/campaigns/{id}/documents/{docId}/shared` | Choose whether supporters see that a verified document exists |
| `DELETE` | `/api/v1/campaigns/{id}/documents/{docId}` | Remove a document. A verified one stays once the campaign is submitted |
| `POST` | `/api/v1/admin/campaigns/{id}/documents/{docId}/review` | Verify a document, or refuse it with a reason (compliance and admin) |
| `GET` | `/api/v1/campaigns` | Browse live campaigns |
| `POST` | `/api/v1/campaigns/{id}/contributions` | Contribute. Requires `Idempotency-Key` |
| `POST` | `/api/v1/campaigns/{id}/milestones/{index}/evidence` | Submit evidence for a milestone |
| `POST` | `/api/v1/admin/campaigns/{id}/decision` | Approve or reject (staff) |
| `POST` | `/api/v1/admin/campaigns/{id}/milestones/{index}/release` | Release a milestone (staff) |

All 26 routes are in [docs/api.md](docs/api.md), with who may call each one and the fields of its request body. Each can also be tried from the **All endpoints** tab of the [console](#the-console-and-postman), and a Postman collection with a request for every route is in [`postman/`](postman/).

## <img src="docs/assets/icons/monitor.svg" width="22" height="22" alt="">&nbsp;The console and Postman

There are two ways to try this service without the app.

### The console

The console is a small web page that talks to the service the way the app does. `./dev.sh start` serves it on its own at **http://localhost:9204**, and the service serves the same files at **http://localhost:9104/console** unless `CONSOLE_ENABLED=false`. It is for development only. Do not publish it.

**Signing in and signing up.** Every step is its own page with its own address, the same steps as the app: sign in (`#/signin`), create account in two steps (`#/signup`, then `#/signup/details`), check your email (`#/sent`), forgot password (`#/forgot`), set a new password with the 6 digit code (`#/reset`), resend the activation link (`#/resend`) and the second step for accounts that use an authenticator app, an OTP or a prompt (`#/verify`). The sign in page also offers a passkey. Google, GitHub and Facebook appear under sign in and under create account with their own logos, which follow the light or dark look. A provider works when its client ID and secret are in the auth service `.env` and the administrator has switched it on. Until then pressing it explains what is missing. Signing in with a provider for the first time creates the account, so it is also the way to sign up. If the auth service on port 9101 is not running, the page says so.

**Appearance.** The palette button in the top bar opens the same choices as the app: light, dark or the device setting, four styles (Gallery, Ledger, Stream and Network, each with a light and a dark version), eight fonts and four text sizes. The change applies at once and is remembered by the browser for that console's address, so each console on its own port keeps its own choice. Fonts are loaded from Google Fonts when chosen; without a connection a system font is used.

**Tabs.** Browse, Start a campaign, My campaigns and Backed by me. People with the right roles also see the review queues (Under review, Live, Funded and milestones, Refunding).

**All endpoints.** The last tab, under the Developer heading, lists every route of this service (26 in all), grouped by area and searchable. Each route shows who may call it, then a form with its path values, query parameters, a sample JSON body or a file picker, and a Send button. The answer appears under the form and in the traffic panel on the right. Deleting and money-moving routes ask first. Routes that need the internal API key have a field for it. Nothing is saved in the page; the list is generated from the controllers when the console is built.

### Postman

[`postman/Brightforth-Funding.postman_collection.json`](postman/Brightforth-Funding.postman_collection.json) holds a request for every route of the service, in folders that follow the paths. Import it, then:

1. Open the collection variables. Set `email` and `password` to an account that exists. `baseUrl` is `http://localhost:9104` and `authUrl` is `http://localhost:9101`.
2. Run **Login (run this first)**. Its test script stores `token` and `userId` for the other requests.
3. Call anything. A request's description says who may call it. Admin requests need an account with that role.

Path values such as `{{postId}}` are collection variables too: fill them in from earlier answers. Keep `internalApiKey` in your own copy of the collection and never commit it.

## <img src="docs/assets/icons/folder.svg" width="22" height="22" alt="">&nbsp;Project layout

```text
src/main/java/com/brightforth/funding/
├── controllers/     HTTP endpoints
├── services/        business logic
├── models/          MongoDB documents, with enums in models/enums/
├── repositories/    database access
├── dto/             request and response types
├── clients/         calls to other services
├── config/          Spring configuration
├── security/        token checks and access rules
├── exceptions/      error types and handlers
├── events/          application events
└── utils/           stateless helpers
```

A package appears only when the service has something to put in it.

- A campaign starts as a private `DRAFT` or goes straight to `UNDER_REVIEW`, then moves through `LIVE`, `FUNDED` and `COMPLETED`, or ends as `REJECTED` or `REFUNDED`.
- Staff cannot approve or release their own campaigns.

## <img src="docs/assets/icons/flask.svg" width="22" height="22" alt="">&nbsp;Testing

```bash
./mvnw verify
```

This is the same command CI runs on every push and pull request.

The integration tests start the real service against MongoDB, with a stand-in for the auth service, and are skipped unless you give them a throwaway database. The database must be a replica set:

```bash
BRIGHTFORTH_TEST_MONGODB_URI="mongodb://localhost:27017/brightforth_test?replicaSet=rs0&directConnection=true" ./mvnw verify
```

The tests use a database of their own, named after the one you give with `_funding` added. CI starts a MongoDB replica set and sets the variable, so these tests run on every push.

They cover who may start a campaign (a verified identity, and an approved sponsor when `CAMPAIGNS_REQUIRE_SPONSOR` is on), and that each person sees only their own campaigns.

## <img src="docs/assets/icons/cloud.svg" width="22" height="22" alt="">&nbsp;Deployment

### Docker

```bash
docker build -t brightforth-funding-service .
cp deploy/env/production.env.example production.env   # fill this in, do not commit it
docker run -d --name brightforth-funding-service --restart unless-stopped \
  --env-file production.env -p 127.0.0.1:9104:9104 brightforth-funding-service
```

The port is bound to `127.0.0.1` on purpose. Put a reverse proxy with TLS in front of it. The [root repository](https://github.com/peacemakerbill/brightforth#deploying-to-a-server) has a complete walkthrough for running all services on one server.

### Hosting platforms

Starting configurations are included. They have not all been exercised against the live platforms, so read them before you rely on them.

| Platform | File | Command or step |
|---|---|---|
| Render | [`deploy/render.yaml`](deploy/render.yaml) | New Blueprint, with blueprint path `deploy/render.yaml` |
| Fly.io | [`deploy/fly.toml`](deploy/fly.toml) | `fly deploy -c deploy/fly.toml` |
| Railway | [`deploy/railway.json`](deploy/railway.json) | Set the config file path to `deploy/railway.json` |
| Coolify or a VPS | [`deploy/docker-compose.coolify.yml`](deploy/docker-compose.coolify.yml) | Fill in `deploy/env/production.env`, then `docker compose -f deploy/docker-compose.coolify.yml up -d --build` |

### Before going live

- [ ] New keys and secrets, none reused from development
- [ ] `ALLOWED_ORIGINS` set to your real frontend address
- [ ] `CONSOLE_ENABLED=false`
- [ ] `/internal/**` blocked at the proxy
- [ ] MongoDB has authentication enabled and is backed up

## <img src="docs/assets/icons/bug.svg" width="22" height="22" alt="">&nbsp;Troubleshooting

| Problem | What to check |
|---|---|
| `409` on a contribution | The campaign is not live, the amount is more than it still needs, or the `Idempotency-Key` was already used for a different amount |
| `401` on every request | The token has expired, or `JWT_PUBLIC_KEY` does not match the key pair the auth service signs with |
| CORS error in the browser | Add the frontend origin to `ALLOWED_ORIGINS` and restart |
| Port 9104 already in use | Find the process with `lsof -i :9104`, or set `SERVER_PORT` |

## <img src="docs/assets/icons/link.svg" width="22" height="22" alt="">&nbsp;Other repositories

| Repository | Contents |
|---|---|
| [brightforth](https://github.com/peacemakerbill/brightforth) | Start here: architecture, local setup, production deployment |
| [brightforth-auth-service](https://github.com/peacemakerbill/brightforth-auth-service) | Accounts, sign-in, 2FA, passkeys, KYC, roles |
| [brightforth-social-service](https://github.com/peacemakerbill/brightforth-social-service) | Profiles, feed, follows, reviews, reports |
| [brightforth-messenger-service](https://github.com/peacemakerbill/brightforth-messenger-service) | Chats, groups, statuses, files, voice and video calls |
| **brightforth-funding-service** (this repository) | Campaigns, contributions, milestone releases, refunds |
| [brightforth-wallet-service](https://github.com/peacemakerbill/brightforth-wallet-service) | Double-entry ledger, M-Pesa deposits, withdrawals |
| [brightforth-ai-service](https://github.com/peacemakerbill/brightforth-ai-service) | Campaign coach, translation, scam screening |
| [brightforth-flutter-frontend](https://github.com/peacemakerbill/brightforth-flutter-frontend) | The app, for web, Android, iOS and desktop |

---

Built in Nairobi by [Bill Graham Peacemaker](https://github.com/peacemakerbill).

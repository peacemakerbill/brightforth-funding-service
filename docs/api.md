# Funding Service: all routes

26 routes, read from the controllers of this service. The same list is in the Postman collection in [`postman/`](../postman/) and, with a request form for each route, in the **All endpoints** tab of the console at `http://localhost:9104/console`.

How to read the tables:

- **Access** says who may call the route. *Public* needs no sign-in. *Signed in* needs a bearer token from the auth service. A role name (for example `ADMIN` or `MODERATOR`) needs a token that carries it. *Internal* is for other Brightforth services and needs the `X-Internal-Api-Key` header.
- **Body** lists the top-level fields of a JSON request. Routes that take a file use `multipart/form-data` and say so.
- A path part in braces, such as `{userId}`, is replaced by an id. A query parameter shows its default in brackets, and optional ones say so.

## Contents

- [Admin campaigns](#admin-campaigns) (5)
- [Admin contributions](#admin-contributions) (2)
- [Campaign files](#campaign-files) (1)
- [Campaigns](#campaigns) (16)
- [Health](#health) (1)
- [Privacy](#privacy) (1)

## Admin campaigns

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/admin/campaigns` | COMPLIANCE, FINANCE or ADMIN | Queue. Query `status` [UNDER_REVIEW] (optional). |  |
| `POST` | `/api/v1/admin/campaigns/{id}/decision` | COMPLIANCE or ADMIN | Decide. | `approve` |
| `POST` | `/api/v1/admin/campaigns/{id}/documents/{docId}/review` | COMPLIANCE or ADMIN | Review. | `verify`, `note` |
| `POST` | `/api/v1/admin/campaigns/{id}/milestones/{index}/release` | FINANCE or ADMIN | Release. |  |
| `POST` | `/api/v1/admin/campaigns/{id}/refund` | FINANCE or ADMIN | Cancels a campaign that has released nothing and returns every contribution. |  |

## Admin contributions

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `POST` | `/api/v1/admin/contributions/resolve` | FINANCE or ADMIN | Asks the wallet now, without waiting for the job. | `id` |
| `GET` | `/api/v1/admin/contributions/stuck` | FINANCE or ADMIN | Stuck. |  |

## Campaign files

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/campaign-files/{docId}` | public | Open. Query `exp`. Query `sig`. |  |

## Campaigns

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/campaigns` | signed in | The public list. Query `page` [0] (optional). Query `q` (optional). Query `type` (optional). Query `country` (optional). Query `category` (optional). Query `status` (optional). Query `sort` [newest] (optional). |  |
| `POST` | `/api/v1/campaigns` | signed in | Create. | `type`, `title`, `story`, `country`, `creditor`, `milestones`, `media`, `category`, `deadline` |
| `GET` | `/api/v1/campaigns/backed` | signed in | What the signed-in person has put into campaigns, newest first, with where each campaign stands now. |  |
| `POST` | `/api/v1/campaigns/drafts` | signed in | Create. | `type`, `title`, `story`, `country`, `creditor`, `milestones`, `media`, `category`, `days` |
| `GET` | `/api/v1/campaigns/mine` | signed in | Everything the signed-in person has started, drafts included, the one touched most recently first. |  |
| `DELETE` | `/api/v1/campaigns/{id}` | signed in | Delete. |  |
| `GET` | `/api/v1/campaigns/{id}` | signed in | One campaign, with who started it, its sponsors and how long is left. |  |
| `POST` | `/api/v1/campaigns/{id}/contributions` | signed in | Contribute. | `amount`, `anonymous` |
| `GET` | `/api/v1/campaigns/{id}/documents` | signed in | The owner sees every document and where it stands. |  |
| `POST` | `/api/v1/campaigns/{id}/documents` | signed in | Upload. Query `title`. Query `kind` [OTHER] (optional). Query `shared` [false] (optional). |  |
| `DELETE` | `/api/v1/campaigns/{id}/documents/{docId}` | signed in | Remove. |  |
| `GET` | `/api/v1/campaigns/{id}/documents/{docId}/link` | signed in | A link that opens the file for five minutes. |  |
| `PUT` | `/api/v1/campaigns/{id}/documents/{docId}/shared` | signed in | Share. | `shared` |
| `PUT` | `/api/v1/campaigns/{id}/draft` | signed in | Save. | `type`, `title`, `story`, `country`, `creditor`, `milestones`, `media`, `category`, `days` |
| `POST` | `/api/v1/campaigns/{id}/milestones/{index}/evidence` | signed in | Evidence. | `evidence` |
| `POST` | `/api/v1/campaigns/{id}/submit` | signed in | Checks the draft in full, then sends it for review. |  |

## Health

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/health` | public | Health. |  |

## Privacy

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/privacy/export` | signed in | Export. |  |

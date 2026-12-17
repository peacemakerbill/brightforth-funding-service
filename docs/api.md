# Funding Service: all routes

Generated from the controllers. Request and response bodies are in the Postman collection and the source.

## CampaignController

| Method | Path |
|---|---|
| `POST` | `/api/v1/campaigns` |
| `GET` | `/api/v1/campaigns` |
| `GET` | `/api/v1/campaigns/mine` |
| `POST` | `/api/v1/campaigns/{id}/contributions` |
| `POST` | `/api/v1/campaigns/{id}/milestones/{index}/evidence` |
| `GET` | `/api/v1/admin/campaigns` |
| `POST` | `/api/v1/admin/campaigns/{id}/decision` |
| `POST` | `/api/v1/admin/campaigns/{id}/milestones/{index}/release` |
| `POST` | `/api/v1/admin/campaigns/{id}/refund` |
| `GET` | `/api/v1/admin/contributions/stuck` |
| `POST` | `/api/v1/admin/contributions/resolve` |

## ConsoleController

| Method | Path |
|---|---|
| `GET` | `/console` |
| `GET` | `/console/` |
| `GET` | `/console/{name}` |

## DataExportController

| Method | Path |
|---|---|
| `GET` | `/api/v1/privacy/export` |

## WebConfig

| Method | Path |
|---|---|
| `GET` | `/health` |

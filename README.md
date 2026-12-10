# Warehouse Management

Start Docker Desktop. From the project directory, copy `.env.example` to `.env` if you do not already have one. Set `DB_PASSWORD` in `.env`, using the existing database password if you are reusing a volume. Set the optional account passwords to create those accounts on startup. Docker Compose reads `.env` automatically.

```powershell
docker compose up --build -d
```


Caddy serves the application at https://localhost:8443. Export the public certificate of this local Caddy authority to verify HTTPS. Curl prompts for the admin password.

```powershell
$warehouseCa = Join-Path $env:TEMP 'warehouse-caddy-root.crt'
docker compose cp caddy:/data/caddy/pki/authorities/local/root.crt $warehouseCa
curl.exe --ssl-revoke-best-effort --cacert $warehouseCa --user admin https://localhost:8443/api/v1/health
```

The response should be `Warehouse Management API is running`. For browser access, add the certificate exported from your own local Caddy instance to your browser's trusted certificate authorities. Then open the HTTPS address. On Windows, browsers that use the Windows certificate store can use the current user's Trusted Root Certification Authorities store.


To create the `staff` and `reader` accounts on startup, set `WAREHOUSE_STAFF_PASSWORD` and `WAREHOUSE_READER_PASSWORD` in `.env` before running Compose. These variables create missing accounts. Existing accounts keep their saved passwords.

To stop the stack, run `docker compose stop`. Compose keeps the database and Caddy authority in their named volumes. Reuse the same database password on later starts.

## Order requests

Send a fresh `Idempotency-Key` on each new `POST /api/v1/orders` request. Reuse that key if retrying the same request. The API remembers a successful key for ten minutes per signed-in user and returns `409` on a repeat.

If Redis is unavailable, you can still list products. New orders return `503` until the application can check their request keys again.

## Web interface

With the stack running, open <https://localhost:8443/> and sign in with one of the accounts you created. Stock & orders shows available units and lets staff and administrators place an order. Event history refreshes automatically every five seconds.

## Health and metrics

Open `/actuator/health` for the overall status. Caddy uses `/actuator/health/routing` to check the application and PostgreSQL. Redis can be down while product reads still work.

Sign in as `admin` to view `/actuator/metrics`, `/actuator/metrics/orders.placed` and `/actuator/metrics/orders.refused`. The counters track committed orders and requests refused for insufficient stock. Each replica reports its own counters since startup.

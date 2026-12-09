# Warehouse Management

Start Docker Desktop. In PowerShell, from the project directory, set a local database password and start the application and PostgreSQL:

```powershell
$env:DB_PASSWORD = Read-Host -MaskInput 'Database password'
$env:WAREHOUSE_ADMIN_PASSWORD = Read-Host -MaskInput 'New admin password'
docker compose up --build
```

In another PowerShell window, run `curl.exe --user admin http://localhost:8080/api/v1/health` and enter the admin password when prompted. The response should be `Warehouse Management API is running`.

To create the `staff` and `reader` accounts on startup, set `WAREHOUSE_STAFF_PASSWORD` and `WAREHOUSE_READER_PASSWORD` in the same way before running Compose. These variables create missing accounts. Existing accounts keep their saved passwords.

To stop the application and database, press Ctrl+C. Compose keeps the database data in its named volume. Reuse the same database password on later starts.

## Order requests

Send a fresh `Idempotency-Key` on each new `POST /api/v1/orders` request. Reuse that key if retrying the same request. The API remembers a successful key for ten minutes per signed-in user and returns `409` on a repeat.

If Redis is unavailable, you can still list products. New orders return `503` until the application can check their request keys again.

## Web interface

With the stack running, open <http://localhost:8080/> and sign in with one of the accounts you created. Stock & orders shows available units and lets staff and administrators place an order. Event history refreshes automatically every five seconds.

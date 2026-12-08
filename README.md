# Warehouse Management

Start Docker Desktop. In PowerShell, from the project directory, set a local database password and start the application and PostgreSQL:

```powershell
$env:DB_PASSWORD = '<choose a password>'
docker compose up --build
```

Open <http://localhost:8080/api/v1/health>. The response should be `Warehouse Management API is running`.

To stop the application and database, press Ctrl+C. Compose keeps the database data in its named volume. Reuse the same database password on later starts.

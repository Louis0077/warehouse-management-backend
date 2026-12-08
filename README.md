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

# Warehouse MCP

The servers give Codex read-only tools for stock, products, orders, and event history. Codex launches the Python process when it starts.

## Start the warehouse

In PowerShell, from the project directory, set the database password and the password for the `reader` account. With an existing Compose volume, use the passwords already configured for that database and account.

```powershell
$env:DB_PASSWORD = Read-Host -MaskInput 'Database password'
$env:WAREHOUSE_READER_PASSWORD = Read-Host -MaskInput 'Reader password'
docker compose up --build -d
```

Check that the reader can reach the API. Curl prompts for the reader password.

```powershell
$env:WAREHOUSE_API_URL = 'https://localhost:8443'
$env:WAREHOUSE_API_CA_FILE = Join-Path $env:TEMP 'warehouse-caddy-root.crt'
docker compose cp caddy:/data/caddy/pki/authorities/local/root.crt $env:WAREHOUSE_API_CA_FILE
curl.exe --ssl-revoke-best-effort --cacert $env:WAREHOUSE_API_CA_FILE --user reader https://localhost:8443/api/v1/health
```

## Connect Codex

Install the dependencies into a Python 3.11 or newer environment. This example keeps the environment in the Windows temporary directory.

```powershell
python -m venv "$env:TEMP/warehouse-mcp"
$warehousePython = Join-Path $env:TEMP 'warehouse-mcp/Scripts/python.exe'
& $warehousePython -m pip install 'mcp>=1,<2' httpx
```

Add the following to your Codex `config.toml`, using the full paths to that Python executable and to this project's `server.py`. Use forward slashes in TOML paths.

```toml
[mcp_servers.warehouse]
command = "C:/path/to/warehouse-mcp/Scripts/python.exe"
args = ["C:/path/to/warehouse-management/mcp/warehouse/server.py"]
env_vars = ["WAREHOUSE_READER_PASSWORD", "WAREHOUSE_API_URL", "WAREHOUSE_API_CA_FILE"]

[mcp_servers.warehouse_events]
command = "C:/path/to/warehouse-mcp/Scripts/python.exe"
args = ["C:/path/to/warehouse-management/mcp/events/server.py"]
env_vars = ["WAREHOUSE_READER_PASSWORD", "WAREHOUSE_API_URL", "WAREHOUSE_API_CA_FILE"]
```

Start `codex` from the PowerShell window where you set `WAREHOUSE_READER_PASSWORD`. If your app runs at a different origin, set `WAREHOUSE_API_URL` there before launching Codex. Use `/mcp` to check that `warehouse` and `warehouse_events` are active. For tool-selection guidance, point Codex to [SKILL.md](SKILL.md).

## Try these questions

Use SKUs and warehouse names present in your database.

1. How many units of SKU TAPE-01 are available at Central warehouse?
2. Which warehouses have a stock record for the product with SKU TAPE-01?
3. What is the price and description of SKU TAPE-01?
4. Which orders are pending, and what items do they contain?
5. Which orders have been cancelled?
6. What happened to SKU TAPE-01 today?
7. What are the latest 20 warehouse events?

Compare the answer to question 1 with the matching row in [Stock & orders](https://localhost:8443/). Compare answers about events with [Event history](https://localhost:8443/events.html).

[Codex MCP configuration](https://learn.chatgpt.com/docs/extend/mcp?surface=cli) · [MCP Python SDK](https://py.sdk.modelcontextprotocol.io/v1/)

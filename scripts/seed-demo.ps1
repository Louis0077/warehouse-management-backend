param(
    [string]$ProjectName,
    [ValidateRange(1, 65535)]
    [int]$HttpsPort = 8443
)

$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
$certificate = [IO.Path]::Combine([IO.Path]::GetTempPath(), "warehouse-demo-$([guid]::NewGuid()).crt")
try {
    $compose = @('compose')
    if ($ProjectName) { $compose += @('-p', $ProjectName) }

    docker @compose cp caddy:/data/caddy/pki/authorities/local/root.crt $certificate
    if ($LASTEXITCODE -ne 0) { throw 'Start the Docker Compose stack before running the demo.' }

    $password = $env:WAREHOUSE_ADMIN_PASSWORD
    if (!$password) { $password = Read-Host -MaskInput 'Warehouse admin password' }
    $origin = "https://localhost:$HttpsPort"
    function Invoke-WarehouseApi($path, $data) {
        $curlArgs = @('--silent', '--show-error', '--fail-with-body', '--ssl-revoke-best-effort',
            '--cacert', $certificate, '--max-time', '15', '--user', "admin:$password",
            "$origin/api/v1/$path")
        $response = if ($null -eq $data) {
            curl.exe @curlArgs
        } else {
            $data | ConvertTo-Json -Compress | curl.exe @curlArgs --json '@-'
        }
        if ($LASTEXITCODE -ne 0) { throw "Warehouse API request failed ($path): $response" }
        $response | ConvertFrom-Json
    }

    $suffix = [guid]::NewGuid().ToString('N').Substring(0, 8).ToUpperInvariant()
    $product = Invoke-WarehouseApi 'products' @{
        sku = "DEMO-TAPE-$suffix"
        name = "Packing Tape ($suffix)"
        description = 'Sample item for the warehouse demo'
        price = 2.50
    }
    $warehouse = Invoke-WarehouseApi 'warehouses' @{
        code = "DEMO-$suffix"
        name = 'Demo Warehouse'
        location = 'Local demo'
    }
    $stock = Invoke-WarehouseApi 'inventory/add' @{
        productId = $product.id
        warehouseId = $warehouse.id
        quantity = 10
    }

    [pscustomobject]@{
        SKU = $product.sku
        Product = $stock.productName
        Warehouse = $stock.warehouseName
        Available = $stock.quantity
        URL = "$origin/"
    }
} finally {
    if (Test-Path -LiteralPath $certificate) { Remove-Item -LiteralPath $certificate }
    Pop-Location
}

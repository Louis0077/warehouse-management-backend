from collections.abc import Iterator
from os import environ
from typing import Annotated, Any, Literal
from urllib.parse import urlsplit

import httpx
from mcp.server.fastmcp import FastMCP
from mcp.types import ToolAnnotations
from pydantic import Field

mcp = FastMCP("warehouse")
read_only = ToolAnnotations(readOnlyHint=True, destructiveHint=False)
PAGE_SIZE = 100


def api_client() -> httpx.Client:
    password = environ.get("WAREHOUSE_READER_PASSWORD")
    if not password:
        raise ValueError("Set WAREHOUSE_READER_PASSWORD for the reader account.")

    base_url = environ.get("WAREHOUSE_API_URL", "http://localhost:8080").rstrip("/")
    url = urlsplit(base_url)
    local_http = url.scheme == "http" and url.hostname in ("localhost", "127.0.0.1", "::1")
    if not url.hostname or url.username or url.password or url.query or url.fragment:
        raise ValueError("WAREHOUSE_API_URL must be an API origin without credentials.")
    if url.path or not (url.scheme == "https" or local_http):
        raise ValueError("Use a local HTTP origin or an HTTPS origin for WAREHOUSE_API_URL.")

    return httpx.Client(
        base_url=base_url + "/api/v1/",
        auth=("reader", password),
        timeout=5.0,
        trust_env=False,
    )


def paged_rows(client: httpx.Client, path: str) -> Iterator[dict[str, Any]]:
    page = 0
    while True:
        try:
            response = client.get(path, params={"page": page, "size": PAGE_SIZE})
            response.raise_for_status()
        except httpx.HTTPStatusError as error:
            status = error.response.status_code
            raise ValueError(f"Warehouse API returned HTTP {status}.") from None
        except httpx.RequestError:
            raise ValueError("Warehouse API is unavailable.") from None

        rows = response.json()
        if not isinstance(rows, list) or not all(isinstance(row, dict) for row in rows):
            raise ValueError("Warehouse API returned an unexpected list response.")
        yield from rows
        if len(rows) < PAGE_SIZE:
            return
        page += 1


@mcp.tool(annotations=read_only)
def stock_for_product(product_id: Annotated[int, Field(gt=0)]) -> list[dict[str, Any]]:
    """Return available units of a product in each warehouse. An empty list means no stock rows."""
    with api_client() as client:
        return list(paged_rows(client, f"inventory/product/{product_id}"))


@mcp.tool(annotations=read_only)
def find_product(sku: Annotated[str, Field(min_length=1, max_length=50)]) -> dict[str, Any] | str:
    """Find a product by exact SKU and return its details, including the product ID."""
    with api_client() as client:
        for product in paged_rows(client, "products"):
            if product["sku"] == sku:
                return product
    return f"No product with SKU {sku}"


@mcp.tool(annotations=read_only)
def list_orders(status: Literal["PENDING", "COMPLETED", "CANCELLED"]) -> list[dict[str, Any]]:
    """Return orders in the requested status, including their line items."""
    with api_client() as client:
        return [order for order in paged_rows(client, "orders") if order["status"] == status]


if __name__ == "__main__":
    mcp.run(transport="stdio")

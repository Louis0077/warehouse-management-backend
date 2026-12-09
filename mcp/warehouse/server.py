from typing import Annotated, Any, Literal

from mcp.server.fastmcp import FastMCP
from pydantic import Field

from warehouse_api import api_client, paged_rows, read_only

mcp = FastMCP("warehouse")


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

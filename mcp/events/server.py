import sys
from pathlib import Path
from typing import Annotated, Any

from mcp.server.fastmcp import FastMCP
from pydantic import Field

# The two standalone servers share the same read-only API client.
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "warehouse"))
from warehouse_api import api_client, get_rows, paged_rows, read_only

mcp = FastMCP("warehouse-events")


@mcp.tool(annotations=read_only)
def events_for_product(product_id: Annotated[int, Field(gt=0)]) -> list[dict[str, Any]]:
    """Return one product's events, newest first, including orders, stock changes, and alerts."""
    with api_client() as client:
        return list(paged_rows(client, "events", productId=product_id))


@mcp.tool(annotations=read_only)
def recent_events(limit: Annotated[int, Field(ge=1, le=100)] = 20) -> list[dict[str, Any]]:
    """Return up to 100 of the newest events across the warehouse, defaulting to 20."""
    with api_client() as client:
        return get_rows(client, "events", {"size": limit})


if __name__ == "__main__":
    mcp.run(transport="stdio")

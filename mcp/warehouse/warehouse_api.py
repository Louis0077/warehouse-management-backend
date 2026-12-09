from collections.abc import Iterator
from os import environ
from ssl import create_default_context
from typing import Any
from urllib.parse import urlsplit

import httpx
from mcp.types import ToolAnnotations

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

    ca_file = environ.get("WAREHOUSE_API_CA_FILE")
    return httpx.Client(
        base_url=base_url + "/api/v1/",
        auth=("reader", password),
        timeout=5.0,
        trust_env=False,
        verify=create_default_context(cafile=ca_file) if ca_file else True,
    )


def get_rows(client: httpx.Client, path: str, params: dict[str, int]) -> list[dict[str, Any]]:
    try:
        response = client.get(path, params=params)
        response.raise_for_status()
    except httpx.HTTPStatusError as error:
        status = error.response.status_code
        raise ValueError(f"Warehouse API returned HTTP {status}.") from None
    except httpx.RequestError:
        raise ValueError("Warehouse API is unavailable.") from None

    rows = response.json()
    if not isinstance(rows, list) or not all(isinstance(row, dict) for row in rows):
        raise ValueError("Warehouse API returned an unexpected list response.")
    return rows


def paged_rows(client: httpx.Client, path: str, **filters: int) -> Iterator[dict[str, Any]]:
    page = 0
    while True:
        rows = get_rows(client, path, {**filters, "page": page, "size": PAGE_SIZE})
        yield from rows
        if len(rows) < PAGE_SIZE:
            return
        page += 1

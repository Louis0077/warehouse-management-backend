---
name: warehouse
description: Look up warehouse stock, product details by SKU, and orders by status using the warehouse MCP server.
---

# Warehouse lookups

- For a SKU, call `find_product` with the exact code. Use the returned product ID to call `stock_for_product` when the user asks about quantity.
- For stock in one warehouse, match the warehouse name or ID against the returned rows. Ask which warehouse if multiple rows match. Report an empty result as no stock record and an explicit quantity of zero as zero available units.
- Use `list_orders` with `PENDING`, `COMPLETED`, or `CANCELLED` to answer questions about orders in that status.

Give quantities and order details from the tools. If a call fails, say which information could not be retrieved. These tools can read the warehouse. They cannot place or cancel orders or change stock.

---
name: warehouse
description: Look up warehouse stock, product details by SKU, orders by status, and warehouse events using the warehouse MCP servers.
---

# Warehouse lookups

- For a SKU, call `find_product` with the exact code. Use the returned product ID to call `stock_for_product` when the user asks about quantity.
- For stock in one warehouse, match the warehouse name or ID against the returned rows. Ask which warehouse if multiple rows match. Report an empty result as no stock record and an explicit quantity of zero as zero available units.
- Use `list_orders` with `PENDING`, `COMPLETED`, or `CANCELLED` to answer questions about orders in that status.

- For events about one SKU, use `find_product` and then call `events_for_product` with its ID. If the user asks about today, compare `createdAt` with the date in their timezone. If that timezone matters and is unknown, ask.
- For the latest events across the warehouse, use `recent_events`. Keep the tool's newest-first order.

Give quantities, order details, and events from the tools. If a call fails, say which information could not be retrieved. These tools can read the warehouse. They cannot place or cancel orders or change stock.

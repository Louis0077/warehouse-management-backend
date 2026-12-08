# API map

Every address of the API after all steps. All `/api/v1` addresses need sign-in.

## Products

What the warehouse sells.

| Method | Address | What it does | Who | Status |
|---|---|---|---|---|
| POST | `/api/v1/products` | Add a product. Refused with 409 if the SKU is taken. | Admin | changed, step 4 |
| GET | `/api/v1/products` | List products, a page at a time. | Everyone signed in | changed, step 4 |
| GET | `/api/v1/products/{id}` | One product, or 404. | Everyone signed in |  |
| PUT | `/api/v1/products/{id}` | Change a product. The input is checked. | Admin | changed, step 4 |
| DELETE | `/api/v1/products/{id}` | Remove a product. | Admin |  |

## Warehouses

The places where stock is kept.

| Method | Address | What it does | Who | Status |
|---|---|---|---|---|
| POST | `/api/v1/warehouses` | Add a warehouse. Refused with 409 if the code is taken. | Admin, staff |  |
| GET | `/api/v1/warehouses` | List warehouses. | Everyone signed in |  |
| GET | `/api/v1/warehouses/{id}` | One warehouse, or 404. | Everyone signed in |  |

## Inventory

How many of each product are in each warehouse.

| Method | Address | What it does | Who | Status |
|---|---|---|---|---|
| POST | `/api/v1/inventory/add` | Put units into a warehouse. | Admin, staff |  |
| POST | `/api/v1/inventory/remove` | Take units out. Refused with 409 if not enough is left, never a server error. | Admin, staff | changed, step 3 |
| GET | `/api/v1/inventory` | All stock. | Everyone signed in |  |
| GET | `/api/v1/inventory/warehouse/{id}` | Stock in one warehouse. | Everyone signed in |  |
| GET | `/api/v1/inventory/product/{id}` | Stock of one product, per warehouse. | Everyone signed in |  |

## Orders

A customer order takes stock; cancelling gives it back.

| Method | Address | What it does | Who | Status |
|---|---|---|---|---|
| POST | `/api/v1/orders` | Place an order. Takes the stock in the same step. A repeat with the same Idempotency-Key is refused with 409. | Admin, staff | changed, step 10 |
| GET | `/api/v1/orders` | List orders. | Everyone signed in |  |
| GET | `/api/v1/orders/{id}` | One order with its items, or 404. | Everyone signed in |  |
| POST | `/api/v1/orders/{id}/complete` | Mark a pending order as completed. | Admin, staff |  |
| POST | `/api/v1/orders/{id}/cancel` | Cancel a pending order and give its stock back. | Admin, staff |  |

## Events

What happened, who did it and when.

| Method | Address | What it does | Who | Status |
|---|---|---|---|---|
| GET | `/api/v1/events` | The newest events. Filter with productId, page and size. | Everyone signed in | new, step 8 |

## System

Is it alive and how is it doing.

| Method | Address | What it does | Who | Status |
|---|---|---|---|---|
| GET | `/api/v1/health` | Answers OK when the app is up. | Everyone signed in |  |
| GET | `/actuator/health` | Health with the database check, for Docker and the front door. | Anyone | new, step 15 |
| GET | `/actuator/metrics` | Numbers: orders placed, orders refused. | Admin | new, step 15 |

# For AI tools

The MCP servers only call the API above, as a read-only user.

## MCP server: warehouse

Three read-only tools an AI tool like Claude or Codex can call.

| Kind | Name | What it does | Calls | Status |
|---|---|---|---|---|
| TOOL | `stock_for_product(product_id)` | Units in stock for one product, per warehouse. | GET /inventory/product/{id} | new, step 12 |
| TOOL | `find_product(sku)` | One product by its SKU. | GET /products | new, step 12 |
| TOOL | `list_orders(status)` | Orders, filtered by status. | GET /orders | new, step 12 |

### `stock_for_product(product_id)`

Units in stock for one product, per warehouse.

- **Argument:** product_id (number): the id of the product.
- **Sends back:** A list, one entry per warehouse that holds the product. Empty list: no stock anywhere.

```json
[{"productId": 7, "productName": "Blue chair",
  "warehouseId": 1, "warehouseName": "Athens", "quantity": 12}]
```

### `find_product(sku)`

One product by its SKU.

- **Argument:** sku (text): the product code, for example "CH-001".
- **Sends back:** The product, or the message "No product with SKU CH-001".

```json
{"id": 7, "sku": "CH-001", "name": "Blue chair",
 "description": "Wooden, blue", "price": 49.90}
```

### `list_orders(status)`

Orders, filtered by status.

- **Argument:** status (text): PENDING, COMPLETED or CANCELLED.
- **Sends back:** A list of orders with that status, each with its items.

```json
[{"id": 31, "customerName": "Maria", "status": "PENDING",
  "totalAmount": 99.80, "createdAt": "2026-12-06T10:15:00Z",
  "items": [{"productName": "Blue chair", "quantity": 2, "unitPrice": 49.90}]}]
```


## MCP server: events

Two read-only tools for the event log.

| Kind | Name | What it does | Calls | Status |
|---|---|---|---|---|
| TOOL | `events_for_product(product_id)` | Newest events for one product: orders, stock changes, alerts. | GET /events?productId= | new, step 13 |
| TOOL | `recent_events(limit)` | The newest events across the warehouse. | GET /events?size= | new, step 13 |

### `events_for_product(product_id)`

Newest events for one product: orders, stock changes, alerts.

- **Argument:** product_id (number): the id of the product.
- **Sends back:** A list of events for that product, newest first. The type is ORDER_PLACED, STOCK_ADDED, STOCK_REMOVED or LOW_STOCK.

```json
[{"type": "ORDER_PLACED", "productId": 7, "quantity": 2,
  "username": "staff", "createdAt": "2026-12-06T10:15:00Z"}]
```

### `recent_events(limit)`

The newest events across the warehouse.

- **Argument:** limit (number, 20 if left out): how many events to return.
- **Sends back:** A list of the newest events of every product, newest first.

```json
[{"type": "LOW_STOCK", "productId": 7, "quantity": 3,
  "username": "system", "createdAt": "2026-12-06T10:20:00Z"}]
```


## Skill: warehouse

Tells the AI when to use the tools and which tool answers which question.

| Kind | Name | What it does | Calls | Status |
|---|---|---|---|---|
| SKILL | `warehouse` | Loads on questions about stock, products, orders or what happened. Says which tool answers which question, and the rules: never guess a number, only read. | Uses all 5 tools | new, step 12 |
| GUIDE | `GUIDE.md` | For the person: how to start the server, connect it to Claude or Codex, and five questions to try. | Read once | new, step 12 |

### The skill file `mcp/warehouse/SKILL.md`

```markdown
---
name: warehouse
description: Answer questions about stock, products, orders and what
  happened in the warehouse. Use for "how many", "where", "which orders",
  "what happened to".
---
# Warehouse

You can read the warehouse through five tools. You cannot change anything.

## Which tool answers which question

- How many of product X are left, and where: stock_for_product(product_id)
- What is the product with SKU Y: find_product(sku)
- Which orders are pending, completed or cancelled: list_orders(status)
- What happened to product X: events_for_product(product_id)
- What happened lately in the warehouse: recent_events(limit)

## Rules

- Never guess a number. Call the tool and report what it returns.
- You have a SKU but need the id: call find_product first, then use its id.
- A tool returns an error: say so in plain words. Do not invent an answer.
- An empty list means "none". Say that.
- Asked to change stock or place an order: say you can only read, and
  that it is done in the web app.

## How to answer

Start with the number or the fact. Then name the warehouse or the order.
Keep it short.
```


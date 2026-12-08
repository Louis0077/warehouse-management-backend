# The pieces

Each piece has one library and one idea. The code below is a sketch of the idea, not the final code.

## The stock fix (step 3)

Two orders at the same moment can no longer end in a server error.

- **Library:** Spring Data JPA (already there)
- **The one idea:** Let the database decide. One statement lowers the quantity only if enough is left, so two orders can never both take the last units.

```java
@Modifying
@Query("""
    update Inventory i
    set i.quantity = i.quantity - :qty
    where i.product.id = :productId
      and i.warehouse.id = :warehouseId
      and i.quantity >= :qty""")
int takeStock(Long productId, Long warehouseId, int qty);

// in InventoryService
if (inventoryRepository.takeStock(productId, warehouseId, qty) == 0) {
    throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient stock");
}
```

## Web app (step 11)

A screen for staff to see stock and place orders.

- **Library:** None. Plain HTML and the browser's fetch.
- **The one idea:** The screen is one more client of the API. It asks for JSON and draws it. No rule lives in the page.

```js
async function loadStock() {
  const res = await fetch("/api/v1/inventory");
  const rows = await res.json();
  table.innerHTML = rows.map(r =>
    `<tr><td>${r.productName}</td><td>${r.quantity}</td></tr>`).join("");
}
```

## Events dashboard (step 11)

A live screen of what happened: orders, stock changes, alerts, and who did each one.

- **Library:** None. Plain HTML and fetch.
- **The one idea:** Polling: ask the API for the newest events every few seconds and redraw.

```js
async function loadEvents() {
  const res = await fetch("/api/v1/events?size=50");
  draw(await res.json());
}
loadEvents();
setInterval(loadEvents, 5000);
```

## Front door with HTTPS (step 14)

One public HTTPS address in front of the app.

- **Library:** Caddy
- **The one idea:** A reverse proxy: one program at the edge takes every request, handles the certificate, and passes the request to a copy of the app.

```text
localhost {
    reverse_proxy app1:8080 app2:8080
}
```

## Sign-in and roles (step 7)

Only known people get in, and each role can do only its job.

- **Library:** Spring Security
- **The one idea:** One filter in front of every route checks who you are (401 if unknown) and what your role may do (403 if not allowed).

```java
@Bean
SecurityFilterChain security(HttpSecurity http) throws Exception {
    return http
        .authorizeHttpRequests(auth -> auth
            .requestMatchers(HttpMethod.GET, "/api/v1/**")
                .hasAnyRole("ADMIN", "STAFF", "READER")
            .requestMatchers("/api/v1/products/**").hasRole("ADMIN")
            .anyRequest().hasAnyRole("ADMIN", "STAFF"))
        .httpBasic(Customizer.withDefaults())
        .build();
}
```

## A second copy of the API (step 14)

Two copies of the app run behind the front door.

- **Library:** Docker Compose
- **The one idea:** The app keeps nothing in its own memory. Everything lives in PostgreSQL and Redis, so any copy can answer any request.

```yaml
services:
  app1:
    build: .
    environment:
      WORKER_ENABLED: "true"
  app2:
    build: .
    environment:
      WORKER_ENABLED: "false"
```

## Redis (step 10)

A fast shared memory: one order per double click, and cached lists.

- **Library:** Spring Data Redis, Spring Cache
- **The one idea:** Set if absent: the first request with a key wins, a repeat with the same key is refused. Both copies of the app see the same key.

```java
public void claim(String requestKey) {
    Boolean first = redis.opsForValue()
        .setIfAbsent("order:" + requestKey, "1", Duration.ofMinutes(10));
    if (!Boolean.TRUE.equals(first)) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Order already sent");
    }
}

@Cacheable("products")
public List<ProductResponse> findAll(Pageable page) { ... }
```

## Event tracking (step 8)

Every order and stock change is written as an event.

- **Library:** Spring Data JPA (already there)
- **The one idea:** Write the event in the same transaction as the change. Either both are saved or neither, so the log never lies.

```java
@Transactional
public OrderResponse createOrder(OrderRequest request) {
    CustomerOrder order = saveOrder(request);
    order.getItems().forEach(item -> eventService.record(
        "ORDER_PLACED", item.getProduct().getId(), item.getQuantity()));
    return toResponse(order);
}
```

## Background worker (step 9)

Reads the events and writes the low-stock alerts, outside the request.

- **Library:** Spring scheduling (@Scheduled)
- **The one idea:** A job on a timer: every few seconds, read the events it has not seen yet and act on them. The request never waits for it.

```java
@Scheduled(fixedDelay = 5000)
public void checkLowStock() {
    for (Event event : eventRepository.findByIdGreaterThanOrderById(lastSeenId)) {
        alertIfLow(event);
        lastSeenId = event.getId();
    }
}
```

## Migrations (step 5)

Every table change is recorded in a file, so the database can be rebuilt.

- **Library:** Flyway
- **The one idea:** Numbered SQL files. Each runs once, in order, and the database remembers which ones ran.

```sql
-- V1__create_tables.sql
create table products (
    id          bigserial primary key,
    sku         varchar(50) not null unique,
    name        varchar(255) not null,
    price       numeric(12, 2) not null
);
```

## MCP server (step 12)

Claude or Codex can ask about stock and orders, read-only.

- **Library:** MCP Python SDK (FastMCP), httpx
- **The one idea:** A tool is one function with a clear description. The AI reads the description, calls the function, and the function calls the API.

```python
mcp = FastMCP("warehouse")

@mcp.tool()
def stock_for_product(product_id: int) -> list[dict]:
    """Units in stock for one product, per warehouse."""
    return api.get(f"/inventory/product/{product_id}").json()

if __name__ == "__main__":
    mcp.run()
```

## Skill and guide (step 12)

Tells the AI tool when and how to use the warehouse tools.

- **Library:** None. Two Markdown files.
- **The one idea:** Instructions as a file: a short description says when to load it, the body says which tool answers which question.

```markdown
---
name: warehouse
description: Answer questions about stock, products and
  orders in the warehouse. Use for "how many", "where", "which orders".
---
- Stock of a product: stock_for_product
- A product by SKU: find_product
- Recent orders: list_orders
- What happened to a product: events_for_product
- What happened lately: recent_events
Never guess a number. Call the tool.
```

## Events MCP server (step 13)

Claude or Codex can ask what happened and when.

- **Library:** MCP Python SDK (FastMCP), httpx
- **The one idea:** The same pattern a second time. A new server is a new file with new functions, nothing else changes.

```python
mcp = FastMCP("warehouse-events")

@mcp.tool()
def events_for_product(product_id: int) -> list[dict]:
    """Newest events for one product: orders, stock changes, alerts."""
    return api.get("/events", params={"productId": product_id}).json()
```

## Secrets (step 15)

Passwords and keys live outside the code.

- **Library:** None. Environment variables.
- **The one idea:** The code names a setting, the environment gives its value. The file with real values is never in git.

```properties
# application.properties
spring.datasource.password=${DB_PASSWORD}

# .env.example (the real .env is in .gitignore)
DB_PASSWORD=change-me
```

## Monitoring (step 15)

Health and metrics: orders placed, orders refused.

- **Library:** Spring Boot Actuator (Micrometer)
- **The one idea:** Count what matters at the place it happens. The numbers are served at an address a dashboard can read.

```java
private final Counter placed;

public OrderService(MeterRegistry registry, ...) {
    this.placed = registry.counter("orders.placed");
}

// after the order is saved
placed.increment();
```

## Docker and CI (step 6)

One command starts everything, and tests run on every change.

- **Library:** Docker, Docker Compose, GitHub Actions, Testcontainers
- **The one idea:** The same steps run everywhere: on his machine, on a friend's machine, and on GitHub after every push.

```yaml
# .github/workflows/ci.yml
on: [push, pull_request]
jobs:
  test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: 21 }
      - run: ./mvnw -B verify
```

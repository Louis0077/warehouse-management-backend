# Code structure after all steps

The package layout stays as it is today. Each file below says why it exists, how it fits, why it is its own file, and what it does in plain steps. The steps are a guide for the real code, not the code.

## `docker-compose.yml` (new, step 1)

**Why it exists.** Today the project needs a person who installs Java and PostgreSQL by hand and knows the right settings. This file is the recipe for the whole system, so anyone starts all of it with one command and gets the same result.

**How it fits.** Every other piece plugs in here: the API copies, the database, Redis and the front door are each one block.

**Why its own file.** It sits at the top because it describes the whole project, not one feature. Anyone who opens the repository finds it first.

```
start postgres, keep its data in a volume
start redis
start app1 (worker on) and app2 (worker off), after postgres is ready
start caddy in front of app1 and app2
give each one its settings from .env
```

## `Dockerfile` (new, step 1)

**Why it exists.** "It works on my machine" stops being a problem. The app is packed with the exact Java version it needs, so it runs the same on a laptop, in CI and on a server.

**How it fits.** docker-compose.yml builds this image and starts it twice, as app1 and app2.

**Why its own file.** Building an image and running the system are two jobs. The Dockerfile builds one thing; the compose file decides how many run and what they connect to.

```
stage 1: copy the code, run ./mvnw package      -> a jar
stage 2: take a small Java 21 image, copy the jar in
on start: run the jar
```

## `Caddyfile` (new, step 14)

**Why it exists.** A real system never shows its app servers to the internet. One program at the edge takes every request, speaks HTTPS, and hides how many copies run behind it.

**How it fits.** It is the only door in. It shares the requests between app1 and app2, which is what makes the second copy useful.

**Why its own file.** Certificates and routing are not the app's job. Keeping them here means the Java code never changes when the address, the certificate or the number of copies changes.

```
listen on the public address with HTTPS
for each request:
    pick app1 or app2
    pass the request on, pass the answer back
```

## `.env.example` (new, step 15)

**Why it exists.** Passwords in the code end up in git and stay in its history for good. This file lists the names of every secret with fake values, so a new person knows what to fill in while the real file stays out of git.

**How it fits.** docker-compose.yml and application.properties read these names. The real .env sits next to it, listed in .gitignore.

**Why its own file.** The names are shared, the values are private. Two files keep that line clear: the example is in git, the real one never is.

```
DB_USER=warehouse
DB_PASSWORD=change-me
REDIS_HOST=redis
ADMIN_PASSWORD=change-me
WORKER_ENABLED=true
```

## `pom.xml` (changed)

**Why it exists.** It is the list of everything the project is built from. Each new piece (security, Redis, Flyway) starts as one dependency added here.

**How it fits.** Maven reads it to download the libraries and build the jar. The Dockerfile and CI both go through it.

**Why its own file.** It sits at the top because it describes the whole project, not one feature. Anyone who opens the repository finds it first.

```
project: warehouse, Java 21, Spring Boot
dependencies: web, validation, data-jpa, postgresql
  + flyway, security, redis, cache, actuator
test dependencies: spring-boot-starter-test, testcontainers
```

## `.github/workflows/ci.yml` (new, step 6)

**Why it exists.** People forget to run the tests. This file makes GitHub run them on every push, so a broken change is seen in minutes and never reaches the main branch unnoticed.

**How it fits.** It runs the same ./mvnw command Ilias runs by hand, so green here means green everywhere.

**Why its own file.** GitHub only reads workflows from this folder. It holds no logic of its own: it calls the build the project already has.

```
when someone pushes or opens a pull request:
    get the code
    install Java 21
    run ./mvnw verify      (all tests, with a real PostgreSQL)
    red or green shows on the commit
```

## `src/main/java/com/wms/warehouse/config/SecurityConfig.java` (new, step 7)

**Why it exists.** Without it every address is open to anyone. A junior often checks the user inside each method; here the rule is written once, in front of all routes, so no new endpoint can be forgotten.

**How it fits.** Every request passes through it before any controller runs. It reads users through UserRepository.

**Why its own file.** Who may do what is one decision, so it has one file. Controllers stay free of access checks, and a reviewer reads the whole access policy on one screen.

```
for every request:
    read the name and password from the header
    look the user up, compare the password hash
    unknown        -> 401
    role too low   -> 403
    otherwise      -> let the controller run
rules: GET needs any role, products need ADMIN, the rest need ADMIN or STAFF
```

Outline:

```
@Configuration
public class SecurityConfig
    @Bean SecurityFilterChain security(HttpSecurity http)
    @Bean UserDetailsService users(UserRepository users)
    @Bean PasswordEncoder passwordEncoder()
```

## `src/main/java/com/wms/warehouse/controller/ProductController.java` (changed, step 4)

**Why it exists.** It is the web face of products: it gives each action an address and checks the input before any rule runs.

**How it fits.** The web app and the MCP server call these addresses. It hands every call to ProductService.

**Why its own file.** A controller knows HTTP and nothing else. The rules live in a service, so the same rule works from the web app, a test or the worker, and changing an address never touches a rule.

```
POST   /products        check the body -> service.createProduct -> 201
GET    /products        page, size     -> service.getAllProducts
GET    /products/{id}                  -> service.getProductById
PUT    /products/{id}   check the body -> service.updateProduct
DELETE /products/{id}                  -> service.deleteProduct -> 204
```

Adds:

- @Valid on the body of updateProduct
- Pageable on getAllProducts

## `src/main/java/com/wms/warehouse/controller/OrderController.java` (changed, step 10)

**Why it exists.** It is the web face of orders. It also reads the request key, the small header that lets the system refuse a double click.

**How it fits.** The web app sends orders here. It asks OrderKeyService first, then hands the order to OrderService.

**Why its own file.** A controller knows HTTP and nothing else. The rules live in a service, so the same rule works from the web app, a test or the worker, and changing an address never touches a rule.

```
POST /orders:
    key = header "Idempotency-Key"
    orderKeyService.claim(key)        (a repeat is refused with 409)
    check the body -> service.createOrder -> 201
GET  /orders, GET /orders/{id}
POST /orders/{id}/complete
POST /orders/{id}/cancel
```

Adds:

- @RequestHeader("Idempotency-Key") String key on createOrder
- orderKeyService.claim(key) before the order is made

## `src/main/java/com/wms/warehouse/controller/EventController.java` (new, step 8)

**Why it exists.** The events are worth nothing if nobody can read them. This gives the dashboard and the events MCP server one address for "what happened".

**How it fits.** It only reads. The dashboard polls it every few seconds.

**Why its own file.** A controller knows HTTP and nothing else. The rules live in a service, so the same rule works from the web app, a test or the worker, and changing an address never touches a rule.

```
GET /events?productId=&page=&size=:
    answer the newest events, newest first
```

Outline:

```
@RestController
@RequestMapping("/api/v1/events")
public class EventController
    private final EventService eventService
    @GetMapping List<EventResponse> getEvents(Long productId, Pageable page)
```

## `src/main/java/com/wms/warehouse/service/InventoryService.java` (changed, step 3)

**Why it exists.** It is the only place where stock goes up or down. That is the point: one door for stock means the safety rule is written once and nobody can go around it.

**How it fits.** OrderService calls it to take and to give back stock, and staff call it through InventoryController. Every change also records an event.

**Why its own file.** A service knows the rules and nothing about HTTP or SQL. It can be tested without a web server, and one service per resource keeps each file short enough to read in one go.

```
removeStock(product, warehouse, qty):
    changed = repository.takeStock(product, warehouse, qty)   one statement
    changed == 0 -> 409 "Insufficient stock"
    record event STOCK_REMOVED

addStock(product, warehouse, qty):
    find the stock row, or start one at 0
    add qty, save
    record event STOCK_ADDED
```

Adds:

- removeStock calls inventoryRepository.takeStock(...)
- eventService.record("STOCK_REMOVED", ...)

## `src/main/java/com/wms/warehouse/service/OrderService.java` (changed, step 8)

**Why it exists.** An order touches several things at once: stock, the order, its items, an event. This file makes them one transaction, so either all of it happens or none of it.

**How it fits.** It is the heart of the system. It asks InventoryService for stock and never changes stock by itself.

**Why its own file.** A service knows the rules and nothing about HTTP or SQL. It can be tested without a web server, and one service per resource keeps each file short enough to read in one go.

```
createOrder(request):                 all in one transaction
    find the warehouse, or 404
    for each item:
        find the product, or 404
        inventoryService.removeStock(...)     refused -> everything is undone
        add the item with today's price
    save the order
    record event ORDER_PLACED, count it

cancelOrder(id):
    only a PENDING order, else 409
    give every item's stock back
    status = CANCELLED, record event
```

Adds:

- eventService.record(...) in createOrder, completeOrder, cancelOrder
- Counter placed, Counter refused

## `src/main/java/com/wms/warehouse/service/ProductService.java` (changed, step 4)

**Why it exists.** It holds the rules for products: what happens on create, update and delete, and what the answer is when a product does not exist or the SKU is taken.

**How it fits.** Called by ProductController. It is also where the product list is cached, because this is the one place every read passes through.

**Why its own file.** A service knows the rules and nothing about HTTP or SQL. It can be tested without a web server, and one service per resource keeps each file short enough to read in one go.

```
createProduct(request):
    SKU already used -> 409
    save, return the product
getAllProducts(page):  from the cache, or from the database then cached
updateProduct(id, request): find or 404, change, save, clear the cache
deleteProduct(id):          find or 404, delete, clear the cache
```

Adds:

- 409 for a duplicate SKU
- @Cacheable("products") on getAllProducts
- @CacheEvict("products") on create, update, delete

## `src/main/java/com/wms/warehouse/service/EventService.java` (new, step 8)

**Why it exists.** Without it, every service would write event rows its own way and one would forget a field. One small method makes every event look the same.

**How it fits.** Called by InventoryService and OrderService inside their transaction, so an event exists only if the change was saved. EventController reads through it.

**Why its own file.** Recording is a job of its own. If it lived inside OrderService, InventoryService could not use it without a circle between the two.

```
record(type, productId, quantity):
    who  = the signed-in user
    when = now
    save one row in events        (same transaction as the caller)

newest(productId, page):
    read events, newest first
```

Outline:

```
@Service
public class EventService
    private final EventRepository eventRepository
    void record(String type, Long productId, int quantity)
    @Transactional(readOnly = true) List<EventResponse> newest(Long productId, Pageable page)
```

## `src/main/java/com/wms/warehouse/service/OrderKeyService.java` (new, step 10)

**Why it exists.** A slow page makes people click twice, and a network retry sends the same request again. Without a guard that is two orders. This file remembers each request key for ten minutes.

**How it fits.** OrderController calls it before making an order. It keeps the keys in Redis, so both copies of the app see the same keys.

**Why its own file.** It is the only class that talks to Redis by hand. If the store changes, one file changes, and OrderService stays about orders.

```
claim(key):
    first = redis: set "order:" + key, only if absent, for 10 minutes
    not first -> 409 "Order already sent"
```

Outline:

```
@Service
public class OrderKeyService
    private final StringRedisTemplate redis
    void claim(String requestKey)
```

## `src/main/java/com/wms/warehouse/job/LowStockJob.java` (new, step 9)

**Why it exists.** Some work should not make the user wait. Checking for low stock after every order would slow the order down; this job does it a few seconds later, on its own.

**How it fits.** It reads what EventService wrote and writes alerts as new events, which the dashboard then shows. Only one copy of the app runs it.

**Why its own file.** Work started by a clock is not work started by a request, so it gets its own folder. It can be switched off on one copy without touching any service.

```
every 5 seconds, if the worker is on:
    events = all events newer than the last one seen
    for each stock or order event:
        left = stock of that product
        left < 5 -> record event LOW_STOCK
    remember the last event seen
```

Outline:

```
@Component
public class LowStockJob
    private final EventRepository eventRepository
    private final InventoryRepository inventoryRepository
    private final EventService eventService
    private Long lastSeenId
    @Scheduled(fixedDelay = 5000) void checkLowStock()
    private void alertIfLow(Event event)
```

## `src/main/java/com/wms/warehouse/repository/InventoryRepository.java` (changed, step 3)

**Why it exists.** It holds the one statement that fixes the bug. A junior checks the stock in Java and then saves; here the check and the change are one step inside the database, where two orders cannot overlap.

**How it fits.** InventoryService calls takeStock. The answer is the number of rows changed: 1 means taken, 0 means not enough.

**Why its own file.** All database access for one table sits behind one interface. The service says what it wants, not how to fetch it, and a query is changed in one place.

```
takeStock(product, warehouse, qty):
    update inventory
    set quantity = quantity - qty
    where product and warehouse match
      and quantity >= qty
    return how many rows changed        (1 or 0)

findByProductIdAndWarehouseId, findByWarehouseId, findByProductId
```

Adds:

- @Modifying @Query int takeStock(Long productId, Long warehouseId, int qty)

## `src/main/java/com/wms/warehouse/repository/EventRepository.java` (new, step 8)

**Why it exists.** The event log is read in two ways: the dashboard wants the newest, the worker wants everything after the last one it saw. Both are one line here.

**How it fits.** EventService writes and reads through it; LowStockJob reads through it.

**Why its own file.** All database access for one table sits behind one interface. The service says what it wants, not how to fetch it, and a query is changed in one place.

```
findByIdGreaterThanOrderById(lastSeen):  events the worker has not seen
findByProductId(productId, page):        newest events for one product
```

Outline:

```
public interface EventRepository extends JpaRepository<Event, Long>
    List<Event> findByIdGreaterThanOrderById(Long id)
    Page<Event> findByProductId(Long productId, Pageable page)
```

## `src/main/java/com/wms/warehouse/repository/UserRepository.java` (new, step 7)

**Why it exists.** Sign-in needs one question answered: who is this user name?

**How it fits.** SecurityConfig asks it on every request.

**Why its own file.** All database access for one table sits behind one interface. The service says what it wants, not how to fetch it, and a query is changed in one place.

```
findByUsername(name): the user, or nothing
```

Outline:

```
public interface UserRepository extends JpaRepository<AppUser, Long>
    Optional<AppUser> findByUsername(String username)
```

## `src/main/java/com/wms/warehouse/entity/Event.java` (new, step 8)

**Why it exists.** It is the memory of the system: one row for every thing that happened. Rows are only added, never changed.

**How it fits.** EventService writes it, the dashboard and the worker read it.

**Why its own file.** One class per table. The entity is the database's shape and is never sent to the client, so a new column cannot change the API by accident.

```
id, type (ORDER_PLACED, STOCK_REMOVED, LOW_STOCK ...)
productId, quantity
username, createdAt
```

Outline:

```
@Entity
@Table(name = "events")
public class Event
    @Id @GeneratedValue Long id
    String type
    Long productId
    Integer quantity
    String username
    Instant createdAt
```

## `src/main/java/com/wms/warehouse/entity/AppUser.java` (new, step 7)

**Why it exists.** A user of the system: a name, a hashed password and a role. The real password is never stored.

**How it fits.** SecurityConfig reads it to decide 401, 403 or go ahead.

**Why its own file.** One class per table. The entity is the database's shape and is never sent to the client, so a new column cannot change the API by accident.

```
id, username (unique), passwordHash, role (ADMIN, STAFF, READER)
```

Outline:

```
@Entity
@Table(name = "users")
public class AppUser
    @Id @GeneratedValue Long id
    @Column String username
    String passwordHash
    String role
```

## `src/main/java/com/wms/warehouse/exception/GlobalExceptionHandler.java` (changed, step 4)

**Why it exists.** When something goes wrong, the client should get a clear answer, never a raw server error. A junior wraps each method in try and catch; this one class catches every error after the fact.

**How it fits.** It stands behind all controllers. It is what turns the stock bug's hidden failure into a clean 409.

**Why its own file.** Errors are turned into answers in one place. No controller needs a try and catch, and every error looks the same to the client.

```
bad input                      -> 400 with the field and the reason
product not found              -> 404
database says "already exists" -> 409
two saves hit the same row     -> 409
always answer in the ErrorResponse shape
```

Adds:

- @ExceptionHandler(DataIntegrityViolationException.class): answers 409
- @ExceptionHandler(ObjectOptimisticLockingFailureException.class): answers 409

## `src/main/resources/application.properties` (changed, step 15)

**Why it exists.** The same code must run on a laptop, in CI and on a server with different addresses and passwords. Settings live here and take their values from the environment, so the code never changes between places.

**How it fits.** Spring reads it at start. The values come from .env through docker-compose.yml.

**Why its own file.** Settings are not code. One file shows every knob the app has.

```
database address, user, password   <- from the environment
tables: check them, never change them   (Flyway owns changes)
redis address                      <- from the environment
worker on or off                   <- from the environment
open /actuator/health and /actuator/metrics
```

## `src/main/resources/db/migration/V1__create_tables.sql` (new, step 5)

**Why it exists.** Today Hibernate changes the tables by itself at start, and nobody can say what the database looks like or roll a change back. This file writes the tables down, so the database can be rebuilt from nothing.

**How it fits.** Flyway runs it once on an empty database. After it, Hibernate only checks that the tables match the entities.

**Why its own file.** One file per change to the tables, never edited after it ran. The history of the database reads top to bottom, and every machine ends up with the same tables.

```
create table products      (sku unique)
create table warehouses    (code unique)
create table inventory     (one row per product + warehouse)
create table orders
create table order_items
```

## `src/main/resources/db/migration/V2__create_users.sql` (new, step 7)

**Why it exists.** Sign-in needs a users table, and a table is added the same way every time: a new numbered file.

**How it fits.** Runs after V1. AppUser maps to this table.

**Why its own file.** One file per change to the tables, never edited after it ran. The history of the database reads top to bottom, and every machine ends up with the same tables.

```
create table users (username unique, password_hash, role)
```

## `src/main/resources/db/migration/V3__create_events.sql` (new, step 8)

**Why it exists.** The event log needs its table, plus an index so "events of this product" stays fast when the log is long.

**How it fits.** Runs after V2. Event maps to this table.

**Why its own file.** One file per change to the tables, never edited after it ran. The history of the database reads top to bottom, and every machine ends up with the same tables.

```
create table events (type, product_id, quantity, username, created_at)
create index on events (product_id)
```

## `src/main/resources/static/index.html` (new, step 11)

**Why it exists.** An API alone cannot be shown to anyone. This page is the proof a person can click: see the stock, place an order, see the 409 when stock runs out.

**How it fits.** Served by the app at the front door's address. It calls the same API everyone else calls.

**Why its own file.** The screen is plain files served by the app. It only talks to the API, so it can be rewritten or moved to another server without touching the Java code.

```
on load: show the stock table
on "Place order": send the order with a fresh request key
    201 -> show the order, reload the stock
    409 -> show "Insufficient stock"
```

## `src/main/resources/static/events.html` (new, step 11)

**Why it exists.** It makes the event log visible: who did what and when, and the low-stock alerts as they appear.

**How it fits.** Reads GET /events every few seconds. It shows the worker's alerts without knowing the worker exists.

**Why its own file.** The screen is plain files served by the app. It only talks to the API, so it can be rewritten or moved to another server without touching the Java code.

```
every 5 seconds:
    get the newest 50 events
    draw them, newest first, alerts marked
```

## `src/main/resources/static/app.js` (new, step 11)

**Why it exists.** Both pages need the same thing: call the API with the sign-in header and handle an error answer.

**How it fits.** index.html and events.html load it.

**Why its own file.** Shared code in one file, so the two pages do not each carry a copy that drifts apart.

```
api(path, options):
    add the sign-in header
    fetch
    not ok -> show the message from ErrorResponse
loadStock(), placeOrder(form), loadEvents()
```

## `src/test/java/com/wms/warehouse/StockRushTest.java` (new, step 2)

**Why it exists.** A bug that needs two people at the same moment cannot be found by clicking. This test starts twenty orders at once, so the bug shows on demand, and later proves the fix.

**How it fits.** It is the proof for steps 2 and 3. CI runs it on every push, so the bug cannot come back unseen.

**Why its own file.** Tests live beside the code but are never shipped. Each test class covers one rule set, so a red test tells you which rule broke.

```
put 10 units in stock
start 20 threads, each orders 1 unit, all at the same moment
count the answers
expect: exactly 10 placed, 10 refused with 409, no 500
expect: stock is 0, never below
```

Outline:

```
@SpringBootTest
@Testcontainers
class StockRushTest
    @Container static PostgreSQLContainer postgres
    @Test void twentyOrdersForTenUnits()
```

## `src/test/java/com/wms/warehouse/OrderRulesTest.java` (new, step 6)

**Why it exists.** The rules of an order are easy to break while adding features. These tests write each rule down as code that fails the moment the rule stops holding.

**How it fits.** Runs against a real PostgreSQL in a container, so it tests the same database the app uses.

**Why its own file.** Tests live beside the code but are never shipped. Each test class covers one rule set, so a red test tells you which rule broke.

```
createTakesStock:                 order 3 of 10 -> stock is 7
cancelGivesStockBack:             cancel it     -> stock is 10
completedOrderCannotBeCancelled:  complete, then cancel -> 409
```

Outline:

```
@SpringBootTest
@Testcontainers
class OrderRulesTest
    @Test void createTakesStock()
    @Test void cancelGivesStockBack()
    @Test void completedOrderCannotBeCancelled()
```

## `mcp/warehouse/server.py` (new, step 12)

**Why it exists.** AI tools like Claude or Codex cannot use a system they cannot call. This small program gives them three safe questions to ask, each one a plain function.

**How it fits.** It sits outside the app and calls the API as a read-only user, the same door as everyone else.

**Why its own file.** The MCP server is its own small program in its own folder. It only calls the API, so it cannot break the app, it can be started and stopped alone, and the app has no AI code in it.

```
tool stock_for_product(product_id):  GET /inventory/product/{id}
tool find_product(sku):              GET /products, pick the SKU
tool list_orders(status):            GET /orders, keep that status
each tool: call the API, return the JSON
```

## `mcp/warehouse/SKILL.md` (new, step 12)

**Why it exists.** Tools alone are not enough: the AI must know when to use them. This short file tells it which questions these tools answer and which tool fits which question.

**How it fits.** The AI tool loads it when a warehouse question comes up, then calls server.py.

**Why its own file.** Code and instructions are different things for different readers: server.py is for the machine, this file is for the AI.

```
when: questions about stock, products, orders
stock of a product  -> stock_for_product
a product by SKU    -> find_product
recent orders       -> list_orders
what happened to X  -> events_for_product
what happened lately -> recent_events
never guess a number, call the tool
```

## `mcp/warehouse/GUIDE.md` (new, step 12)

**Why it exists.** A tool nobody can set up is not used. This is the page for the human: how to start the server, how to connect it, what to ask.

**How it fits.** Read once by whoever installs the MCP server.

**Why its own file.** The guide is for a person, the skill is for the AI. Each stays short because it speaks to one reader.

```
1. start the system
2. start the MCP server
3. add it to Claude or Codex (the exact lines)
4. five questions to try
```

## `mcp/events/server.py` (new, step 13)

**Why it exists.** It shows the pattern repeats: a second server for a second topic is one new file with two functions.

**How it fits.** Calls GET /events. It lets an AI answer "what happened to product 7 today".

**Why its own file.** Two small servers, one per topic, each with a short tool list. An AI picks better from few clear tools than from one long list.

```
tool events_for_product(product_id):  GET /events?productId=
tool recent_events(limit):            GET /events?size=
```

## `.gitignore` (no change)

**Why it exists.** Some files must never be shared: build output and, most of all, the real .env with the passwords.

**How it fits.** It protects the secrets step. Without the .env line here, one careless commit publishes the passwords.

**Why its own file.** It sits at the top because it describes the whole project, not one feature. Anyone who opens the repository finds it first.

```
target/        build output
.env           the real secrets
.idea/         editor files
```

## `mvnw` (no change)

**Why it exists.** It lets anyone build the project without installing Maven first, and with the same Maven version for everybody.

**How it fits.** The Dockerfile and CI call it. It reads pom.xml.

**Why its own file.** It sits at the top because it describes the whole project, not one feature. Anyone who opens the repository finds it first.

```
if the right Maven is not here: download it
run Maven with the arguments given
```

## `src/main/java/com/wms/warehouse/WarehouseManagementApplication.java` (no change)

**Why it exists.** Every program needs one place where it starts. Spring finds all controllers, services and repositories from here and wires them together.

**How it fits.** It is the root of the app. Nothing calls it; it starts everything else.

**Why its own file.** The start-up stays empty of rules. Anything added here would run before the app is ready and would be hard to test.

```
on start:
    scan this package for controllers, services, repositories, config
    create one of each and hand each one what it needs
    open the web server on port 8080
```

## `src/main/java/com/wms/warehouse/controller/HealthController.java` (no change)

**Why it exists.** A system that runs on a server needs a cheap way to answer "are you alive?". Docker, the front door and monitoring call it to decide if this copy may get requests.

**How it fits.** It is the simplest endpoint: no database, no rule. In step 15 Actuator's health adds the database check beside it.

**Why its own file.** Health has nothing to do with products or orders. Kept apart, it never breaks when a business rule changes.

```
GET /api/v1/health:
    answer "OK"
```

## `src/main/java/com/wms/warehouse/controller/InventoryController.java` (no change)

**Why it exists.** It is the web face of stock: add, remove, and three ways to look at it.

**How it fits.** Staff use it through the web app; the MCP server reads stock through it. It hands every call to InventoryService.

**Why its own file.** A controller knows HTTP and nothing else. The rules live in a service, so the same rule works from the web app, a test or the worker, and changing an address never touches a rule.

```
POST /inventory/add      check the body -> service.addStock
POST /inventory/remove   check the body -> service.removeStock
GET  /inventory                         -> all stock
GET  /inventory/warehouse/{id}          -> stock in one warehouse
GET  /inventory/product/{id}            -> stock of one product
```

## `src/main/java/com/wms/warehouse/controller/WarehouseController.java` (no change)

**Why it exists.** It is the web face of warehouses.

**How it fits.** Hands every call to WarehouseService.

**Why its own file.** A controller knows HTTP and nothing else. The rules live in a service, so the same rule works from the web app, a test or the worker, and changing an address never touches a rule.

```
POST /warehouses        check the body -> service.createWarehouse -> 201
GET  /warehouses                       -> service.getAllWarehouses
GET  /warehouses/{id}                  -> service.getWarehouseById
```

## `src/main/java/com/wms/warehouse/dto/InventoryResponse.java` (no change)

**Why it exists.** It is the shape of one stock line, with the names already filled in so the screen needs no second call in an answer. The client sees these fields and nothing more from the database row.

**How it fits.** The service builds it from an entity, the controller sends it as JSON.

**Why its own file.** The request and the answer have their own shapes, apart from the entity. The API shows only what you choose, and the input rules sit on the request where they are checked first.

```
id, productId, productName, warehouseId, warehouseName, quantity
```

## `src/main/java/com/wms/warehouse/dto/OrderRequest.java` (no change)

**Why it exists.** It says what must be sent to place an order, with the rules for each field. A wrong body is refused with a clear 400 before any rule or database call runs.

**How it fits.** The controller checks it, the service reads it.

**Why its own file.** The request and the answer have their own shapes, apart from the entity. The API shows only what you choose, and the input rules sit on the request where they are checked first.

```
warehouseId: required
customerName: not blank
items: at least one, each with productId and quantity
```

## `src/main/java/com/wms/warehouse/dto/OrderResponse.java` (no change)

**Why it exists.** It is the shape of an order with its items in an answer. The client sees these fields and nothing more from the database row.

**How it fits.** The service builds it from an entity, the controller sends it as JSON.

**Why its own file.** The request and the answer have their own shapes, apart from the entity. The API shows only what you choose, and the input rules sit on the request where they are checked first.

```
id, warehouseId, customerName, status, totalAmount, createdAt
items: productId, productName, quantity, unitPrice
```

## `src/main/java/com/wms/warehouse/dto/ProductRequest.java` (no change)

**Why it exists.** It says what a client must send to make or change a product, with the rules for each field. A wrong body is refused with a clear 400 before any rule or database call runs.

**How it fits.** The controller checks it, the service reads it.

**Why its own file.** The request and the answer have their own shapes, apart from the entity. The API shows only what you choose, and the input rules sit on the request where they are checked first.

```
sku: not blank
name: not blank
description
price: positive
```

## `src/main/java/com/wms/warehouse/dto/ProductResponse.java` (no change)

**Why it exists.** It is the shape of a product in an answer. The client sees these fields and nothing more from the database row.

**How it fits.** The service builds it from an entity, the controller sends it as JSON.

**Why its own file.** The request and the answer have their own shapes, apart from the entity. The API shows only what you choose, and the input rules sit on the request where they are checked first.

```
id, sku, name, description, price
```

## `src/main/java/com/wms/warehouse/dto/StockRequest.java` (no change)

**Why it exists.** It says what must be sent to add or remove stock, with the rules for each field. A wrong body is refused with a clear 400 before any rule or database call runs.

**How it fits.** The controller checks it, the service reads it.

**Why its own file.** The request and the answer have their own shapes, apart from the entity. The API shows only what you choose, and the input rules sit on the request where they are checked first.

```
productId: required
warehouseId: required
quantity: positive
```

## `src/main/java/com/wms/warehouse/dto/WarehouseRequest.java` (no change)

**Why it exists.** It says what a client must send to make a warehouse, with the rules for each field. A wrong body is refused with a clear 400 before any rule or database call runs.

**How it fits.** The controller checks it, the service reads it.

**Why its own file.** The request and the answer have their own shapes, apart from the entity. The API shows only what you choose, and the input rules sit on the request where they are checked first.

```
code: not blank
name: not blank
location
```

## `src/main/java/com/wms/warehouse/dto/WarehouseResponse.java` (no change)

**Why it exists.** It is the shape of a warehouse in an answer. The client sees these fields and nothing more from the database row.

**How it fits.** The service builds it from an entity, the controller sends it as JSON.

**Why its own file.** The request and the answer have their own shapes, apart from the entity. The API shows only what you choose, and the input rules sit on the request where they are checked first.

```
id, code, name, location
```

## `src/main/java/com/wms/warehouse/entity/CustomerOrder.java` (no change)

**Why it exists.** It is an order with its items. Saving the order saves the items with it.

**How it fits.** OrderService builds it; OrderItem rows hang under it.

**Why its own file.** One class per table. The entity is the database's shape and is never sent to the client, so a new column cannot change the API by accident.

```
id, warehouse, customerName, status, totalAmount, createdAt
items -> list of OrderItem
addItem(item): add it and add its price to the total
```

## `src/main/java/com/wms/warehouse/entity/Inventory.java` (no change)

**Why it exists.** It answers "how many of this product are in this warehouse". The pair product + warehouse is unique, so there is exactly one number per pair.

**How it fits.** It is the row the stock fix updates. Everything about the bug is about this one quantity.

**Why its own file.** One class per table. The entity is the database's shape and is never sent to the client, so a new column cannot change the API by accident.

```
id
product   -> Product
warehouse -> Warehouse
quantity
version       (changes on every save)
one row per product + warehouse
```

## `src/main/java/com/wms/warehouse/entity/OrderItem.java` (no change)

**Why it exists.** It is one line of an order. It keeps the price at the moment of the order, so a later price change does not rewrite old orders.

**How it fits.** Belongs to one CustomerOrder, points to one Product.

**Why its own file.** One class per table. The entity is the database's shape and is never sent to the client, so a new column cannot change the API by accident.

```
id, order, product, quantity, unitPrice (price on the day)
```

## `src/main/java/com/wms/warehouse/entity/OrderStatus.java` (no change)

**Why it exists.** A status typed as free text invites spelling mistakes. An enum allows exactly three values and nothing else.

**How it fits.** OrderService checks it: only PENDING may be completed or cancelled.

**Why its own file.** The list of allowed states is a fact of its own. Entity, service and answer all use the same list.

```
PENDING -> COMPLETED
PENDING -> CANCELLED
```

## `src/main/java/com/wms/warehouse/entity/Product.java` (no change)

**Why it exists.** It is the products table as a class: one object is one row.

**How it fits.** Inventory and OrderItem point to it.

**Why its own file.** One class per table. The entity is the database's shape and is never sent to the client, so a new column cannot change the API by accident.

```
id, sku (unique), name, description, price
```

## `src/main/java/com/wms/warehouse/entity/Warehouse.java` (no change)

**Why it exists.** It is the warehouses table as a class.

**How it fits.** Inventory and CustomerOrder point to it.

**Why its own file.** One class per table. The entity is the database's shape and is never sent to the client, so a new column cannot change the API by accident.

```
id, code (unique), name, location
```

## `src/main/java/com/wms/warehouse/exception/ErrorResponse.java` (no change)

**Why it exists.** Every error answer has the same five fields, so the web app needs one piece of code to show any error.

**How it fits.** GlobalExceptionHandler fills it.

**Why its own file.** Errors are turned into answers in one place. No controller needs a try and catch, and every error looks the same to the client.

```
timestamp, status, error, message, path
```

## `src/main/java/com/wms/warehouse/exception/ProductNotFoundException.java` (no change)

**Why it exists.** An error with a name says what went wrong. The service throws it and does not need to know which HTTP code that becomes.

**How it fits.** ProductService throws it, GlobalExceptionHandler turns it into 404.

**Why its own file.** Errors are turned into answers in one place. No controller needs a try and catch, and every error looks the same to the client.

```
ProductNotFoundException(id): "Product not found with id: " + id
```

## `src/main/java/com/wms/warehouse/mapper/ProductMapper.java` (no change)

**Why it exists.** It copies fields between the request, the entity and the answer.

**How it fits.** ProductService uses it for both directions.

**Why its own file.** Turning one shape into another is its own small job. The service stays about rules, and the mapping has one home.

```
toEntity(request):  a new Product from the request fields
toResponse(product): a ProductResponse from the entity fields
```

## `src/main/java/com/wms/warehouse/repository/OrderRepository.java` (no change)

**Why it exists.** You write no SQL for the common cases. Declaring this interface is enough: Spring builds save, find and delete for the orders table.

**How it fits.** OrderService reads and writes orders only through it.

**Why its own file.** All database access for one table sits behind one interface. The service says what it wants, not how to fetch it, and a query is changed in one place.

```
save(x), findById(id), findAll(), deleteById(id)     given by Spring
```

## `src/main/java/com/wms/warehouse/repository/ProductRepository.java` (no change)

**Why it exists.** You write no SQL for the common cases. Declaring this interface is enough: Spring builds save, find and delete for the products table.

**How it fits.** ProductService reads and writes products only through it.

**Why its own file.** All database access for one table sits behind one interface. The service says what it wants, not how to fetch it, and a query is changed in one place.

```
save(x), findById(id), findAll(), deleteById(id)     given by Spring
```

## `src/main/java/com/wms/warehouse/repository/WarehouseRepository.java` (no change)

**Why it exists.** You write no SQL for the common cases. Declaring this interface is enough: Spring builds save, find and delete for the warehouses table.

**How it fits.** WarehouseService reads and writes warehouses only through it.

**Why its own file.** All database access for one table sits behind one interface. The service says what it wants, not how to fetch it, and a query is changed in one place.

```
save(x), findById(id), findAll(), deleteById(id)     given by Spring
existsByCode(code): is this code taken?
```

## `src/main/java/com/wms/warehouse/service/WarehouseService.java` (no change)

**Why it exists.** It holds the rules for warehouses. The one real rule: a warehouse code is unique.

**How it fits.** Called by WarehouseController.

**Why its own file.** A service knows the rules and nothing about HTTP or SQL. It can be tested without a web server, and one service per resource keeps each file short enough to read in one go.

```
createWarehouse(request):
    code already used -> 409 "Warehouse code already exists"
    save, return the warehouse
getWarehouseById(id): find or 404
```

## `src/test/java/com/wms/warehouse/WarehouseManagementApplicationTests.java` (no change)

**Why it exists.** The smallest useful test: does the app start at all? It catches a broken wiring or a bad setting.

**How it fits.** Runs first in CI.

**Why its own file.** Tests live beside the code but are never shipped. Each test class covers one rule set, so a red test tells you which rule broke.

```
start the whole app
no error -> pass
```

## `src/main/java/com/wms/warehouse/dto/EventResponse.java` (new, step 8)

**Why it exists.** It is the shape of one event in an answer. The client sees these fields and nothing more from the database row.

**How it fits.** The service builds it from an entity, the controller sends it as JSON.

**Why its own file.** The request and the answer have their own shapes, apart from the entity. The API shows only what you choose, and the input rules sit on the request where they are checked first.

```
id, type, productId, quantity, username, createdAt
```

Outline:

```
public record EventResponse
    Long id
    String type
    Long productId
    Integer quantity
    String username
    Instant createdAt
```

# The folders

## `.github/workflows/`

Jobs GitHub runs by itself when code is pushed. Here: one job that runs the tests.

**What goes here.** A file goes here only if GitHub should run it. No app code.

**What we win.** Nobody has to remember to test. Every change is checked the same way.

## `mcp/`

The small programs that let AI tools like Claude or Codex ask the system questions. They are Python, apart from the Java app.

**What goes here.** One folder per MCP server. Each only calls the API and only reads.

**What we win.** The app has no AI code in it, and an MCP server can be added, changed or removed without touching the app.

## `mcp/events/`

The MCP server for the event log.

**What goes here.** Same shape as mcp/warehouse: one server file with a few read-only tools.

**What we win.** A new topic is a new small folder, not a bigger server.

## `mcp/warehouse/`

The MCP server for stock, products and orders, with the two files that explain it: one for the AI, one for the person.

**What goes here.** The server, its skill and its guide stay together, so the folder can be copied as one unit.

**What we win.** Everything someone needs to use the tools is in one place.

## `src/`

All the code of the app: main is what runs, test is what checks it.

**What goes here.** Code that ships goes in main. Code that only checks goes in test.

**What we win.** Tests can never end up in the running app by accident.

## `src/main/`

What ends up in the jar: the Java code and the resources it needs.

**What goes here.** java holds classes. resources holds everything that is not Java: settings, SQL, web pages.

**What we win.** Code and non-code are apart, so a setting or a page changes without touching a class.

## `src/main/java/com/wms/warehouse/`

The app itself, split by job: a request comes in at the controller, the service applies the rules, the repository talks to the database. The other folders hold the shapes they pass around.

**What goes here.** Ask what the class does. Answers HTTP: controller. Holds a rule: service. Reads or writes a table: repository. Is a table: entity. Is a request or an answer: dto. Runs on a clock: job. Sets up Spring: config.

**What we win.** You always know where to look and where a new class goes. A change in one layer does not spread to the others.

## `src/main/java/com/wms/warehouse/config/`

Set-up code: classes that tell Spring how to behave. Here: who may call what.

**What goes here.** A class goes here if it configures the app and holds no business rule.

**What we win.** Cross-cutting decisions such as security are written once, not repeated in every controller.

## `src/main/java/com/wms/warehouse/controller/`

The web face of the app. Each class gives one resource its addresses, checks the input and hands the work to a service.

**What goes here.** No rules and no database calls here. A controller method is a few lines: check, call the service, answer.

**What we win.** The rules do not depend on HTTP. The same service works from the web app, a test or the worker.

## `src/main/java/com/wms/warehouse/dto/`

The shapes that cross the API: what a client sends (Request) and what it gets back (Response).

**What goes here.** Requests carry the input rules. Responses carry only what the client may see. No entity is ever sent out.

**What we win.** The API and the database can change apart from each other, and nothing leaks by accident.

## `src/main/java/com/wms/warehouse/entity/`

The tables as classes: one class per table, one object per row.

**What goes here.** Only the shape of the data and its relations. No rules that need other tables.

**What we win.** The database shape is written in one place and matches the migration files.

## `src/main/java/com/wms/warehouse/exception/`

How errors become answers: the named errors, the one handler that catches them all, and the shape of an error answer.

**What goes here.** A new kind of error gets a line in the handler, not a try and catch in a controller.

**What we win.** Every error looks the same to the client, and no failure reaches the user as a raw server error.

## `src/main/java/com/wms/warehouse/job/`

Work that a clock starts, not a request. Here: the low-stock check.

**What goes here.** A class goes here if nobody calls it and it runs on a timer.

**What we win.** Slow work stays out of the request, and it can be switched off on one copy of the app.

## `src/main/java/com/wms/warehouse/mapper/`

Classes that copy fields from one shape to another.

**What goes here.** Only copying. No rules, no database.

**What we win.** Services stay about rules.

## `src/main/java/com/wms/warehouse/repository/`

The doors to the database: one interface per table. Spring writes the common queries, the special ones are declared here.

**What goes here.** Every query lives here. A service never builds SQL.

**What we win.** A query is changed in one place, and the stock fix is one statement in one file.

## `src/main/java/com/wms/warehouse/service/`

The business rules: what an order is, when stock may be taken, what happens on cancel. Transactions start here.

**What goes here.** A rule goes here, once. No HTTP types, no SQL.

**What we win.** Rules can be tested without a web server, and there is one place to read to learn how the warehouse works.

## `src/main/resources/`

Everything the app needs that is not Java: its settings, the SQL that builds the tables, and the web pages.

**What goes here.** Settings in application.properties, SQL in db/migration, pages in static.

**What we win.** These change without recompiling a class, and each has one known place.

## `src/main/resources/db/migration/`

The history of the database: numbered SQL files that Flyway runs once each, in order.

**What goes here.** A table change is always a new file with the next number. A file that ran is never edited.

**What we win.** Any machine gets the same tables, and you can read how the database got to where it is.

## `src/main/resources/static/`

The web app: plain pages and one script, served by the app as they are.

**What goes here.** Only what the browser loads. The pages call the API and hold no rule.

**What we win.** The screen can be rewritten or moved without touching the Java code.

## `src/test/java/com/wms/warehouse/`

The tests: code that runs the app and checks that the rules hold. It is never shipped.

**What goes here.** One test class per set of rules, with test names that say the rule.

**What we win.** A red test names the rule that broke, and CI runs them all on every push.

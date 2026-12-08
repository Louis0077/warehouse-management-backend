# The plan: 15 steps

Do one step at a time, in this order. A step is done only when its proof works and you can explain it without help.

## Start

### Step 1. Run it with one command

- **Do:** Write a Dockerfile for the app and a docker-compose.yml with two services: the app and PostgreSQL. Add a README that says how to start it.
- **Proof:** Run docker compose up, then open http://localhost:8080/api/v1/health in the browser. It answers.
- **Explain:** What an image is, what a container is, and why the database needs a volume.

## The bug

### Step 2. See the bug yourself

- **Do:** Write one test that creates a product with 10 units, then sends 20 orders for 1 unit at the same moment, using threads.
- **Proof:** The test shows server errors (status 500) for some orders. Keep the output.
- **Explain:** What the version column on the inventory table does, and why the loser gets an error.

### Step 3. Fix the bug

- **Do:** Take stock with one database statement: lower the quantity only if enough is left. If no row changed, answer 409 with the message Insufficient stock.
- **Proof:** The same test now shows exactly 10 orders placed, 10 refused with 409, and zero server errors.
- **Explain:** Why one statement is safe when two orders arrive together, and what 409 means.

## Make it safe

### Step 4. Clear answers, never a server error

- **Do:** A duplicate SKU, deleting a product that still has stock, and two people changing the same order all answer 409 with a plain message. Check the input on product update. Add paging to every list.
- **Proof:** Try each bad request in the browser or with curl. Each one returns a plain message and the right status code.
- **Explain:** The difference between 400, 404, 409 and 500.

### Step 5. Record every database change

- **Do:** Add Flyway. The first migration file creates the five tables. Change the setting ddl-auto from update to validate.
- **Proof:** Delete the database, start again, and the tables come back from the migration file alone.
- **Explain:** Why a live system must never have its tables changed by guesswork.

### Step 6. Tests and a CI pipeline

- **Do:** Write tests for the order rules (create, complete, cancel gives stock back) against a real PostgreSQL in a container. Add a GitHub Actions file that runs the tests on every push.
- **Proof:** Break the cancel rule on purpose. The pipeline turns red. Fix it. The pipeline turns green.
- **Explain:** Why tests are what make it safe to accept code that an AI wrote.

### Step 7. Sign-in and roles

- **Do:** Add Spring Security with the simplest sign-in (HTTP Basic). Users live in a table with hashed passwords. Three roles: admin, staff, read-only.
- **Proof:** Sign in as the read-only user and try to remove stock. The answer is 403.
- **Explain:** Where the password is checked, what a hash is, and the difference between 401 and 403.

## Events

### Step 8. Event tracking

- **Do:** Add an events table. Every order and every stock change writes one row there (what, which product, how many, who, when), in the same transaction as the change. Add a route that lists the newest events.
- **Proof:** Place an order, then open the events route in the browser. The order and the stock change are there.
- **Explain:** Why the event is saved in the same transaction as the change.

### Step 9. Background worker

- **Do:** Add one scheduled job that runs every few seconds. It reads the new events and, when stock falls under a limit, writes a low-stock alert.
- **Proof:** Order until stock is under the limit. A low-stock alert shows in the events list within seconds.
- **Explain:** Why slow work runs outside the request, and how the job knows which events are new.

### Step 10. Redis for two jobs

- **Do:** Add Redis to the compose file. Job one: the same order sent twice with the same request key makes one order. Job two: the product list is cached for a short time.
- **Proof:** Send the same order request twice. One order exists. Stop Redis and say what happens.
- **Explain:** Why these two jobs fit Redis, and why the stock rule stays in the database.

## Screen and AI tools

### Step 11. A web app with an events dashboard

- **Do:** Two plain HTML pages with a little JavaScript, served by the app itself: one for stock and orders, one that shows the events and refreshes every few seconds. No framework.
- **Proof:** Open it in the browser, sign in, place an order, and watch it show on the events page.
- **Explain:** How the page calls the API, and where the sign-in happens.

### Step 12. A small MCP server with a skill

- **Do:** A small Python program with three read-only tools that call the API: list stock, find a product, list orders. With it: a skill file that says when and how to use the tools, and a guide with example questions.
- **Proof:** From Codex or Claude, ask how many units of one SKU are in one warehouse. The number matches the web app.
- **Explain:** What MCP is in two sentences, and why the tools are read-only.

### Step 13. A second MCP server for the event log

- **Do:** The same pattern again with two tools: newest events, and events for one product.
- **Proof:** From Codex or Claude, ask what happened to one SKU today. The answer matches the events page.
- **Explain:** Why it goes through the API and not straight to the database.

## Run it like production

### Step 14. A front door and a second copy

- **Do:** Add Caddy to the compose file. It gives one HTTPS address and sends requests to two copies of the app. The background job runs in one copy only.
- **Proof:** Open the HTTPS address in the browser. Stop one copy: the site still works. Run the 20 orders test through the front door: still exactly 10.
- **Explain:** What HTTPS protects, and why the stock rule still holds with two copies.

### Step 15. Secrets and monitoring

- **Do:** Move every password into a .env file that is not in git, with a .env.example next to it. Turn on Spring Actuator for health and metrics, and count orders placed and orders refused.
- **Proof:** Search the repository: no password is in it. Open the health and metrics addresses in the browser and find the two counters.
- **Explain:** Where each secret lives and who can read it, and how to tell from the metrics that something is wrong.

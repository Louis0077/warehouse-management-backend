"use strict";

const byId = (id) => document.getElementById(id);
const pageError = byId("page-error");

async function api(path, options = {}) {
    const response = await fetch("/api/v1" + path, options);
    if (response.status === 401) {
        window.location.assign("/login");
        throw new Error("Please sign in again.");
    }
    if (!response.ok) {
        const error = await response.json().catch(() => null);
        const fallback = response.status === 403 ? "Your role does not allow this action." : "Request failed.";
        throw new Error(error?.message || fallback);
    }
    return response.json();
}

function showMessage(element, message, error = false) {
    element.textContent = message;
    element.className = "notice" + (error ? " error" : "");
    element.hidden = false;
}

function rowWithCells(values) {
    const row = document.createElement("tr");
    for (const value of values) {
        row.insertCell().textContent = value;
    }
    return row;
}

async function csrfHeaders() {
    const csrf = await api("/csrf");
    return { [csrf.headerName]: csrf.token };
}

byId("sign-out").addEventListener("click", async () => {
    try {
        const response = await fetch("/logout", { method: "POST", headers: await csrfHeaders() });
        if (!response.ok) throw new Error("Could not sign out.");
        window.location.assign("/login?logout");
    } catch (error) {
        showMessage(pageError, error.message, true);
    }
});

if (document.body.dataset.page === "stock") {
    const form = byId("order-form");
    const selection = byId("stock-item");
    const submit = byId("submit-order");
    const status = byId("order-status");
    const previous = byId("previous-stock");
    const next = byId("next-stock");
    const pageSize = 10;
    let page = 0;
    let rows = [];
    let lastAttempt;

    async function loadStock(targetPage = page) {
        try {
            const results = await api("/inventory?page=" + targetPage + "&size=" + pageSize);
            if (targetPage > page && results.length === 0) {
                next.disabled = true;
                return;
            }
            const selectedItem = selection.value ? rows[Number(selection.value)] : null;
            rows = results;
            page = targetPage;
            selection.replaceChildren(new Option("Select a product and warehouse", ""));
            byId("stock-rows").replaceChildren(...rows.map((entry, index) => {
                const option = new Option(entry.productName + " · " + entry.warehouseName, String(index));
                option.dataset.inventoryId = entry.id;
                selection.add(option);
                const row = rowWithCells([entry.productName, entry.warehouseName, entry.quantity]);
                row.cells[2].className = "number";
                const choose = document.createElement("button");
                choose.type = "button";
                choose.className = "secondary";
                choose.textContent = "Select";
                choose.setAttribute("aria-label", "Select " + entry.productName + " at " + entry.warehouseName);
                choose.addEventListener("click", () => {
                    selection.value = String(index);
                    byId("customer").focus();
                });
                row.insertCell().append(choose);
                return row;
            }));
            if (targetPage === Number(byId("stock-page").dataset.page)) {
                const selectedOption = Array.from(selection.options)
                    .find((option) => option.dataset.inventoryId === String(selectedItem?.id));
                if (selectedOption) selection.value = selectedOption.value;
            }
            byId("stock-page").dataset.page = String(page);
            byId("stock-page").textContent = "Page " + (page + 1);
            byId("stock-status").textContent = rows.length ? "" : "No stock is recorded yet.";
            byId("stock-status").hidden = rows.length > 0;
            previous.disabled = page === 0;
            next.disabled = rows.length < pageSize;
            submit.disabled = rows.length === 0;
            pageError.hidden = true;
        } catch (error) {
            showMessage(pageError, error.message, true);
        }
    }

    byId("refresh-stock").addEventListener("click", () => loadStock());
    previous.addEventListener("click", () => loadStock(page - 1));
    next.addEventListener("click", () => loadStock(page + 1));
    form.addEventListener("submit", async (event) => {
        event.preventDefault();
        const item = rows[Number(selection.value)];
        if (!selection.value || !item) return;
        const body = JSON.stringify({
            warehouseId: item.warehouseId,
            customerName: byId("customer").value,
            items: [{ productId: item.productId, quantity: byId("quantity").valueAsNumber }]
        });
        if (lastAttempt?.body !== body) lastAttempt = { body, key: crypto.randomUUID() };
        submit.disabled = true;
        status.hidden = true;
        try {
            const order = await api("/orders", {
                method: "POST",
                headers: { ...await csrfHeaders(), "Content-Type": "application/json", "Idempotency-Key": lastAttempt.key },
                body
            });
            lastAttempt = undefined;
            showMessage(status, "Order #" + order.id + " was placed.");
            await loadStock();
        } catch (error) {
            showMessage(status, error.message, true);
        } finally {
            submit.disabled = rows.length === 0;
        }
    });

    loadStock();
} else {
    const eventTypes = {
        ORDER_PLACED: "Order placed",
        ORDER_COMPLETED: "Order completed",
        ORDER_CANCELLED: "Order cancelled",
        STOCK_ADDED: "Stock added",
        STOCK_REMOVED: "Stock removed",
        LOW_STOCK: "Low stock"
    };

    async function loadEvents() {
        try {
            const events = await api("/events?size=50");
            byId("event-rows").replaceChildren(...events.map((event) => {
                const row = rowWithCells([eventTypes[event.type] || event.type, event.productId,
                    event.quantity, event.username, new Date(event.createdAt).toLocaleString()]);
                row.cells[2].className = "number";
                row.classList.toggle("low-stock", event.type === "LOW_STOCK");
                return row;
            }));
            byId("empty-events").hidden = events.length > 0;
            byId("events-status").textContent = "Updated " + new Date().toLocaleTimeString();
            pageError.hidden = true;
        } catch (error) {
            showMessage(pageError, error.message, true);
        } finally {
            window.setTimeout(loadEvents, 5000);
        }
    }

    loadEvents();
}

"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useMemo, useState } from "react";
import {
  adminApi,
  ApiError,
  type Machine,
  type OutboxEvent,
  type Product,
  type PurchaseRecord,
} from "@/lib/api";

const CASH_DENOMINATIONS = [5, 10, 20, 50, 100] as const;

export function AdminConsole() {
  const [machines, setMachines] = useState<Machine[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [purchases, setPurchases] = useState<PurchaseRecord[]>([]);
  const [outbox, setOutbox] = useState<OutboxEvent[]>([]);
  const [selectedMachineId, setSelectedMachineId] = useState<string | null>(null);
  const [pending, setPending] = useState("load");
  const [notice, setNotice] = useState("Loading operational data…");
  const [error, setError] = useState<string | null>(null);

  const selectedMachine = useMemo(
    () => machines.find((machine) => machine.id === selectedMachineId) ?? machines[0] ?? null,
    [machines, selectedMachineId],
  );

  const productById = useMemo(
    () => new Map(products.map((product) => [product.id, product])),
    [products],
  );

  const load = useCallback(async (preferredMachineId?: string) => {
    const [nextMachines, nextProducts, nextOutbox] = await Promise.all([
      adminApi.machines(),
      adminApi.products(),
      adminApi.outbox(),
    ]);
    const machine =
      nextMachines.find((item) => item.id === preferredMachineId) ?? nextMachines[0] ?? null;
    const nextPurchases = machine ? await adminApi.purchases(machine.id) : [];
    return { nextMachines, nextProducts, nextOutbox, nextPurchases, machine };
  }, []);

  const applyData = useCallback((data: Awaited<ReturnType<typeof load>>) => {
    setMachines(data.nextMachines);
    setProducts(data.nextProducts);
    setOutbox(data.nextOutbox);
    setPurchases(data.nextPurchases);
    setSelectedMachineId(data.machine?.id ?? null);
  }, []);

  useEffect(() => {
    let active = true;
    load()
      .then((data) => {
        if (!active) return;
        applyData(data);
        setNotice("Operational data is current.");
      })
      .catch((caught: unknown) => {
        if (active) setError(errorMessage(caught));
      })
      .finally(() => {
        if (active) setPending("");
      });
    return () => {
      active = false;
    };
  }, [applyData, load]);

  const refresh = async (message: string, machineId = selectedMachine?.id) => {
    const data = await load(machineId);
    applyData(data);
    setNotice(message);
  };

  const run = async (action: string, operation: () => Promise<void>) => {
    setPending(action);
    setError(null);
    try {
      await operation();
    } catch (caught: unknown) {
      setError(errorMessage(caught));
    } finally {
      setPending("");
    }
  };

  const chooseMachine = (machine: Machine) => {
    void run("machine", async () => {
      setSelectedMachineId(machine.id);
      setPurchases(await adminApi.purchases(machine.id));
      setNotice(`${machine.serialNumber} selected.`);
    });
  };

  const refillSlot = (slotCode: string, amount: number) => {
    if (!selectedMachine) return;
    void run(`slot-${slotCode}`, async () => {
      await adminApi.refillSlot(selectedMachine.id, slotCode, amount);
      await refresh(`${slotCode} refilled by ${amount}.`, selectedMachine.id);
    });
  };

  const refillCash = (denomination: number, amount: number) => {
    if (!selectedMachine) return;
    void run(`cash-${denomination}`, async () => {
      await adminApi.refillCash(selectedMachine.id, denomination, amount);
      await refresh(`${denomination} UNIT cash inventory refilled by ${amount}.`, selectedMachine.id);
    });
  };

  const createProduct = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const name = String(data.get("name") ?? "");
    const price = Number(data.get("price"));
    void run("product", async () => {
      await adminApi.createProduct(name, price);
      form.reset();
      await refresh(`${name} added to the catalog. Assign it in Slot setup to make it purchasable.`);
    });
  };

  const createSlot = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!selectedMachine) return;
    const form = event.currentTarget;
    const data = new FormData(form);
    const code = String(data.get("code") ?? "");
    const productId = String(data.get("productId") ?? "") || null;
    const quantity = Number(data.get("quantity"));
    void run("create-slot", async () => {
      await adminApi.createSlot(selectedMachine.id, code, productId, quantity);
      form.reset();
      await refresh(`${code.toUpperCase()} slot created.`, selectedMachine.id);
    });
  };

  const configureSlot = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!selectedMachine) return;
    const data = new FormData(event.currentTarget);
    const slotCode = String(data.get("slotCode") ?? "");
    const productId = String(data.get("productId") ?? "");
    const quantity = Number(data.get("quantity"));
    void run("configure-slot", async () => {
      await adminApi.assignSlotProduct(selectedMachine.id, slotCode, productId, quantity);
      await refresh(`${slotCode} now contains ${productById.get(productId)?.name ?? "the selected product"}.`, selectedMachine.id);
    });
  };

  const clearSlot = (slotCode: string) => {
    if (!selectedMachine) return;
    if (!window.confirm(`Clear ${slotCode}? Its current product and stock will be removed.`)) return;
    void run("clear-slot", async () => {
      await adminApi.clearSlotProduct(selectedMachine.id, slotCode);
      await refresh(`${slotCode} is now empty.`, selectedMachine.id);
    });
  };

  const deleteSlot = (slotCode: string) => {
    if (!selectedMachine) return;
    if (!window.confirm(`Delete slot ${slotCode}? This cannot be undone.`)) return;
    void run("delete-slot", async () => {
      await adminApi.deleteSlot(selectedMachine.id, slotCode);
      await refresh(`${slotCode} deleted.`, selectedMachine.id);
    });
  };

  const busy = pending !== "";
  const totalStock = selectedMachine?.slots.reduce((sum, slot) => sum + slot.quantity, 0) ?? 0;
  const totalCash = selectedMachine
    ? Object.entries(selectedMachine.cashInventory).reduce(
        (sum, [denomination, quantity]) => sum + Number(denomination) * quantity,
        0,
      )
    : 0;

  return (
    <main className="admin-page" id="main-content">
      <header className="admin-header">
        <div>
          <Link className="wordmark" href="/">Vendora</Link>
          <p className="eyebrow">Operations console</p>
        </div>
        <div className="admin-actions">
          <Link href={`/vending/${selectedMachine?.serialNumber ?? "VM-001"}`}>Customer view</Link>
          <button disabled={busy} onClick={() => void run("refresh", () => refresh("Data refreshed."))}>
            {pending === "refresh" ? "Refreshing…" : "Refresh data"}
          </button>
        </div>
      </header>

      <section className="admin-title">
        <div>
          <p className="eyebrow">Live overview</p>
          <h1>Quiet control.</h1>
        </div>
        <div className="admin-notice" role="status" aria-live="polite">
          <span>{error ? "Attention" : "System"}</span>
          <p>{error ?? notice}</p>
        </div>
      </section>

      <section className="metric-grid" aria-label="Machine summary">
        <Metric label="Machines" value={machines.length} detail={`${machines.filter((item) => item.status === "ACTIVE").length} active`} />
        <Metric label="Selected stock" value={totalStock} detail="units across slots" />
        <Metric label="Cash value" value={totalCash} detail="UNIT in inventory" />
        <Metric label="Outbox" value={outbox.length} detail={`${outbox.filter((item) => item.status === "PENDING").length} pending`} />
      </section>

      <section className="admin-grid">
        <div className="admin-card machine-list-card">
          <SectionTitle index="01" title="Machines" subtitle="Select a machine to inspect" />
          <div className="machine-list">
            {machines.map((machine) => (
              <button
                aria-pressed={machine.id === selectedMachine?.id}
                className={machine.id === selectedMachine?.id ? "selected" : ""}
                key={machine.id}
                onClick={() => chooseMachine(machine)}
              >
                <span className={`status-dot status-${machine.status.toLowerCase()}`} />
                <strong>{machine.serialNumber}</strong>
                <small>v{machine.version}</small>
              </button>
            ))}
          </div>
          {selectedMachine?.currentTransaction && (
            <div className="active-transaction">
              <span>Current transaction</span>
              <strong>{selectedMachine.currentTransaction.status}</strong>
              <small>{selectedMachine.currentTransaction.balance.amount} UNIT balance</small>
            </div>
          )}
        </div>

        <div className="admin-card inventory-card">
          <SectionTitle index="02" title="Slots" subtitle="Product inventory by position" />
          <div className="slot-management">
            <form className="slot-form" onSubmit={configureSlot}>
              <strong>Assign or replace product</strong>
              <label>Slot<select name="slotCode" required>{selectedMachine?.slots.toSorted((a, b) => a.code.localeCompare(b.code)).map((slot) => <option key={slot.id} value={slot.code}>{slot.code}</option>)}</select></label>
              <label>Product<select name="productId" required>{products.filter((product) => product.active).map((product) => <option key={product.id} value={product.id}>{product.name}</option>)}</select></label>
              <label>Stock<input defaultValue="10" min="0" name="quantity" required type="number" /></label>
              <button disabled={busy || !selectedMachine?.slots.length || !products.length} type="submit">Assign product</button>
            </form>
            <form className="slot-form" onSubmit={createSlot}>
              <strong>Create a new slot</strong>
              <label>Code<input maxLength={20} name="code" pattern="[A-Za-z0-9-]+" placeholder="C1" required /></label>
              <label>Product<select name="productId"><option value="">Leave empty</option>{products.filter((product) => product.active).map((product) => <option key={product.id} value={product.id}>{product.name}</option>)}</select></label>
              <label>Stock<input defaultValue="0" min="0" name="quantity" required type="number" /></label>
              <button disabled={busy || !selectedMachine} type="submit">Create slot</button>
            </form>
          </div>
          <div className="table-wrap">
            <table>
              <thead><tr><th>Slot</th><th>Product</th><th>Stock</th><th>Refill</th><th>Actions</th></tr></thead>
              <tbody>
                {selectedMachine?.slots.toSorted((a, b) => a.code.localeCompare(b.code)).map((slot) => (
                  <tr key={slot.id}>
                    <td><span className="table-code">{slot.code}</span></td>
                    <td>{slot.productId ? productById.get(slot.productId)?.name ?? "Unknown product" : <span className="empty-slot">Empty</span>}</td>
                    <td><strong>{slot.quantity}</strong></td>
                    <td><QuickRefill disabled={busy || !slot.productId} label={`Refill ${slot.code}`} onSubmit={(amount) => refillSlot(slot.code, amount)} /></td>
                    <td><div className="slot-actions"><button disabled={busy || !slot.productId} onClick={() => clearSlot(slot.code)} type="button">Clear</button><button className="danger" disabled={busy} onClick={() => deleteSlot(slot.code)} type="button">Delete</button></div></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>

        <div className="admin-card cash-card">
          <SectionTitle index="03" title="Cash inventory" subtitle="Counts by denomination" />
          <div className="cash-grid">
            {CASH_DENOMINATIONS.map((denomination) => (
              <div className="cash-item" key={denomination}>
                <span>{denomination} UNIT</span>
                <strong>{selectedMachine?.cashInventory[String(denomination)] ?? 0}</strong>
                <QuickRefill disabled={busy} label={`Refill ${denomination} UNIT cash`} onSubmit={(amount) => refillCash(denomination, amount)} />
              </div>
            ))}
          </div>
        </div>

        <div className="admin-card product-card-admin">
          <SectionTitle index="04" title="Products" subtitle={`${products.length} catalog items`} />
          <form className="create-product" onSubmit={createProduct}>
            <label>Product name<input name="name" placeholder="Sparkling Water" required /></label>
            <label>Price (UNIT)<input min="1" name="price" placeholder="30" required type="number" /></label>
            <button disabled={busy} type="submit">{pending === "product" ? "Adding…" : "Add product"}</button>
          </form>
          <ul className="catalog-list">
            {products.map((product) => (
              <li key={product.id}>
                <span><b>{product.name}</b><small>{selectedMachine?.slots.filter((slot) => slot.productId === product.id).length ?? 0} slot(s)</small></span>
                <strong>{product.price.amount} UNIT</strong>
              </li>
            ))}
          </ul>
        </div>

        <div className="admin-card purchase-card">
          <SectionTitle index="05" title="Purchases" subtitle="Immutable price snapshots" />
          <Timeline empty="No purchases recorded for this machine." items={purchases.map((purchase) => ({
            id: purchase.id,
            title: purchase.productName,
            meta: `${purchase.unitPrice.amount} UNIT · change ${purchase.changeAmount.amount}`,
            timestamp: purchase.createdAt,
            status: "COMPLETED",
          }))} />
        </div>

        <div className="admin-card outbox-card">
          <SectionTitle index="06" title="Outbox events" subtitle="Reliable event publication queue" />
          <Timeline empty="No domain events recorded yet." items={outbox.slice(0, 30).map((event) => ({
            id: event.id,
            title: event.eventType,
            meta: `retry ${event.retryCount}`,
            timestamp: event.createdAt,
            status: event.status,
          }))} />
        </div>
      </section>
    </main>
  );
}

function Metric({ label, value, detail }: { label: string; value: number; detail: string }) {
  return <article className="metric"><span>{label}</span><strong>{value}</strong><small>{detail}</small></article>;
}

function SectionTitle({ index, title, subtitle }: { index: string; title: string; subtitle: string }) {
  return <header className="card-title"><span>{index}</span><div><h2>{title}</h2><p>{subtitle}</p></div></header>;
}

function QuickRefill({ disabled, label, onSubmit }: { disabled: boolean; label: string; onSubmit: (amount: number) => void }) {
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const amount = Number(new FormData(event.currentTarget).get("amount"));
    onSubmit(amount);
  };
  return <form className="quick-refill" onSubmit={submit}><input aria-label={`${label} amount`} defaultValue="5" min="1" name="amount" type="number" /><button aria-label={label} disabled={disabled} type="submit">+</button></form>;
}

function Timeline({ items, empty }: { items: Array<{ id: string; title: string; meta: string; timestamp: string; status: string }>; empty: string }) {
  if (items.length === 0) return <p className="empty-state">{empty}</p>;
  return <ul className="timeline">{items.map((item) => <li key={item.id}><span className={`event-mark event-${item.status.toLowerCase()}`} /><div><strong>{item.title}</strong><small>{item.meta}</small></div><time dateTime={item.timestamp}>{new Intl.DateTimeFormat("en", { month: "short", day: "numeric", hour: "2-digit", minute: "2-digit" }).format(new Date(item.timestamp))}</time></li>)}</ul>;
}

function errorMessage(caught: unknown) {
  if (caught instanceof ApiError) return caught.code ? `${caught.message} (${caught.code})` : caught.message;
  return "Operational data could not be loaded. Check the backend connection.";
}

"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import {
  ApiError,
  type AvailableProduct,
  type Machine,
  type Purchase,
  type Refund,
  type Transaction,
  vendingApi,
} from "@/lib/api";

const DENOMINATIONS = [5, 10, 20, 50, 100] as const;

type Props = {
  machineId: string;
};

export function VendingExperience({ machineId }: Props) {
  const [machine, setMachine] = useState<Machine | null>(null);
  const [products, setProducts] = useState<AvailableProduct[]>([]);
  const [transaction, setTransaction] = useState<Transaction | null>(null);
  const [purchase, setPurchase] = useState<Purchase | null>(null);
  const [refund, setRefund] = useState<Refund | null>(null);
  const [notice, setNotice] = useState("Loading machine…");
  const [error, setError] = useState<string | null>(null);
  const [pendingAction, setPendingAction] = useState<string | null>("load");

  const fetchMachine = useCallback(async () => {
    const [nextMachine, nextProducts] = await Promise.all([
      vendingApi.machine(machineId),
      vendingApi.products(machineId),
    ]);
    return { nextMachine, nextProducts };
  }, [machineId]);

  useEffect(() => {
    let active = true;
    fetchMachine()
      .then(({ nextMachine, nextProducts }) => {
        if (!active) return;
        setMachine(nextMachine);
        setProducts(nextProducts);
        setTransaction(nextMachine.currentTransaction);
        setNotice("Machine ready. Start a transaction to buy.");
      })
      .catch((caught: unknown) => {
        if (active) setError(errorMessage(caught));
      })
      .finally(() => {
        if (active) setPendingAction(null);
      });
    return () => {
      active = false;
    };
  }, [fetchMachine]);

  const run = async (label: string, operation: () => Promise<void>) => {
    setPendingAction(label);
    setError(null);
    try {
      await operation();
    } catch (caught: unknown) {
      setError(errorMessage(caught));
    } finally {
      setPendingAction(null);
    }
  };

  const start = () =>
    run("start", async () => {
      const started = await vendingApi.startTransaction(machineId);
      setTransaction(started);
      setPurchase(null);
      setRefund(null);
      setNotice("Transaction active. Insert money, then choose a product.");
    });

  const insertMoney = (denomination: number) => {
    if (!transaction) return;
    void run(`money-${denomination}`, async () => {
      const updated = await vendingApi.insertMoney(
        machineId,
        transaction.id,
        denomination,
        crypto.randomUUID(),
      );
      setTransaction(updated);
      setNotice(`${denomination} UNIT accepted.`);
    });
  };

  const selectProduct = (product: AvailableProduct) => {
    if (!transaction) return;
    void run(`slot-${product.slotCode}`, async () => {
      const result = await vendingApi.selectProduct(
        machineId,
        transaction.id,
        product.slotCode,
      );
      setPurchase(result);
      setRefund(null);
      setTransaction((current) =>
        current ? { ...current, status: "COMPLETED", completedAt: result.completedAt } : current,
      );
      setNotice(`${result.productName} dispensed.`);
      const { nextMachine, nextProducts } = await fetchMachine();
      setMachine(nextMachine);
      setProducts(nextProducts);
      setTransaction(nextMachine.currentTransaction);
    });
  };

  const refundTransaction = () => {
    if (!transaction) return;
    void run("refund", async () => {
      const result = await vendingApi.refund(
        machineId,
        transaction.id,
        crypto.randomUUID(),
      );
      setRefund(result);
      setPurchase(null);
      setTransaction((current) =>
        current ? { ...current, status: "REFUNDED", refundedAt: result.refundedAt } : current,
      );
      setNotice(`${result.total.amount} UNIT refunded.`);
    });
  };

  const activeTransaction = transaction?.status === "ACTIVE";
  const busy = pendingAction !== null;

  return (
    <main className="vending-page" id="main-content">
      <header className="machine-header">
        <div>
          <Link className="wordmark" href="/">
            Vendora
          </Link>
          <p className="machine-id">Machine / {machine?.serialNumber ?? machineId}</p>
        </div>
        <div className="status-stack">
          <span className={`status-dot status-${machine?.status?.toLowerCase() ?? "loading"}`} />
          <span>{machine?.status ?? "CONNECTING"}</span>
        </div>
      </header>

      <section className="vending-layout">
        <div className="product-section">
          <div className="section-heading">
            <div>
              <p className="eyebrow">Choose a product</p>
              <h1>Fresh picks.</h1>
            </div>
            <span>{products.filter((item) => item.available).length} available</span>
          </div>

          <div className="product-grid" aria-busy={pendingAction === "load"}>
            {products
              .toSorted((left, right) => left.slotCode.localeCompare(right.slotCode))
              .map((item, index) => (
              <button
                className="product-card"
                disabled={!activeTransaction || !item.available || busy}
                key={item.slotCode}
                onClick={() => selectProduct(item)}
                type="button"
              >
                <span className="slot-code">{item.slotCode}</span>
                <span className={`product-orb orb-${(index % 5) + 1}`} aria-hidden="true">
                  {item.product.name.slice(0, 1)}
                </span>
                <span className="product-name">{item.product.name}</span>
                <span className="product-meta">
                  <strong>{item.product.price.amount} UNIT</strong>
                  <span>{item.quantity > 0 ? `${item.quantity} left` : "Sold out"}</span>
                </span>
              </button>
              ))}
          </div>
        </div>

        <aside className="control-panel" aria-label="Transaction controls">
          <div className="balance-panel">
            <span>Current balance</span>
            <strong>{transaction?.balance.amount ?? 0}</strong>
            <small>UNIT</small>
          </div>

          <div className="transaction-meta">
            <span>Transaction</span>
            <strong>{transaction?.status ?? "NOT STARTED"}</strong>
          </div>

          {!activeTransaction ? (
            <button className="primary-action" disabled={busy || machine?.status !== "ACTIVE"} onClick={start}>
              {pendingAction === "start" ? "Starting…" : "Start purchase"}
            </button>
          ) : (
            <>
              <fieldset className="money-controls" disabled={busy}>
                <legend>Insert money</legend>
                <div>
                  {DENOMINATIONS.map((denomination) => (
                    <button
                      aria-label={`Insert ${denomination} UNIT`}
                      key={denomination}
                      onClick={() => insertMoney(denomination)}
                      type="button"
                    >
                      {denomination}
                    </button>
                  ))}
                </div>
              </fieldset>
              <button className="refund-action" disabled={busy} onClick={refundTransaction} type="button">
                {pendingAction === "refund" ? "Refunding…" : "Refund money"}
              </button>
            </>
          )}

          <div className="machine-message" role="status" aria-live="polite">
            <span className="message-label">Machine says</span>
            <p>{error ?? notice}</p>
            {error && <small>Check your balance and machine state, then try again.</small>}
          </div>

          {purchase && (
            <ResultPanel
              title={`${purchase.productName} dispensed`}
              total={purchase.changeTotal.amount}
              breakdown={purchase.change}
            />
          )}
          {refund && (
            <ResultPanel
              title="Money returned"
              total={refund.total.amount}
              denominations={refund.returnedDenominations}
            />
          )}
        </aside>
      </section>
    </main>
  );
}

function ResultPanel({
  title,
  total,
  breakdown,
  denominations,
}: {
  title: string;
  total: number;
  breakdown?: Record<string, number>;
  denominations?: number[];
}) {
  const returned = breakdown
    ? Object.entries(breakdown).map(([denomination, quantity]) => `${denomination} × ${quantity}`)
    : denominations?.map((denomination) => `${denomination} × 1`) ?? [];

  return (
    <div className="result-panel">
      <p className="eyebrow">Complete</p>
      <strong>{title}</strong>
      <span>{total} UNIT returned</span>
      {returned.length > 0 && <small>{returned.join(" · ")}</small>}
    </div>
  );
}

function errorMessage(caught: unknown) {
  if (caught instanceof ApiError) {
    return caught.code ? `${caught.message} (${caught.code})` : caught.message;
  }
  return "The machine could not be reached. Please try again.";
}

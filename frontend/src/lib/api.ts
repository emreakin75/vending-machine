export type Money = {
  amount: number;
  currency: string;
};

export type Transaction = {
  id: string;
  status: "ACTIVE" | "COMPLETED" | "REFUNDED" | "EXPIRED";
  balance: Money;
  insertedMoney: number[];
  startedAt: string;
  completedAt: string | null;
  refundedAt: string | null;
  expiredAt: string | null;
};

export type Machine = {
  id: string;
  serialNumber: string;
  status: "ACTIVE" | "INACTIVE";
  version: number;
  slots: Slot[];
  cashInventory: Record<string, number>;
  currentTransaction: Transaction | null;
};

export type Slot = {
  id: string;
  code: string;
  productId: string | null;
  quantity: number;
  available: boolean;
};

export type Product = {
  id: string;
  name: string;
  price: Money;
  active: boolean;
};

export type AvailableProduct = {
  slotCode: string;
  quantity: number;
  available: boolean;
  product: Product;
};

export type Purchase = {
  transactionId: string;
  productId: string;
  productName: string;
  slotCode: string;
  unitPrice: Money;
  changeTotal: Money;
  change: Record<string, number>;
  completedAt: string;
};

export type Refund = {
  transactionId: string;
  total: Money;
  returnedDenominations: number[];
  refundedAt: string;
};

export type PurchaseRecord = {
  id: string;
  transactionId: string;
  machineId: string;
  productId: string;
  productName: string;
  unitPrice: Money;
  changeAmount: Money;
  createdAt: string;
};

export type OutboxEvent = {
  id: string;
  aggregateId: string;
  eventType: string;
  status: "PENDING" | "PUBLISHED" | "FAILED";
  createdAt: string;
  publishedAt: string | null;
  retryCount: number;
  lastError: string | null;
};

type ProblemDetail = {
  detail?: string;
  title?: string;
  code?: string;
};

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly code?: string,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(`/backend${path}`, {
    ...init,
    headers: {
      Accept: "application/json",
      ...init?.headers,
    },
  });

  if (!response.ok) {
    const problem = (await response.json().catch(() => ({}))) as ProblemDetail;
    throw new ApiError(
      problem.detail ?? problem.title ?? "The vending machine request failed.",
      response.status,
      problem.code,
    );
  }

  return (await response.json()) as T;
}

function jsonBody(body: unknown): Pick<RequestInit, "body" | "headers"> {
  return {
    body: JSON.stringify(body),
    headers: { "Content-Type": "application/json" },
  };
}

export const vendingApi = {
  machine: (machineId: string) =>
    request<Machine>(`/api/v1/machines/${encodeURIComponent(machineId)}`),

  products: (machineId: string) =>
    request<AvailableProduct[]>(
      `/api/v1/machines/${encodeURIComponent(machineId)}/products`,
    ),

  startTransaction: (machineId: string) =>
    request<Transaction>(
      `/api/v1/machines/${encodeURIComponent(machineId)}/transactions`,
      { method: "POST" },
    ),

  insertMoney: (
    machineId: string,
    transactionId: string,
    denomination: number,
    idempotencyKey: string,
  ) =>
    request<Transaction>(
      `/api/v1/machines/${encodeURIComponent(machineId)}/transactions/${transactionId}/money`,
      {
        method: "POST",
        ...jsonBody({ denomination }),
        headers: {
          "Content-Type": "application/json",
          "Idempotency-Key": idempotencyKey,
        },
      },
    ),

  selectProduct: (machineId: string, transactionId: string, slotCode: string) =>
    request<Purchase>(
      `/api/v1/machines/${encodeURIComponent(machineId)}/transactions/${transactionId}/selection`,
      { method: "POST", ...jsonBody({ slotCode }) },
    ),

  refund: (
    machineId: string,
    transactionId: string,
    idempotencyKey: string,
  ) =>
    request<Refund>(
      `/api/v1/machines/${encodeURIComponent(machineId)}/transactions/${transactionId}/refund`,
      {
        method: "POST",
        headers: { "Idempotency-Key": idempotencyKey },
      },
    ),
};

export const adminApi = {
  machines: () => request<Machine[]>("/api/v1/admin/machines"),

  products: () => request<Product[]>("/api/v1/admin/products"),

  purchases: (machineId: string) =>
    request<PurchaseRecord[]>(
      `/api/v1/admin/machines/${encodeURIComponent(machineId)}/purchases`,
    ),

  outbox: () => request<OutboxEvent[]>("/api/v1/admin/outbox"),

  refillSlot: (machineId: string, slotCode: string, amount: number) =>
    request<Machine>(
      `/api/v1/admin/machines/${encodeURIComponent(machineId)}/slots/${encodeURIComponent(slotCode)}/refill`,
      { method: "POST", ...jsonBody({ amount }) },
    ),

  refillCash: (machineId: string, denomination: number, amount: number) =>
    request<Machine>(
      `/api/v1/admin/machines/${encodeURIComponent(machineId)}/cash/refill`,
      { method: "POST", ...jsonBody({ denomination, amount }) },
    ),

  createProduct: (name: string, price: number) =>
    request<Product>("/api/v1/admin/products", {
      method: "POST",
      ...jsonBody({ name, price }),
    }),

  createSlot: (
    machineId: string,
    code: string,
    productId: string | null,
    quantity: number,
  ) =>
    request<Machine>(
      `/api/v1/admin/machines/${encodeURIComponent(machineId)}/slots`,
      { method: "POST", ...jsonBody({ code, productId, quantity }) },
    ),

  assignSlotProduct: (
    machineId: string,
    slotCode: string,
    productId: string,
    quantity: number,
  ) =>
    request<Machine>(
      `/api/v1/admin/machines/${encodeURIComponent(machineId)}/slots/${encodeURIComponent(slotCode)}/product`,
      { method: "PUT", ...jsonBody({ productId, quantity }) },
    ),

  clearSlotProduct: (machineId: string, slotCode: string) =>
    request<Machine>(
      `/api/v1/admin/machines/${encodeURIComponent(machineId)}/slots/${encodeURIComponent(slotCode)}/product`,
      { method: "DELETE" },
    ),

  deleteSlot: (machineId: string, slotCode: string) =>
    request<Machine>(
      `/api/v1/admin/machines/${encodeURIComponent(machineId)}/slots/${encodeURIComponent(slotCode)}`,
      { method: "DELETE" },
    ),
};

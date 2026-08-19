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
  currentTransaction: Transaction | null;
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

import type { Metadata } from "next";
import Link from "next/link";

export const metadata: Metadata = {
  title: "Vending machine",
};

export default async function VendingPage(
  props: PageProps<"/vending/[machineId]">,
) {
  const { machineId } = await props.params;

  return (
    <main className="route-placeholder" id="main-content">
      <section className="placeholder-card">
        <p className="eyebrow">Customer simulation</p>
        <h1>{machineId}</h1>
        <p>
          The customer purchase flow will live here: products, balance, money
          controls, selection results, change, and refund.
        </p>
        <Link className="back-link" href="/">
          ← Back to home
        </Link>
      </section>
    </main>
  );
}

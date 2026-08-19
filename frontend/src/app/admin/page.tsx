import type { Metadata } from "next";
import Link from "next/link";

export const metadata: Metadata = {
  title: "Operations",
};

export default function AdminPage() {
  return (
    <main className="route-placeholder" id="main-content">
      <section className="placeholder-card">
        <p className="eyebrow">Operations console</p>
        <h1>Admin</h1>
        <p>
          Machine health, products, slot stock, cash inventory, purchases, and
          outbox visibility will be assembled here.
        </p>
        <Link className="back-link" href="/">
          ← Back to home
        </Link>
      </section>
    </main>
  );
}

import Link from "next/link";

export default function Home() {
  return (
    <main className="landing" id="main-content">
      <section className="hero" aria-labelledby="welcome-title">
        <p className="eyebrow">Vending, made observable</p>
        <h1 id="welcome-title">Vendora</h1>
        <p className="lede">
          A compact interface for customer purchases and day-to-day machine
          operations.
        </p>
        <nav className="route-cards" aria-label="Application areas">
          <Link className="route-card" href="/vending/VM-001">
            <span className="route-index">01</span>
            <strong>Use the machine</strong>
            <span>Start with the seeded VM-001 inventory.</span>
          </Link>
          <Link className="route-card" href="/admin">
            <span className="route-index">02</span>
            <strong>Open operations</strong>
            <span>Review machines, stock, cash, and events.</span>
          </Link>
        </nav>
      </section>
    </main>
  );
}

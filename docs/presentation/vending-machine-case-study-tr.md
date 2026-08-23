# Vending Machine Case Study — Türkçe Sunum

Bu dosya 20 slaytlık görüşme sunumunun içerik kaynağı ve konuşmacı akışıdır. Sunum kararları, güvenilirlik özelliklerini ve çalışan demo kanıtlarını öne çıkarır; kod ekran görüntülerine dayanmaz.

---

## 1. Problem ve Amaç

**Ana mesaj:** Basit görünen bir satış, stok + para + işlem + olay tutarlılığı problemidir.

- Merkezi backend, birden fazla otomatı machine-scoped API ile yönetir.
- Fiziksel ürün verme ve para kabulü bu vakada domain içinde simüle edilir.
- Hedef: retry ve concurrency altında dahi bir ürünü veya ödemeyi iki kez işlememek.

Konuşmacı notu: Gerçek cihazda kritik operasyonların bağlantı kesintisine dayanıklı bir edge controller üzerinde çalışacağını belirt.

---

## 2. Gereksinimler

- Ürün/slot listeleme, transaction başlatma, para ekleme, seçim ve iade.
- Yalnızca 5/10/20/50/100 UNIT; escrow ve tam para üstü.
- Tek aktif transaction, beş dakikalık varsayılan timeout.
- Admin: katalog, stok, kasa, satış ve outbox görünümü.
- Docker ile tek komut ve gerçek PostgreSQL testleri.

---

## 3. Mimari Yaklaşım

```text
Next.js UI → REST API → Application Use Case → Domain Aggregate
                                            ↘ PostgreSQL + Outbox
```

- DDD ve Clean/Hexagonal bağımlılık yönü.
- `product`, `vending`, `shared` modül sınırları.
- Customer path synchronous; yan etkiler domain event + outbox üzerinden ayrışır.

---

## 4. Neden Modular Monolith?

- Domain boyutu mikroservislerin operasyonel maliyetini haklı çıkarmıyor.
- Satış invariant’ları tek ACID transaction ile korunuyor.
- Açık port/adaptör ve modül sınırları gelecekte extraction seçeneğini koruyor.
- Network failure, distributed transaction ve service-mesh yükü eklenmiyor.

Karar: “Dağıtık görünmek” yerine doğruluğu kanıtlanmış küçük sistem.

---

## 5. Domain Model

- `Product`: ayrı katalog aggregate’i.
- `VendingMachine`: slot, kasa ve aktif transaction’ın consistency boundary’si.
- `PurchaseRecord`: isim/fiyat snapshot’ıyla immutable satış geçmişi.
- Value object’ler: `Money`, `Denomination`, typed ID’ler, `SlotCode`.

Ana fikir: Controller iş kuralı taşımaz; domain davranış üretir.

---

## 6. VendingMachine Aggregate

Aggregate’in koruduğu invariant’lar:

- Aynı anda en fazla bir aktif transaction.
- Stok sıfırın, kasa kupürü negatif değerin altına inemez.
- Ürün ancak bakiye + stok + exact change birlikte uygunsa verilir.
- Terminal transaction yeniden işlenemez.
- Başarısız seçim hiçbir state’i kısmen değiştirmez.

---

## 7. Para, Escrow ve Kasa

```text
ACTIVE: inserted denominations → transaction escrow
SUCCESS: escrow + machine cash − returned change → new cash
REFUND: original escrow denominations → customer
```

- Backend yalnızca kupür değerini doğrular; fiziksel autentikasyon hardware adapter işidir.
- Escrow, başarısız satışta müşteri parasının kasa geliri sayılmasını önler.
- `Money` integer UNIT kullanır; floating-point para hatası yoktur.

---

## 8. Satış Akışı ve Para Üstü

1. Aktif transaction ve slot doğrulanır.
2. Stok ve bakiye kontrol edilir.
3. Mevcut adetlerle exact change aranır.
4. Stok bir azalır; escrow kasaya girer; change kasadan çıkar.
5. Purchase snapshot ve domain event’leri üretilir.

Bounded backtracking, greedy’nin kaçırabileceği geçerli kombinasyonları bulur ve olmayan parayı kullanmaz.

---

## 9. Event-Driven Tasarım

- Olaylar: `TransactionStarted`, `MoneyAccepted`, `ProductDispensed`, `PurchaseCompleted`, `ChangeReturned`, `MoneyRefunded`, `StockDepleted`…
- Olaylar domain’in gerçekleşmiş iş gerçekleridir.
- Müşteri satış cevabı senkrondur; audit/metric/integration side effect’leri ayrıştırılır.
- Event-driven olmak, her işlemi asynchronous yapmak değildir.

---

## 10. Transactional Outbox

```text
BEGIN → machine + stock + cash + transaction + purchase + outbox → COMMIT
```

- State commit olup event’in kaybolduğu aralığı kapatır.
- `PENDING / PUBLISHED / FAILED` yaşam döngüsü ve retry metadata’sı vardır.
- Scheduled worker event'leri structured log publisher'a taşır; başarılı event'ler `PUBLISHED` olur.
- PostgreSQL `FOR UPDATE SKIP LOCKED`, paralel worker'ların aynı batch'i seçmesini engeller.
- Delivery varsayımı at-least-once; consumer idempotent olmalıdır.
- Kafka bugün yok; publisher portu gelecekte broker adaptörüne açıktır.

---

## 11. Transaction ve Tutarlılık

Her application use case tek transaction sınırıdır.

- Domain hatası → tamamı rollback.
- Purchase persist hatası → stok/kasa da rollback.
- Outbox persist hatası → business state de rollback.
- API yalnızca commit tamamlandıktan sonra başarı verir.

Sonuç: gözlemlenebilir kısmi satış state’i yoktur.

---

## 12. Idempotency

Scope: `(key, machine, transaction, operation)`

- İlk istek: canonical body hash + status + response PostgreSQL’e yazılır.
- Aynı key/body: saklanan response replay edilir; para tekrar eklenmez.
- Aynı key/farklı body: `409 IDEMPOTENCY_KEY_REUSED`.
- Başarısız domain işlemi idempotency kaydı bırakmaz.

Kanıt: gerçek PostgreSQL API integration testi.

---

## 13. Optimistic Locking ve Concurrency

- `vending_machine.version` JPA `@Version` alanıdır.
- Aynı son ürünü okuyan iki writer’dan yalnızca biri commit eder.
- Kaybeden `409 CONCURRENT_MODIFICATION` alır.
- JVM lock kullanılmadığı için birden fazla backend replica’da da geçerlidir.

Test sonucu invariant: **1 başarı + 1 conflict + stock 0**.

---

## 14. REST API ve Swagger

- Machine-scoped müşteri API’si: `/api/v1/machines/{machineId}/...`
- Ayrı admin yüzeyi: `/api/v1/admin/...`
- Validation ve RFC 9457 `ProblemDetail` hata sözleşmesi.
- Swagger örnek request/response, hata kodları ve `Idempotency-Key` header’ını gösterir.
- Actuator health: `/actuator/health`.

---

## 15. Next.js Frontend

- Müşteri: ürünler, transaction, bakiye, kupür, seçim, change ve refund.
- Admin: makine/slot/kasa, refill, katalog, purchases ve outbox.
- Typed fetch wrapper; bu ölçekte Redux yok.
- Responsive desktop/mobile; semantic HTML, keyboard flow ve live region’lar.
- `/backend` rewrite ile browser aynı origin üzerinden backend’e ulaşır.

---

## 16. Test Stratejisi

| Katman | Amaç |
|---|---|
| Domain unit | Invariant ve state machine |
| Application | Orchestration ve outbox |
| Web MVC | Contract, validation, errors |
| Testcontainers | Liquibase, JPA, idempotency, concurrency |
| API integration | Uçtan uca satış senaryoları |
| Browser doğrulama | Customer/admin gerçek kullanıcı akışı |

Testler yalnız “happy path” değil, başarısızlığın state’i bozmadığını da kanıtlar.

---

## 17. Docker ve Çalıştırma

```bash
docker compose up --build --wait
```

- PostgreSQL health → backend health → frontend health sıralaması.
- Multi-stage, non-root backend ve frontend image’ları.
- Tek komutla seed edilmiş `VM-001`, Swagger ve iki UI.
- Portlar environment ile override edilebilir.

---

## 18. Trade-off’lar

- Strong consistency karşılığında tek relational system of record.
- Optimistic locking düşük contention için uygun; conflict client retry kararı gerektirir.
- Admin auth ve production secret/TLS yönetimi vaka dışında.
- Selection endpoint idempotency’si sonraki genişleme; money/refund kritik retry kapsamındadır.
- Outbox scheduler ve logging publisher çalışır; production broker adapter henüz yoktur.

---

## 19. Gelecek Geliştirmeler

- Edge controller ile güvenli offline satış ve synchronization protocol.
- Admin authentication, authorization ve audit.
- Kafka/RabbitMQ broker adapter + idempotent integration consumer'ları.
- Telemetry, maintenance, replenishment planning ve alert’ler.
- Selection idempotency, metrics/tracing ve automated browser accessibility suite.

---

## 20. Demo Akışı

**Happy path:** VM-001 → start → 20 + 20 → Coke 35 → change 5 → stock/purchase/outbox.

**Koruma senaryoları:**

- 20 ile Coke → `INSUFFICIENT_BALANCE`, sonra 20 refund.
- Desteklenmeyen kupür → `INVALID_DENOMINATION`, balance değişmez.
- Stock 0 → `PRODUCT_OUT_OF_STOCK`, para iade edilebilir.
- Exact change yok → `CHANGE_NOT_AVAILABLE`, ürün verilmez.
- Aynı idempotency key retry → balance yalnız bir kez artar.
- Concurrency integration testi → son ürünü yalnız bir işlem alır.

Kapanış: Tasarımın değeri teknoloji sayısı değil; her kritik invariant’ın kod, transaction ve test ile aynı yönde korunmasıdır.

# Vending Machine Case Study

Production-minded bir otomat simülasyonu: davranış odaklı domain modeli, PostgreSQL kalıcılığı, transactional outbox, veritabanı tabanlı idempotency, optimistic locking ve iki yüzlü Next.js arayüzü.

## Hızlı başlangıç

Gereksinim: Docker Desktop / Docker Engine ve Docker Compose v2.

```bash
docker compose up --build --wait
```

Servisler hazır olduğunda:

| Yüzey | URL |
|---|---|
| Müşteri arayüzü | http://localhost:3000/vending/VM-001 |
| Admin arayüzü | http://localhost:3000/admin |
| Backend | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Health | http://localhost:8080/actuator/health |
| PostgreSQL | localhost:5432 |

Port çakışması varsa Compose değişkenleri override edilebilir:

```bash
POSTGRES_PORT=55432 BACKEND_PORT=18080 FRONTEND_PORT=13000 docker compose up --build --wait
```

PowerShell:

```powershell
$env:POSTGRES_PORT="55432"
docker compose up --build --wait
```

Ortamı ve geliştirme verisini kaldırmak için:

```bash
docker compose down --volumes
```

## Problem ve kapsam

Sistem bir fiziksel otomatın temel iş kurallarını doğru ve tekrarlanabilir biçimde simüle eder:

- ürün ve slot envanterini gösterir;
- tek aktif müşteri işlemi başlatır;
- yalnızca `5, 10, 20, 50, 100` UNIT kupürlerini kabul eder;
- yeterli bakiye, stok ve üretilebilir para üstü varsa ürünü verir;
- başarısız satışta stok, kasa ve müşteri parasını değiştirmez;
- müşteriye yatırdığı kupürleri aynen iade eder;
- kritik olayları aynı veritabanı transaction’ında outbox’a yazar;
- retry ve eşzamanlı isteklerde çift para/çift satış riskini önler.

Kimlik doğrulama, dağıtık mesaj broker’ı ve çoklu makineye özel operasyon güvenliği ilk sürümün bilinçli non-goal’leridir.

## Teknoloji yığını

- Java 21, Spring Boot 3.5, Gradle
- Spring Web, Validation, Data JPA, Actuator
- PostgreSQL 16, Liquibase
- Springdoc OpenAPI / Swagger
- JUnit 5, Mockito, Testcontainers
- Next.js 16 App Router, React 19, TypeScript
- Docker ve Docker Compose

## Mimari yaklaşım

Uygulama modular monolith’tir. `product`, `vending` ve `shared` sınırları tek deployable içinde kalır; domain katmanı Spring/JPA’dan bağımsızdır. Bu ölçek için mikroservis operasyon maliyeti yaratmadan açık sahiplik, atomik transaction ve ileride ayrıştırılabilir modül sınırları sağlar.

```mermaid
flowchart LR
    Customer[Müşteri] --> CustomerUI[Next.js müşteri UI]
    Operator[Operatör] --> AdminUI[Next.js admin UI]
    CustomerUI --> API[Spring Boot REST API]
    AdminUI --> API
    API --> Product[Product modülü]
    API --> Vending[Vending modülü]
    Vending --> Shared[Shared: Money, Idempotency, Outbox]
    Product --> DB[(PostgreSQL)]
    Vending --> DB
    Shared --> DB
```

Daha ayrıntılı diyagramlar: [sistem mimarisi](docs/architecture/system-architecture.md), [domain modeli](docs/architecture/domain-model.md), [güvenilirlik akışları](docs/architecture/reliability.md).

## Domain modeli ve aggregate sınırı

`VendingMachine` gerçek aggregate root’tur. Aşağıdaki durumu ve kuralları tek tutarlılık sınırında yönetir:

- makine durumu ve sürümü;
- slotlar ve stok miktarları;
- fiziksel kasa envanteri;
- o anda aktif olan `VendingTransaction`;
- para kabulü, seçim, satış, para üstü, iade ve expiration;
- oluşan domain event’leri.

`Product` ayrı aggregate’tir. Satın alma kaydı ürünün adını ve fiyatını snapshot olarak saklar; daha sonra katalog fiyatı değişse bile geçmiş satış değişmez.

## Para, escrow ve para üstü

`Money` negatif olmayan, taşma korumalı bir value object’tir. Para doğrulaması `MoneyValidator` portu arkasındadır; mevcut adaptör mantıksal kupür listesini doğrular. Böylece domain fiziksel cihaz protokolüne bağlı değildir.

Aktif transaction’a yatırılan kupürler escrow’da tutulur. Başarılı satışta escrow kasaya aktarılır ve hesaplanan para üstü kasadan çekilir. İadede escrow kupürleri aynen döner; başarısız seçim escrow’u değiştirmez.

Para üstü greedy algoritmayla değil, mevcut kupür adetlerini gözeten bounded backtracking ile hesaplanır. Bu, büyük kupür seçiminin çıkmaza girdiği fakat alternatif kombinasyonun bulunduğu durumları da çözer.

## Transaction sınırları ve olaylar

Her application use case Spring transaction sınırındadır. Satış sırasında:

1. aggregate stok/kasa/transaction invariant’larını doğrular;
2. makine state’i optimistic version ile kaydedilir;
3. immutable purchase snapshot yazılır;
4. domain event’leri `outbox_event` tablosuna `PENDING` olarak eklenir;
5. tamamı tek PostgreSQL commit’iyle görünür olur.

Scheduled outbox worker commit edilmiş `PENDING`/`FAILED` event'leri batch halinde alır. PostgreSQL `FOR UPDATE SKIP LOCKED` aynı event'in paralel worker'lar tarafından seçilmesini önler. Mevcut `LoggingEventPublisher` event'i structured application log'una teslim eder; başarıda `PUBLISHED`, hatada retry metadata'sıyla `FAILED` kaydedilir. Kafka/RabbitMQ eklenmemiştir; logging adaptörü daha sonra broker adaptörüyle değiştirilebilir.

## Idempotency

Para ekleme ve iade endpoint’leri UUID biçiminde `Idempotency-Key` ister. Scope:

```text
(idempotencyKey, machineId, transactionId, operation)
```

Canonical JSON isteğinin SHA-256 hash’i, HTTP status ve response JSON PostgreSQL’de saklanır.

- aynı key + aynı body: önceki yanıt döner, işlem tekrarlanmaz;
- aynı key + farklı body: `409 IDEMPOTENCY_KEY_REUSED`;
- başarısız işlem: idempotency kaydı commit edilmez.

Yanıttaki `Idempotency-Replayed` header’ı replay durumunu gösterir.

## Concurrency

`vending_machine.version` JPA `@Version` alanıdır. İki backend instance’ı aynı son stok birimini okumaya çalışsa bile yalnızca bir update commit olur. Kaybeden istek `409 CONCURRENT_MODIFICATION` alır. JVM içi lock kullanılmadığından çözüm yatay ölçeklemede de doğrudur.

Bu davranış iki ayrı database transaction’ını bariyerle aynı sürümü okumaya zorlayan Testcontainers testiyle kanıtlanır: sonuç tam olarak bir başarı, bir optimistic-lock conflict ve stok `0` olur.

## Hata modeli

API RFC 9457/Spring `ProblemDetail` biçimini kullanır. Önemli kodlar:

| HTTP | Kod | Anlam |
|---|---|---|
| 400 | `INVALID_DENOMINATION` | Desteklenmeyen kupür |
| 400 | `VALIDATION_ERROR` | Geçersiz request alanı |
| 404 | `RESOURCE_NOT_FOUND` | Makine/transaction/slot bulunamadı |
| 409 | `INSUFFICIENT_BALANCE` | Bakiye yetersiz |
| 409 | `PRODUCT_OUT_OF_STOCK` | Stok yok |
| 409 | `CHANGE_NOT_AVAILABLE` | Exact para üstü üretilemiyor |
| 409 | `IDEMPOTENCY_KEY_REUSED` | Key farklı request ile kullanıldı |
| 409 | `CONCURRENT_MODIFICATION` | Optimistic lock kaybedildi |

## REST API

### Müşteri

| Method | Endpoint | Açıklama |
|---|---|---|
| GET | `/api/v1/machines/{machineId}` | Makine state’i |
| GET | `/api/v1/machines/{machineId}/products` | Slot ürünleri |
| POST | `/api/v1/machines/{machineId}/transactions` | Transaction başlat |
| GET | `/api/v1/machines/{machineId}/transactions/{transactionId}` | Transaction oku |
| POST | `.../{transactionId}/money` | Para ekle; idempotency zorunlu |
| POST | `.../{transactionId}/selection` | Ürün seç ve satın al |
| POST | `.../{transactionId}/refund` | İade; idempotency zorunlu |

### Admin

| Method | Endpoint | Açıklama |
|---|---|---|
| GET | `/api/v1/admin/machines` | Makine/slot/kasa görünümü |
| POST | `/api/v1/admin/machines/{id}/slots/{code}/refill` | Slot doldur |
| POST | `/api/v1/admin/machines/{id}/slots` | Boş veya ürün atanmış yeni slot oluştur |
| PUT | `/api/v1/admin/machines/{id}/slots/{code}/product` | Slota ürün ve başlangıç stoğu ata/değiştir |
| DELETE | `/api/v1/admin/machines/{id}/slots/{code}/product` | Ürünü ve stoğu slottan çıkar |
| DELETE | `/api/v1/admin/machines/{id}/slots/{code}` | Slotu sil |
| POST | `/api/v1/admin/machines/{id}/cash/refill` | Kasa kupürü doldur |
| GET/POST | `/api/v1/admin/products` | Katalog listele/ürün oluştur |
| GET | `/api/v1/admin/machines/{id}/purchases` | Satış snapshot’ları |
| GET | `/api/v1/admin/outbox` | Outbox mesajları |

Swagger içinde `VM-001` örnekleri, request body’leri, hata status’ları ve idempotency header’ları belgelenmiştir.

## Frontend

- `/vending/[machineId]`: makine durumu, ürün grid’i, stok, fiyat, bakiye, kupür butonları, seçim sonucu, para üstü ve iade.
- `/admin`: makineler, slotlar, kasa, transaction, ürünler, purchase geçmişi ve outbox; slot/kasa dolumu ve ürün oluşturma.
- Local React state ve küçük typed fetch wrapper kullanılır; Redux eklenmemiştir.
- Next.js `/backend` rewrite’ı browser isteklerini environment ile verilen backend URL’sine proxy eder.
- Klavye erişimi, skip link, semantic elementler, live region’lar, disabled/busy durumları ve responsive kırılımlar bulunur.

## Seed data ve demo

Liquibase ilk açılışta `VM-001`, 10 ürün, `A1–A5/B1–B5` slotları ve para üstü verebilecek kasa envanteri oluşturur.

Önerilen mutlu yol:

1. http://localhost:3000/vending/VM-001 adresini aç.
2. `Start purchase` seç.
3. İki kez `20` UNIT ekle.
4. `A2 / Coke / 35 UNIT` seç.
5. “Coke dispensed”, `5 UNIT` para üstü ve azalan stok sonucunu gör.
6. Admin’de purchase kaydını ve outbox event’lerini incele.

Diğer demo senaryoları [Türkçe sunum içeriğinde](docs/presentation/vending-machine-case-study-tr.md) adım adım verilmiştir.

## Test stratejisi

Test katmanları:

- domain unit testleri: state machine ve invariant’lar;
- application testleri: repository/outbox orchestration;
- Web MVC testleri: DTO, status ve ProblemDetail mapping;
- gerçek PostgreSQL Testcontainers testleri: Liquibase, JPA round-trip, idempotency ve concurrency;
- uçtan uca MockMvc + PostgreSQL API senaryoları.

Backend:

```bash
cd backend
./gradlew clean build
```

Windows:

```powershell
cd backend
.\gradlew.bat clean build
```

Frontend:

```bash
cd frontend
npm ci
npm run lint
npm run build
```

Testcontainers testleri Docker yoksa JUnit annotation’ı gereği skip olabilir. Değerlendirme için Docker açık tutulmalıdır.

## Native geliştirme

PostgreSQL’i başlat:

```bash
docker compose up -d postgres
```

Backend:

```bash
cd backend
DB_URL=jdbc:postgresql://localhost:5432/vending_machine \
DB_USERNAME=vending DB_PASSWORD=vending ./gradlew bootRun
```

Frontend:

```bash
cd frontend
cp .env.example .env.local
npm ci
npm run dev
```

## Varsayımlar ve trade-off’lar

- Para birimi fiziksel ülke parası değil `UNIT`; fiyat ve kupürler tam sayıdır.
- Bir makinede aynı anda tek aktif transaction vardır.
- Transaction timeout’u varsayılan 5 dakikadır; yeni transaction başlatılırken expiration kontrol edilir.
- Admin API ilk vaka sürümünde authentication olmadan demonstrasyon amaçlıdır.
- Outbox worker event'leri şu anda structured log'a yayınlar; gerçek broker adaptörü yoktur.
- Idempotency şu anda para ekleme/iade için uygulanmıştır; selection retry’si gelecekte aynı modele alınabilir.
- Next.js proxy hedefi image build sırasında belirlenir; farklı deployment hedefi için image yeniden build edilir.
- Tek PostgreSQL, atomik tutarlılık ve düşük operasyon maliyeti sağlar; çok yüksek coğrafi ölçek hedeflenmez.

## Gelecek geliştirmeler

- admin authentication/authorization ve audit log;
- Kafka/RabbitMQ adaptörü ve idempotent integration consumer'ları;
- selection için idempotency ve transaction-level request sequence;
- makine telemetrisi, arıza/maintenance state’leri;
- ürün güncelleme ve slot-product assignment API’leri;
- browser-level otomatik erişilebilirlik testleri;
- gözlemlenebilirlik metrikleri ve structured logging;
- production secret yönetimi ve reverse proxy/TLS.

## Karar kayıtları

- [ADR-0001: Modular monolith](docs/adr/0001-use-modular-monolith.md)
- [ADR-0002: PostgreSQL](docs/adr/0002-use-postgresql.md)
- [ADR-0003: Transactional outbox](docs/adr/0003-use-transactional-outbox.md)
- [ADR-0004: Optimistic locking](docs/adr/0004-use-optimistic-locking.md)
- [ADR-0005: Device-independent money validator](docs/adr/0005-use-device-independent-money-validator.md)

# ระบบสั่งซื้อสินค้าพนักงาน (Full Stack Assessment)

ระบบสั่งซื้อภายในสำหรับพนักงาน 1 ออร์เดอร์สั่งได้ 1 สินค้า จำนวนเป็นจำนวนเต็มบวก ราคาและ stock มาจาก server เท่านั้น และตัด stock แบบ atomic ไม่ให้ติดลบ

| ส่วน | เทคโนโลยี |
| --- | --- |
| Frontend | Angular 15.2 (core 15.2.10, CLI 15.2.11), TypeScript, RxJS |
| Backend | Java 17, Spring Boot **3.0.4**, Spring Web, Spring Data JPA, Validation, Spring SQL Init |
| Database | PostgreSQL 15 |
| Runtime | Docker Compose |

> รายละเอียดแบบเต็มภาษาอังกฤษเก็บไว้ที่ [`OLDREADME.md`](OLDREADME.md)

---

## 1. วิธีรันโปรเจกต์

### วิธีที่แนะนำ: Docker Compose

ต้องมี Docker และ Docker Compose v2

```bash
docker compose up --build -d
```

รอให้ทั้ง 3 services เป็น `healthy` แล้วเปิดใช้งาน:

- Frontend: <http://localhost:4200>
- Backend API: <http://localhost:8080/api/products>
- Backend health: <http://localhost:8080/actuator/health>
- PostgreSQL: `localhost:5432` (database `ordering`, user `ordering`, password `ordering_dev_password`)

ค่าเริ่มต้นของรหัสผ่านอยู่ใน `.env.example` สามารถ copy เป็น `.env` แล้วแก้ `POSTGRES_PASSWORD` ครับ

## คำตอบทั้ง 9 ข้อ

### ข้อ 1: Requirement & Solution Analysis

**คำถามที่ต้องถาม Business เพิ่ม เช่น**

1. ยกเลิก/คืนสินค้าได้หรือไม่ และต้องคืน stock หรือไม่ → กระทบ status คำสั่งซื้อ, transaction คืน stock, รายงานยอดขาย และ UI
2. ใครมีสิทธิ์สั่งซื้อ มีวงเงินหรือต้องอนุมัติหรือไม่ → กระทบ authentication/authorization, validation และ audit
3. สินค้า stock 0 สั่งแบบ backorder ได้หรือไม่ และจอง stock นานแค่ไหน → กระทบสถานะจอง, job หมดอายุ และเงื่อนไข 409
4. ราคาเปลี่ยนระหว่างเปิดหน้าและกดสั่ง ซื้อใช้ราคาไหน → ใช้ราคา server ตอนสร้าง order และเก็บ `unit_price` snapshot
5. อนาคต 1 order อาจมีหลายสินค้าหรือไม่ → ถ้ามีต้องแยก `orders` + `order_items`

**Flow:** UI (Angular) → `GET /api/products` หรือ `POST /api/orders` → Nginx proxy → Controller → Service → Repository → PostgreSQL แล้วตอบกลับ UI (สำเร็จแสดง orderId และโหลด stock ใหม่)

**Monolith vs Services:** เลือก **Modular Monolith** เพราะมี Service เดียว ฐานข้อมูลเดียว

### ข้อ 2: Frontend Development

- ใช้ Angular 15.2 อยู่ที่ Folder `frontend/` ครับ

### ข้อ 3: Backend Development & API

- **ป้องกัน Duplicate request:** ใช้ `Idempotency-Key` จาก client เก็บ `(key, request_hash, response)` ในตาราง unique ภายใน transaction เดียวกับ order แล้วคืนผลเดิมเมื่อ key ซ้ำ

### ข้อ 4: Database & SQL

- **PK:** `products.id` ระบุสินค้า, `orders.id` ระบุ order ใช้อ้างอิงเป็น `orderId`
- **FK:** `orders.product_id → products.id` การันตีว่า order ต้องอ้างถึงสินค้าที่มีจริง
- **Index:** `idx_orders_product_id` บน `orders(product_id)` ช่วย JOIN/group รายงานยอดขายและค้น order ตามสินค้า ลด full scan
- **ถ้าตัด stock สำเร็จแต่ insert order ล้มเหลว:** ต้อง rollback การตัด stock ด้วย ไม่เช่นนั้น stock หายโดยไม่มี order; ใช้ `@Transactional` และ `saveAndFlush` เพื่อให้ database undo ทั้งหมด
- SQL รายงานยอดขายดูที่ `docs/sales-report.sql` (สรุปอยู่ในหัวข้อ 2 ด้านบน)

### ข้อ 5: Code Review & Software Engineering

**ปัญหาในโค้ดที่ให้มา:**

1. เชื่อราคาและจำนวนจาก client โดยไม่ validate → ต้อง validate และอ่านราคาจาก DB คำนวณยอดฝั่ง server
2. อ่าน stock แล้วเขียนทับ (`p.stock - qty`) เกิด race condition/oversell → ใช้ atomic conditional update หรือ `SELECT ... FOR UPDATE`
3. ตัด stock กับ insert order ไม่ atomic → ถ้า insert ล้มเหลว stock หาย → ครอบ transaction เดียว
4. ไม่ตรวจสินค้าไม่มี/stock ไม่พอ, ตอบ `'ok'` เป็น 200 โดยไม่มี orderId, ไม่มี error handling → คืน 400/404/409/201 และจัดการ error กลาง
5. ไม่กัน duplicate retry → ใช้ idempotency key
6. ผูก HTTP กับ DB ตรง ๆ ทดสอบและดูแลยาก → แยก handler / service / repository

**Refactor เป็น Java:**

```java
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        OrderResponse response = orderService.createOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
```

```java
@Service
public class OrderService {

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    public OrderService(ProductRepository productRepository, OrderRepository orderRepository) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        validate(request);

        String productId = request.productId();
        int quantity = request.quantity();

        // ราคาใช้จาก product ในฐานข้อมูลเท่านั้น
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));

        int updated = productRepository.decrementStockIfAvailable(productId, quantity);
        if (updated == 0) {
            throw new InsufficientStockException(productId);
        }

        Order order = new Order(productId, quantity, product.getPrice(), OrderStatus.COMPLETED);
        // flush เพื่อให้ database error เกิดภายใน transaction นี้และ rollback ทั้งหมด
        Order saved = orderRepository.saveAndFlush(order);

        long totalAmount = (long) product.getPrice() * quantity;
        return new OrderResponse(saved.getId(), productId, quantity, totalAmount);
    }

    private void validate(CreateOrderRequest request) {
        if (request == null) {
            throw new InvalidOrderException("Request body is required");
        }
        if (request.productId() == null || request.productId().isBlank()) {
            throw new InvalidOrderException("productId is required");
        }
        if (request.quantity() == null || request.quantity() <= 0) {
            throw new InvalidOrderException("quantity must be greater than 0");
        }
    }
}
```

```java
public interface ProductRepository extends JpaRepository<Product, String> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Product p
               SET p.stock = p.stock - :quantity
             WHERE p.id = :productId
               AND p.stock >= :quantity
            """)
    int decrementStockIfAvailable(@Param("productId") String productId,
                                  @Param("quantity") int quantity);
}
```

`@Valid` และ `ApiExceptionHandler` (`@RestControllerAdvice`) แปลง `InvalidOrderException` → `400`, `ProductNotFoundException` → `404`, `InsufficientStockException` → `409` เป็น `ProblemDetail`; สำเร็จคืน `201` พร้อม `{orderId, productId, quantity, totalAmount}`

**ข้อดีต่อการทดสอบ/ดูแล:** test handler ได้ด้วยการ mock service, test business rule ใน service ได้โดยไม่ต้องมี HTTP, test SQL/transaction ใน repository และแก้กฎราคา/stock โดยไม่กระทบ layer HTTP

**Git workflow:** ใช้ feature branch ต่อ 1 งาน, commit เล็กและชัดเจน, เปิด Pull Request ให้ review พร้อม CI รัน test/build, แก้ตาม comment แล้ว merge; ถ้า commit ที่ merge/deploy ไปแล้วผิดใช้ `git revert <sha>` เพื่อย้อนแบบปลอดภัย ส่วน `git reset --hard` ใช้เฉพาะ branch local ที่ยังไม่แชร์ พร้อม backup branch และ tag release

### ข้อ 6: Troubleshooting & Problem Solving

**หลักฐาน:** `GET /api/products` เร็ว 100 ms แต่ `POST /api/orders` ได้ 504 หลัง 30 วินาที และ log แจ้ง external inventory timeout; DB pool 4/20, CPU 20% ยังไม่ใช่คอขวด

**สมมติฐานหลัก:** order เรียก external inventory แบบ synchronous แล้วรอ/retry นานเกิน timeout หรือเรียกขณะถือ DB transaction/connection ไว้ ทำให้ pool อาจหมดได้ถ้ามีโหลดมาก ต้องตรวจ trace/log latency ของ external, pool active/pending, thread dump และ retry count

**แก้ระยะสั้น:** ตั้ง connect/read timeout และ deadline, ใส่ circuit breaker + bulkhead จำกัด concurrent calls, ไม่ถือ DB transaction ระหว่างเรียก external, คืน error ที่ retry ได้เร็วขึ้น, เพิ่ม metric/log/trace และ idempotency

**ระยะยาว:** แยกการเรียก inventory ผ่าน queue/outbox หรือ asynchronous integration, cache ข้อมูลอ่านอย่างปลอดภัย, load test และกำหนด SLO

**Timeout/Retry/Circuit Breaker:** timeout ต้องน้อยกว่า gateway timeout; retry เฉพาะ operation ที่ปลอดภัยและ idempotent ด้วย exponential backoff + jitter จำกัดจำนวนครั้งและ overall deadline; circuit breaker เปิดเมื่อ error เกินเกณฑ์ แล้ว fail fast และทดลอง half-open ก่อนกลับมาปิด

**Cache รายการสินค้า:** ข้อดีคือ response เร็วและลด load DB; ความเสี่ยงคือ stock ค้างเก่า ทำให้ตัดสินใจผิด/oversell และ invalidate ยาก → cache ได้เฉพาะข้อมูลแสดงผลด้วย TTL สั้น แต่การตัด stock ต้องใช้ DB เป็น source of truth เสมอ

### ข้อ 7: Software Testing

| # | Test case | Expected result |
| --- | --- | --- |
| 1 | สำเร็จ: `POST {"productId":"P001","quantity":2}` (stock 10, ราคา 1200) | `201`, ได้ orderId, totalAmount 2400, stock เหลือ 8, บันทึก order status COMPLETED |
| 2 | จำนวนไม่ถูกต้อง: `0`, `-1`, `1.5`, `"two"`, หาย หรือ productId ว่าง | `400`, ไม่มีการเปลี่ยน stock/order |
| 3 | stock ไม่พอ: `P004` (stock 0) หรือสั่งเกิน stock | `409`, stock/order ไม่เปลี่ยน |
| 4 | Boundary: สั่ง `P003` จำนวน 5 (stock 5) แล้วสั่งอีก 1 | ครั้งแรก `201` stock เป็น 0; ครั้งถัดไป `409`; stock ไม่ติดลบ |

- Automated unit test: `OrderServiceTest` (Mockito) และ `OrderFormComponent` spec ฝั่ง Angular
- Integration test: `OrderApiIntegrationTest` ยิง HTTP จริงเข้า Spring Boot + Spring SQL Init + H2 PostgreSQL mode ตรวจทั้ง response และข้อมูลใน DB; `OrderConcurrencyIntegrationTest` ยิงพร้อมกัน 12 คำขอกับ stock 5 ได้สำเร็จ 5 รายการเท่านั้น
- UI/API integration ที่แนะนำ: ใช้ Playwright/Cypress รันกับ Docker Compose → เลือก P001, ใส่ 2, กดสั่ง, ตรวจ success banner มี orderId และ stock เปลี่ยนจาก 10 เป็น 8

### ข้อ 8: Impact Analysis & Technical Decision (ส่วนลดสมาชิก 10%)

- **UI:** แสดงสถานะสมาชิก, subtotal, ส่วนลด, ยอดสุทธิ; ฝั่ง client ใช้ preview ได้เท่านั้น
- **API:** ต้องมีข้อมูลสมาชิกที่ authenticated/ตรวจสอบได้ และ response ควรมี subtotal, discountAmount, totalAmount
- **Logic:** server ตรวจสิทธิ์สมาชิกและคำนวณส่วนลด 10% พร้อมกำหนดกฎปัดเศษให้ชัดเจน; คง transaction ตัด stock + สร้าง order
- **Database:** order เก่าต้องไม่เปลี่ยน → snapshot `subtotal`, `discount_amount`, `total_amount` และข้อมูลสมาชิก/โปรโมชันใน order (หรือตาราง adjustment) โดยคง `unit_price` เดิม; migration แบบเพิ่ม column และ backfill ค่าเดิม
- **Tests:** สมาชิก/ไม่ใช่สมาชิก, คำนวณ 10% ตรง, ปัดเศษ, สมาชิกหมดอายุ, ราคาเปลี่ยนหลังสั่ง, order เก่าไม่เปลี่ยน, concurrency, UI
- **Client vs Server:** เลือกคำนวณที่ **server** เพราะ client แก้ไขได้และกฎอาจไม่ตรงกัน; server กลางควบคุม rounding/สิทธิ์/audit ได้
- **ส่งมอบ:** เพิ่ม test + migration → deploy SIT ทดสอบ end-to-end → UAT กับ Business → production แบบ backward-compatible (schema/API ก่อนเปิด UI ด้วย feature flag), มี monitoring และ rollback plan (ปิด flag / ใช้ additive columns)

### ข้อ 9: Security & Technical Fundamentals

- **Authentication vs Authorization:** authentication คือพิสูจน์ว่าเป็นใคร (เช่น พนักงาน login) ส่วน authorization คือตรวจว่าทำอะไรได้ (เช่น พนักงานสร้าง order ได้ แต่ยกเลิก order ของคนอื่นหรือแก้ราคาไม่ได้)
- **SQL Injection:** ใช้ prepared statement/parameterized query (Spring Data JPA bind parameter) ห้ามต่อ string จาก input เข้า SQL โดยตรง, validate input และให้ DB user สิทธิ์น้อยที่สุด
- **DB password/config:** ห้าม commit secret ลง repo; ใช้ environment variable/secret manager, แยก config ต่อ environment และ rotate รหัสผ่านเป็นระยะ
- **Library มี vulnerability:** ตรวจด้วย SCA/SBOM และ CVE alerts, ประเมินความรุนแรง, อัปเกรดเป็นเวอร์ชันที่แก้แล้วพร้อมรัน test, ถ้ายังไม่มี fix ให้ใช้มาตรการลดความเสี่ยงชั่วคราวและติดตามกำหนด
- **JWT/OAuth token ฝั่ง server:** ตรวจ signature, issuer, audience, algorithm ที่อนุญาต (ห้าม `none`), `exp`, `nbf` (เผื่อ clock skew เล็กน้อย), type/scope/role และนโยบาย revoke; ห้ามเชื่อ claim ก่อนตรวจ signature และใช้ HTTPS

---

## 4. ขอบเขตและสมมติฐาน

- ราคา/ยอดรวมเป็นจำนวนเต็มบาท, 1 order = 1 สินค้า, ไม่มีระบบ login/payment ตามโจทย์
- ยังไม่ทำ idempotency เต็มรูปแบบ (อธิบายแนวทางไว้ในข้อ 3)
- Seed ข้อมูลผ่าน `db/data.sql` แบบ idempotent; ถ้าต้องการ reset stock ให้ใช้ `docker compose down -v`
- รหัสผ่านใน Compose เป็นค่าระดับ development เท่านั้น ไม่ควรใช้ใน production

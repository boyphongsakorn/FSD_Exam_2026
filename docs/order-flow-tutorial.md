# Tutorial: Order Flow จาก UI → API → Database

[กลับไปหน้า README](../README.md) · [ดูคำตอบทั้ง 9 ข้อ](9-questions-answers.md)

ภาพรวมเมื่อผู้ใช้สั่งซื้อ 1 รายการ:

![Order flow จาก Angular UI ผ่าน Nginx, Spring Boot Controller, OrderService, JDBC Repository ไปยัง PostgreSQL](images/order-flow.svg)

```text
Angular UI (http://localhost:4200)
   │  GET /api/products     → แสดงรายการสินค้า + stock ล่าสุด
   │  POST /api/orders      → { productId, quantity }
   ▼
Nginx (frontend container) proxy /api/* → http://backend:8080
   ▼
Spring Boot Controller → Service Interface → ServiceImpl (@Transactional) → JDBC RepositoryImpl (`JdbcTemplate`)
   ▼
PostgreSQL 15 (database: ordering)
```

---

## วิธีรันโปรเจกต์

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

### ขั้นที่ 1: เริ่มระบบและเปิดหน้าร้าน

```bash
docker compose up --build -d
docker compose ps
```

รอ `fsd-backend` และ `fsd-postgres` เป็น `healthy` แล้วเปิด <http://localhost:4200>

ตอน backend เริ่ม ระบบจะรัน `db/schema.sql` และ `db/data.sql` แบบ idempotent:

- `products` มี P001 Keyboard (1200 / stock 10), P002 Mouse (500 / 20), P003 Monitor (5500 / 5), P004 Headphone (2000 / 0)
- `orders` ยังว่าง

### ขั้นที่ 2: UI โหลดรายการสินค้าจาก Database

1. `OrderPageComponent.ngOnInit()` เรียก `loadProducts(true)`
2. `ProductService.getProducts()` ยิง `GET /api/products`
3. ผ่าน Nginx proxy ไปที่ `ProductController` → `ProductService`/`ProductServiceImpl` → `ProductRepository`/`ProductRepositoryImpl` (JdbcTemplate)
4. Database ตอบข้อมูลจากตาราง `products` กลับมาเป็น JSON
5. `ProductListComponent` แสดงรายการสินค้าและจำนวนคงเหลือ; สินค้าที่หมด เช่น P004 จะเลือกไม่ได้
6. `OrderFormComponent` ตรวจจำนวนเป็นจำนวนเต็มบวกและไม่เกินสต็อกก่อนส่ง และคำนวณ “ยอดรวมประมาณ” จากราคาที่ server ส่งมา (ฝั่ง client เป็นเพียง preview)

![หน้ารายการสินค้าหลังโหลดจาก GET /api/products](images/tutorial-01-products.png)

*รูปที่ 1: หน้ารายการสินค้าแสดง P001–P004 และ stock ล่าสุดจาก PostgreSQL*

ตรวจสอบ API ตรง ๆ:

```bash
curl http://localhost:8080/api/products
```

### ขั้นที่ 3: ผู้ใช้เลือกสินค้าและกดปุ่ม “สั่งซื้อ”

ตัวอย่าง: เลือก **P001 Keyboard**, ใส่จำนวน **2**, กดปุ่ม **สั่งซื้อ**

1. `OrderPageComponent.onPlaceOrder()` ตรวจสินค้าและจำนวนอีกครั้ง แล้วเรียก `OrderService.createOrder(request)`
2. Angular ส่ง `POST /api/orders` พร้อม body:

```json
{ "productId": "P001", "quantity": 2 }
```

3. Nginx proxy ไปที่ `OrderController.createOrder()`; `@Valid` ตรวจ `CreateOrderRequest` (`productId` ต้องไม่ว่าง, `quantity` ต้องเป็นจำนวนเต็มบวก)
4. `OrderServiceImpl.createOrder()` ทำงานภายใน `@Transactional`:
   - อ่านสินค้าจาก `products` ด้วย `productRepository.findById(productId)` (JdbcTemplate); ถ้าไม่พบคืน `404`
   - ใช้ `decrementStockIfAvailable()` ตัด stock แบบ atomic:

```sql
UPDATE products
   SET stock = stock - :quantity
 WHERE id = :productId
   AND stock >= :quantity
```

   - ถ้า update ได้ 0 แถว แปลว่า stock ไม่พอ คืน `409`
   - สร้าง `Order` โดยใช้ราคาจาก database (`product.getPrice()`), `status = COMPLETED`, แล้ว `orderRepository.save(order)` ซึ่ง insert ผ่าน `JdbcTemplate` และดึง `id` ที่ generate กลับมา
   - `created_at` ถูกกำหนดโดย database (`DEFAULT CURRENT_TIMESTAMP`)
   - ถ้า insert order ล้มเหลว `@Transactional` จะ rollback การตัด stock ด้วย
   - สำเร็จแล้วคืน `201` พร้อม `{ orderId, productId, quantity, totalAmount }`

5. `ApiExceptionHandler` (`exception/`) map error เป็น `ProblemDetail`: `400` request ไม่ถูกต้อง, `404` ไม่พบสินค้า, `409` stock ไม่พอ, `500` unexpected error (ไม่ leak รายละเอียด)

![เลือก P001 Keyboard จำนวน 2 แสดงยอดรวมประมาณ 2,400 บาท](images/tutorial-02-order-form.png)

*รูปที่ 2: เลือกสินค้าและกรอกจำนวนก่อนกดปุ่ม “สั่งซื้อ” (ยอดรวมประมาณเป็นการคำนวณ preview ฝั่ง client)*

ทดสอบด้วย `curl`:

```bash
curl -i -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{"productId":"P001","quantity":2}'
```

ผลลัพธ์ที่คาดหวัง: `201 Created`

```json
{ "orderId": 1, "productId": "P001", "quantity": 2, "totalAmount": 2400 }
```

### ขั้นที่ 4: UI แสดงผลและโหลด stock ใหม่

- สำเร็จ: แสดงแถบข้อความ “สั่งซื้อสำเร็จ” พร้อม `orderId`, จำนวน, ชื่อสินค้า และ `totalAmount`; ฟอร์มถูกรีเซ็ต และเรียก `GET /api/products` ใหม่เพื่อแสดงจำนวนคงเหลือล่าสุด (P001 เหลือ 8)
- ผิดพลาด: แสดงข้อความภาษาไทยตามสถานะ เช่น `409` แจ้งสินค้าไม่พอ หรือ `400` แจ้งข้อมูลคำสั่งซื้อไม่ถูกต้อง

![แถบสั่งซื้อสำเร็จหลังสั่งซื้อ และ P001 คงเหลือ 8 ชิ้น](images/tutorial-03-order-success.png)

*รูปที่ 3: หลังสั่งซื้อสำเร็จ แสดง “สั่งซื้อสำเร็จ”, “คำสั่งซื้อ #1”, “2 × Keyboard”, “รวม ฿2,400” และ P001 “คงเหลือ 8 ชิ้น”*

### ขั้นที่ 5: ตรวจสอบข้อมูลจริงใน PostgreSQL

```bash
docker compose exec db psql -U ordering -d ordering \
  -c "SELECT id, name, price, stock FROM products ORDER BY id;" \
  -c "SELECT id, product_id, quantity, unit_price, status, created_at FROM orders ORDER BY id DESC;"
```

หลังสั่ง P001 จำนวน 2 ควรเห็น:

- `products`: P001 stock ลดจาก `10` เป็น `8`
- `orders`: มี 1 แถว `product_id = P001`, `quantity = 2`, `unit_price = 1200`, `status = COMPLETED`, `created_at` ไม่เป็น NULL

### Reset ข้อมูลกลับค่าเริ่มต้น

```bash
docker compose down -v && docker compose up -d
```

คำสั่งนี้ลบ PostgreSQL volume แล้วสร้างใหม่ ทำให้ `db/schema.sql` และ `db/data.sql` ทำงานใหม่ ได้ stock และ seed data กลับสู่ค่าเริ่มต้น

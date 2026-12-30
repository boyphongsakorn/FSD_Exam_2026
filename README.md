# ระบบสั่งซื้อสินค้าพนักงาน (Full Stack Assessment)

ระบบสั่งซื้อภายในสำหรับพนักงาน 1 ออร์เดอร์สั่งได้ 1 สินค้า จำนวนเป็นจำนวนเต็มบวก ราคาและ stock มาจาก server เท่านั้น และตัด stock แบบ atomic ไม่ให้ติดลบ

| ส่วน | เทคโนโลยี |
| --- | --- |
| Frontend | Angular 15.2 (core 15.2.10, CLI 15.2.11), TypeScript, RxJS |
| Backend | Java 17, Spring Boot **3.0.4**, Spring Web, Spring JDBC (`JdbcTemplate`), Validation, Lombok, Spring SQL Init |
| Database | PostgreSQL 15 |
| Runtime | Docker Compose |

โครงสร้าง backend แยกตาม layer: `controller/`, `model/request/`, `model/response/`, `service/` + `service/Impl/`, `repository/` + `repository/Impl/`, `entity/`, `constants/`, `exception/`

## เอกสาร

- [เอกสาร Database Schema และคำอธิบายการใช้ของที่เตรียมไว้ (Word)](docs/Database-Schema-and-Usage-TH.docx)
- [เอกสารผลการทดสอบและคำตอบข้อ 1–9 พร้อมสาธิต Order Flow (Word)](docs/Test-and-Answers-1-9-TH.docx)
- [คำตอบทั้ง 9 ข้อ](docs/9-questions-answers.md)
- [Tutorial: Order Flow จาก UI → API → Database](docs/order-flow-tutorial.md) (พร้อมภาพประกอบ)
- [Source code ZIP](FSD_Exam_2026-source.zip)

> รายละเอียดแบบเต็มภาษาอังกฤษเก็บไว้ที่ [`OLDREADME.md`](OLDREADME.md)

## Quick Start

```bash
docker compose up --build -d
```

รอให้ทั้ง 3 services เป็น `healthy` แล้วเปิดใช้งาน:

- Frontend: <http://localhost:4200>
- Backend API: <http://localhost:8080/api/products>
- Backend health: <http://localhost:8080/actuator/health>
- PostgreSQL: `localhost:5432` (database `ordering`, user `ordering`, password `ordering_dev_password`)

ค่าเริ่มต้นของรหัสผ่านอยู่ใน `.env.example` สามารถ copy เป็น `.env` แล้วแก้ `POSTGRES_PASSWORD` ครับ

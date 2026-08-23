# Luồng xử lý bút toán giải ngân

Mô phỏng phần lõi hạch toán của core banking: từ lúc cán bộ tín dụng tạo lệnh giải ngân trên một
khế ước đã duyệt, đến lúc bút toán được ghi vào sổ cái và số dư tài khoản được tính lại.

Hai service Spring Boot chạy riêng, nói chuyện với nhau qua REST, cộng một giao diện Angular.
Toàn bộ dữ liệu nằm trong bộ nhớ và nạp lại từ đầu mỗi lần khởi động.

**116 test xanh**: 51 ở `ledger-service`, 54 unit/API ở `disbursement-service`, 8 test tích hợp
chạy hai tiến trình thật, 3 test frontend.

---

## Kiến trúc

```
                    ┌──────────────────────┐
                    │  frontend  :4200     │   Angular 21 + Material
                    └───────┬──────────────┘
                            │ proxy.conf.json
              ┌─────────────┴─────────────┐
              ▼                           ▼
  ┌───────────────────────┐   ┌───────────────────────┐
  │ disbursement-service  │   │    ledger-service     │
  │        :8081          │──►│        :8082          │
  │                       │REST                       │
  │ khế ước, lệnh giải    │   │ tài khoản, rule hạch  │
  │ ngân, hạn mức,        │   │ toán, bút toán, số dư,│
  │ maker-checker,        │   │ cân đối thử, đảo bút  │
  │ state machine         │   │ toán                  │
  └───────────────────────┘   └───────────────────────┘

  Một chiều gọi duy nhất. Ledger không biết gì về lệnh giải ngân.
  Hai service không import class của nhau — chỉ biết nhau qua JSON.
```

Vì là hai tiến trình riêng, **không có transaction nào phủ được cả hai**. Đó là gốc rễ của phần
lớn những đoạn code khó nhất trong dự án này — xem `ApprovalService.postToLedger`.

Bốn tầng trong mỗi service, phụ thuộc chỉ đi vào trong:

```
api  ──►  application  ──►  domain  ◄──  infrastructure
```

| Tầng | Chứa gì | Được phép biết |
|---|---|---|
| `api` | Controller, DTO, `GlobalExceptionHandler` | HTTP, JSON |
| `application` | Use case: tạo, duyệt, ghi sổ, đảo, báo cáo | Chỉ domain |
| `domain` | Tiền, bút toán, máy trạng thái, quy tắc nghiệp vụ | Java thuần |
| `infrastructure` | Lưu in-memory, `RestLedgerClient`, sinh mã, seed | Cài đặt interface của domain |

`domain` không import Spring, không annotation, không biết HTTP — kiểm chứng bằng:

```bash
grep -r "org.springframework" ledger-service/src/main/java/com/example/ledger/domain/
grep -r "org.springframework" disbursement-service/src/main/java/com/example/disbursement/domain/
```

Cả hai lệnh không ra kết quả nào. Repository, bộ sinh mã và cổng ra sang ledger đều là **interface
nằm trong domain**, bản cài đặt nằm trong infrastructure. Đây là điều cho phép đổi từ in-memory
sang database mà không sửa một dòng nghiệp vụ nào.

### Bốn lớp bảo đảm tính đúng đắn

Vì không có database, cả bốn lớp nằm trong code.

| Lớp | Cơ chế | Ở đâu |
|---|---|---|
| Bất biến trong domain | `JournalEntry` kiểm tra cân bằng **trong constructor**, `List.copyOf`, không setter cho các vế | `JournalEntry.assertValid` |
| Một cửa ghi sổ duy nhất | Chỉ `PostingService` và `ReversalService` gọi `save`; `JournalEntryRepository` **không có** thao tác sửa hay xoá | `application/` của ledger |
| Máy trạng thái tự bảo vệ | Enum tự biết chuyển tiếp hợp lệ; luật bốn mắt nằm trong chính `DisbursementRequest.approve` | `DisbursementStatus`, `DisbursementRequest` |
| Cân đối thử | Endpoint kiểm tổng Nợ = tổng Có toàn hệ thống, và là assertion cuối của `TwoServiceIT` | `GET /api/v1/reports/trial-balance` |

---

## Quy tắc nghiệp vụ

Comment trong code gắn nhãn `BR-xx` ngay tại chỗ quy tắc được thi hành. Bảng này là chỗ tra ngược.

| Mã | Quy tắc | Thi hành ở |
|---|---|---|
| BR-01 | Khế ước phải tồn tại | `DisbursementValidator` bước 1 |
| BR-02 | Khế ước phải ở trạng thái `APPROVED` | `DisbursementValidator` bước 2 |
| BR-03 | Mỗi khế ước chỉ giải ngân một lần | `DisbursementValidator` bước 3, cờ `LoanContract.disbursed` |
| BR-04 | Số tiền phải lớn hơn 0 | `DisbursementValidator` bước 4 |
| BR-05 | Số tiền không vượt hạn mức khế ước | `DisbursementValidator` bước 5 |
| BR-06 | Tài khoản nhận phải tồn tại và đang hoạt động | `DisbursementValidator` bước 6, **kiểm lại** ở `JournalBuilder.toLine` |
| BR-07 | Người tạo lệnh không được tự duyệt hoặc tự từ chối | `DisbursementRequest.assertNotSelfDecision` |
| BR-08 | Chỉ chuyển trạng thái theo đúng máy trạng thái | `DisbursementStatus.assertCanMoveTo` |
| BR-09 | Bút toán phải có ≥ 2 vế, mọi vế dương, tổng Nợ = tổng Có | `JournalEntry.assertValid` |
| BR-10 | Ledger 4xx → `FAILED`; 5xx/timeout → **giữ** `POSTING` | `ApprovalService.postToLedger` |
| BR-11 | Chống trùng theo khoá; khoá chính là mã lệnh | `PostingService.post`, `DisbursementRequest.idempotencyKey` |
| BR-12 | Sổ cái append-only: huỷ là ghi thêm bút toán đảo, không sửa bản gốc | `ReversalService`, `JournalEntryRepository` |
| BR-13 | Một bút toán chỉ được đảo đúng một lần | `JournalEntry.markReversedBy` |
| BR-14 | Số dư tính theo chiều thông thường của tài khoản | `BalanceCalculator.balanceOf` |
| BR-15 | Làm tròn đúng một lần, đến đồng, `HALF_UP` | `Money` compact constructor |

Máy trạng thái của lệnh giải ngân (`DisbursementStatus`):

```
PENDING ──► APPROVED ──► POSTING ──► POSTED ──► REVERSED
   │                        │  ▲        
   │                        │  └── POSTING (thử lại — hợp lệ)
   │                        └────► FAILED
   └────► REJECTED
```

`POSTING → POSTING` là chuyển tiếp hợp lệ có chủ đích. Khi gọi ledger bị timeout ta **không biết**
sổ đã ghi hay chưa; đánh `FAILED` lúc đó là báo thất bại cho một khoản tiền có thể đã hạch toán
thật. Lệnh treo lại và người dùng bấm Thử lại, an toàn nhờ BR-11.

---

## API

Số tiền vào ra đều là **chuỗi**, không phải số JSON — JavaScript dùng `float64` cho mọi số.

### `disbursement-service` :8081

Các endpoint có ghi `X-User-Id` là bắt buộc gửi header đó; thiếu thì `400 MISSING_USER_ID`.

| Method | Đường dẫn | Ghi chú |
|---|---|---|
| `GET` | `/api/v1/contracts` | Danh sách khế ước seed, chỉ đọc |
| `POST` | `/api/v1/disbursements` | Tạo lệnh, `X-User-Id`. Qua BR-01…BR-06 |
| `GET` | `/api/v1/disbursements` | Lọc `status`, `contractNo`, `page`, `size` |
| `GET` | `/api/v1/disbursements/{id}` | Kèm khối `preview` khi lệnh còn `PENDING` |
| `POST` | `/api/v1/disbursements/{id}/approve` | `X-User-Id`. Luôn `200` kèm trạng thái thật |
| `POST` | `/api/v1/disbursements/{id}/reject` | `X-User-Id`, bắt buộc `reason` |
| `POST` | `/api/v1/disbursements/{id}/retry` | `X-User-Id`. Chỉ dùng được khi đang `POSTING` |
| `POST` | `/api/v1/disbursements/{id}/reverse` | `X-User-Id`, bắt buộc `reason` |

### `ledger-service` :8082

| Method | Đường dẫn | Ghi chú |
|---|---|---|
| `POST` | `/api/v1/postings` | Ghi sổ. `201` khi tạo mới, `200` khi khoá đã tồn tại |
| `POST` | `/api/v1/postings/preview` | Dựng bút toán, không ghi gì |
| `GET` | `/api/v1/journal-entries` | Lọc `from`, `to`, `accountNo`, `page`, `size` |
| `GET` | `/api/v1/journal-entries/{id}` | |
| `POST` | `/api/v1/journal-entries/{id}/reversal` | Ghi bút toán đảo |
| `GET` | `/api/v1/accounts` | Danh mục kèm số dư, luôn tính lại từ các vế |
| `GET` | `/api/v1/accounts/{accountNo}` | |
| `GET` | `/api/v1/reports/trial-balance` | Tham số `asOf`; trả cờ `balanced` |

### Định dạng lỗi

Cả hai service trả cùng một cấu trúc. `field` chỉ có mặt khi lỗi gắn với một trường cụ thể.

```json
{ "code": "AMOUNT_EXCEEDS_LIMIT", "message": "...", "field": "amount", "traceId": "4de426e5" }
```

| Mã | HTTP | Service |
|---|---|---|
| `CONTRACT_NOT_FOUND` | 404 | disbursement |
| `CONTRACT_NOT_APPROVED` | 409 | disbursement |
| `CONTRACT_ALREADY_DISBURSED` | 409 | disbursement |
| `AMOUNT_EXCEEDS_LIMIT` | 422 | disbursement |
| `SELF_APPROVAL_NOT_ALLOWED` | 403 | disbursement |
| `INVALID_STATE_TRANSITION` | 409 | disbursement |
| `DISBURSEMENT_NOT_FOUND` | 404 | disbursement |
| `MISSING_USER_ID` | 400 | disbursement |
| `LEDGER_UNAVAILABLE` | 503 | disbursement |
| `INVALID_AMOUNT` | 400 | cả hai |
| `ACCOUNT_NOT_FOUND` | 404 | cả hai |
| `ACCOUNT_INACTIVE` | 409 | cả hai |
| `UNBALANCED_ENTRY` | 400 | ledger |
| `RULE_NOT_FOUND` | 404 | ledger |
| `ENTRY_NOT_FOUND` | 404 | ledger |
| `ENTRY_ALREADY_REVERSED` | 409 | ledger |
| `VALIDATION_ERROR` | 400 | cả hai |
| `INTERNAL_ERROR` | 500 | cả hai |

`INTERNAL_ERROR` là lưới an toàn cuối: client nhận một câu đọc được kèm `traceId`, stack trace chỉ
đi vào log.

---

## Dữ liệu khởi tạo

Nạp lại từ đầu mỗi lần khởi động, xem `SeedDataLoader` của mỗi service.

**Khế ước** (`disbursement-service`) — bốn bản ghi đủ để diễn cả đường thành công lẫn hai đường lỗi:

| Mã | Khách hàng | Tài khoản nhận | Hạn mức | Trạng thái |
|---|---|---|---|---|
| `KU-2026-0007` | Nguyễn Văn A | `4211-0001` | 150.000.000 | `APPROVED` |
| `KU-2026-0008` | Trần Thị B | `4211-0002` | 500.000.000 | `APPROVED` |
| `KU-2026-0009` | Lê Văn C | `4211-0003` | 80.000.000 | `DRAFT` |
| `KU-2026-0010` | Nguyễn Văn A | `4211-0001` | 200.000.000 | `CLOSED` |

**Danh mục tài khoản** (`ledger-service`):

| Số hiệu | Tên | Loại | Chiều |
|---|---|---|---|
| `2111-0001` | Cho vay khách hàng | ASSET | DEBIT |
| `4211-0001` … `4211-0003` | Tiền gửi khách hàng | LIABILITY | CREDIT |
| `7010-0001` | Thu phí dịch vụ | REVENUE | CREDIT |
| `5191-0001` | Tài khoản trung gian | ASSET | DEBIT |

**Bảng rule hạch toán** — rule là *dữ liệu*, không phải code. `JournalBuilder` không có một nhánh
rẽ nào theo loại giao dịch; thêm nghiệp vụ mới chỉ là thêm dòng vào bảng này:

| Loại giao dịch | Vế | Bên | Tài khoản | Số tiền |
|---|---|---|---|---|
| `DISBURSEMENT` | 1 | Nợ | Cố định `2111-0001` | Số tiền của lệnh |
| `DISBURSEMENT` | 2 | Có | Lấy từ lệnh: `customerAccountNo` | Số tiền của lệnh |

---

## Chạy

Yêu cầu: **Java 25**, **Maven 3.9+**, và một bản **Node** mà Angular 21 hỗ trợ (đã chạy trên v24.11).

```bash
# Terminal 1 — sổ cái
cd ledger-service
mvn spring-boot:run                 # http://localhost:8082

# Terminal 2 — giải ngân
cd disbursement-service
mvn spring-boot:run                 # http://localhost:8081
```

Hoặc chạy từ jar:

```bash
mvn -f ledger-service/pom.xml package -DskipTests
mvn -f disbursement-service/pom.xml package -DskipTests

java -jar ledger-service/target/ledger-service-1.0.0.jar
java -jar disbursement-service/target/disbursement-service-1.0.0.jar
```

```bash
# Terminal 3 — giao diện
cd frontend
npm install                         # lần đầu
npm start                           # http://localhost:4200
```

Frontend gọi hai backend qua `proxy.conf.json` nên không service nào phải bật CORS. Header
`X-User-Id` do interceptor gắn theo vai trò đang chọn trên thanh tiêu đề; không có màn đăng nhập.

### Ba màn hình

| Route | Nội dung |
|---|---|
| `/disbursements` | Bảng lệnh, lọc theo trạng thái, dialog tạo lệnh. Bấm vào dòng để mở chi tiết |
| `/disbursements/:id` | Chi tiết lệnh, bảng xem trước bút toán, nút duyệt / từ chối / thử lại / huỷ |
| `/ledger` | Cân đối thử kèm cờ `balanced`, số dư tài khoản, danh sách bút toán kèm nhãn đảo |

Màn sổ cái **không** vẽ riêng bảng từng tài khoản của `GET /reports/trial-balance`: endpoint đó
trả `totalDebit`/`totalCredit` theo tài khoản, mà bảng số dư ngay bên dưới đã có đúng hai cột ấy
cộng thêm cột số dư. Hai bảng gần trùng nhau chỉ làm người đọc phải đi so xem chúng khác gì. Phần
cân đối thử giữ lại thứ chỉ nó có: hai tổng toàn hệ thống và cờ `balanced`.

Nút hành động hiện theo trạng thái: `PENDING` cho Duyệt và Từ chối, `POSTING` cho Thử lại,
`POSTED` cho Huỷ lệnh. Trạng thái cuối thì không còn nút nào.

Giao diện dùng **Angular Material 21 với theme M3 riêng** — bảng màu sinh bằng
`ng generate @angular/material:theme-color` từ xanh navy `#12508C`, để trong
[`src/styles/_theme-colors.scss`](frontend/src/styles/_theme-colors.scss). Mật độ đặt `-1` vì cả
ba màn đều là màn tra cứu: nhìn được nhiều dòng cùng lúc quan trọng hơn khoảng thở. Các lớp dùng
chung (`.card`, `.data-table`, `.banner`, `.empty-state`, `.side`) nằm ở
[`src/styles.scss`](frontend/src/styles.scss) chứ không lặp trong từng component, để ba màn trông
như một sản phẩm. Không dùng thêm framework CSS nào ngoài Material.

Khi người đang xem chính là người tạo lệnh, hai nút Duyệt và Từ chối **không hiện**, thay vào đó
là một dải giải thích nguyên tắc bốn mắt. Đây chỉ là bản sao của BR-07 ở phía giao diện, không
phải nơi quy tắc được thi hành: gọi thẳng API duyệt bằng chính `X-User-Id` của người tạo vẫn nhận
`403 SELF_APPROVAL_NOT_ALLOWED` — xem bước 2 của kịch bản demo bên dưới.

Nhãn và thông báo trên giao diện bằng **tiếng Việt**; comment trong mã nguồn bằng **tiếng Anh**.

### Cấu hình

| Thuộc tính | Mặc định | Ý nghĩa |
|---|---|---|
| `ledger.base-url` | `http://localhost:8082` | Địa chỉ ledger mà disbursement gọi tới |
| `ledger.connect-timeout` | `2s` | Để ngắn có chủ đích, xem mục Quyết định thiết kế |
| `ledger.read-timeout` | `3s` | Như trên |

---

## Chạy test

```bash
# Test đơn vị và test API của từng service — chạy độc lập, không cần service kia
mvn -f ledger-service/pom.xml test
mvn -f disbursement-service/pom.xml test

# Test tích hợp hai service: cần jar của ledger trước
mvn -f ledger-service/pom.xml package -DskipTests
mvn -f disbursement-service/pom.xml verify

# Frontend (Vitest)
cd frontend && npm test
```

`TwoServiceIT` khởi động ledger-service như một **tiến trình riêng** từ file jar của nó, chạy
disbursement-service trên cổng ngẫu nhiên, rồi gọi cả hai từ ngoài vào bằng HTTP. Không có đối
tượng nào dùng chung giữa hai bên — đó là lý do bộ test này bắt được những thứ WireMock không bắt
được, vì WireMock chỉ trả về đúng thứ đã tự viết ra. Chúng chạy ở pha `verify` bằng failsafe chứ
không chạy cùng `mvn test`, để `mvn test` của mỗi project giữ được tính độc lập.

Tên test mang mã của nhóm quy tắc nó bảo vệ, ví dụ `LD_09_creditAccountBalanceIsPositive` hay
`DA_02_makerCannotApproveOwnRequest`, để dò ngược từ một test hỏng về đúng quy tắc nghiệp vụ.
`@DisplayName` của mỗi test mô tả đầy đủ tình huống.

### Bản đồ test

| Nhóm | Nội dung | Lớp test | Số test |
|---|---|---|---|
| `LD-01…LD-10` | Tiền, bút toán, số dư ở tầng domain | `MoneyTest`, `JournalEntryTest`, `BalanceCalculatorTest` | 15 |
| `LB-01…LB-06` | Dựng bút toán từ bảng rule | `JournalBuilderTest` | 8 |
| `LP-01…LP-06` | Ghi sổ và chống trùng | `PostingApiTest`, `PostingConcurrencyTest` | 11 |
| `LR-01…LR-06` | Đảo bút toán | `ReversalApiTest` | 7 |
| — | Phía đọc: sổ cái, số dư, cân đối thử | `LedgerQueryApiTest`, `AccountInactiveApiTest` | 9 |
| `DV-01…DV-08` | Sáu điều kiện tạo lệnh | `DisbursementValidatorTest`, `DisbursementApiTest` | 24 |
| `DA-01…DA-07` | Maker-checker và máy trạng thái | `ApprovalApiTest`, `DisbursementRequestTest` | 20 |
| `DL-01…DL-07` | Xử lý lỗi liên service (WireMock) | `LedgerFailureApiTest` | 9 |
| `IT-01…IT-08` | Hai service chạy thật | `TwoServiceIT` | 8 |
| — | Định dạng số tiền ở giao diện | `money.pipe.spec.ts` | 3 |

---

## Kịch bản demo

Chạy sau khi cả hai service đã lên. Toàn bộ kịch bản này cũng chính là nội dung test `IT-08`.

Cả tám bước đều diễn được **qua giao diện**, đường bấm như sau:

| Bước | Thao tác trên giao diện |
|---|---|
| 1 | Vai `maker01` → **Tạo lệnh** → chọn `KU-2026-0007` → nhập số tiền → **Tạo lệnh** |
| 2 | Bấm vào dòng vừa tạo → vẫn vai `maker01` → **không có nút duyệt**, chỉ có dải giải thích. Muốn thấy máy chủ chặn thật thì gọi curl ở bước 2 bên dưới |
| 3 | Đổi vai `checker01` → xem bảng **Xem trước bút toán** → **Duyệt** → chip đổi thành Đã hạch toán |
| 4–5 | Bấm mã bút toán ở ô "Bút toán" → sang màn Sổ cái, bút toán được tô viền xanh |
| 6 | Bước chống trùng cần gọi lại API bằng curl/Postman — xem lệnh bên dưới |
| 7 | Quay lại chi tiết → **Huỷ lệnh** → nhập lý do → Sổ cái có thêm bút toán đảo, số dư về 0 |
| 8 | Về danh sách → **Tạo lệnh** → chọn `KU-2026-0009` → snackbar `CONTRACT_NOT_APPROVED` |

> Trên Windows Git Bash, chuỗi JSON có dấu tiếng Việt viết thẳng sau `-d` đôi khi bị shell làm
> hỏng. Nếu gặp lỗi `VALIDATION_ERROR`, ghi thân request ra file rồi dùng `--data-binary @file.json`.

**1. `maker01` tạo lệnh giải ngân 100.000.000 trên `KU-2026-0007`** → `201`, trạng thái `PENDING`

```bash
curl -X POST http://localhost:8081/api/v1/disbursements \
  -H 'X-User-Id: maker01' -H 'Content-Type: application/json' \
  -d '{"contractNo":"KU-2026-0007","amount":"100000000","customerAccountNo":"4211-0001","valueDate":"2026-08-21"}'
```

**2. Vẫn là `maker01` bấm duyệt** → `403 SELF_APPROVAL_NOT_ALLOWED`

```bash
curl -X POST http://localhost:8081/api/v1/disbursements/DR-2026-0001/approve -H 'X-User-Id: maker01'
```

**3. Xem trước bút toán rồi `checker01` duyệt** → `200`, trạng thái `POSTED`

```bash
curl http://localhost:8081/api/v1/disbursements/DR-2026-0001          # khối "preview"
curl -X POST http://localhost:8081/api/v1/disbursements/DR-2026-0001/approve -H 'X-User-Id: checker01'
```

**4. Sổ cái có bút toán hai vế, cân đối thử `balanced: true`**

```bash
curl http://localhost:8082/api/v1/journal-entries
curl http://localhost:8082/api/v1/reports/trial-balance
```

**5. Số dư — cả hai tài khoản đều dương**

```bash
curl http://localhost:8082/api/v1/accounts
```

| Tài khoản | normalBalance | Số dư |
|---|---|---|
| `2111-0001` Cho vay khách hàng | DEBIT | **+100.000.000** |
| `4211-0001` Tiền gửi khách hàng | CREDIT | **+100.000.000** |

Dùng chung một công thức `Nợ − Có` cho mọi tài khoản sẽ làm tài khoản tiền gửi hiện **−100.000.000**
dù ngân hàng đang thực sự giữ tiền của khách. Đó là lý do `BalanceCalculator` rẽ theo `normalBalance`.

**6. Chống trùng — bước quan trọng nhất.** Gọi lại API hạch toán với **cùng** `idempotencyKey`
(chính là mã lệnh) → `200` kèm đúng bút toán cũ, sổ cái **không** phát sinh thêm bút toán nào:

```bash
curl -X POST http://localhost:8082/api/v1/postings -H 'Content-Type: application/json' \
  -d '{"idempotencyKey":"DR-2026-0001","transactionType":"DISBURSEMENT","valueDate":"2026-08-21","currency":"VND","amount":"100000000","customerAccountNo":"4211-0001","createdBy":"checker01"}'

curl http://localhost:8082/api/v1/journal-entries    # totalElements vẫn là 1
```

Bấm duyệt lần hai trên lệnh đã `POSTED` thì trả `409 INVALID_STATE_TRANSITION` — máy trạng thái
chặn trước khi tới ledger. Cơ chế chống trùng sống ở API hạch toán, không ở API duyệt.

**7. Huỷ lệnh** → sinh bút toán đảo, cân đối thử vẫn cân, số dư về 0

```bash
curl -X POST http://localhost:8081/api/v1/disbursements/DR-2026-0001/reverse \
  -H 'X-User-Id: checker01' -H 'Content-Type: application/json' -d '{"reason":"Huy theo yeu cau"}'

curl http://localhost:8082/api/v1/journal-entries    # 2 bút toán, bản gốc có reversedBy
curl http://localhost:8082/api/v1/accounts           # cả hai tài khoản về 0
```

Bút toán gốc **vẫn còn nguyên trong sổ** với đủ hai vế và vẫn mang `status: POSTED`; nó chỉ được
gắn thêm nhãn `reversedBy`. Khế ước quay về `disbursed: false` và tạo được lệnh mới.

**8. Tạo lệnh trên `KU-2026-0009` (DRAFT)** → `409 CONTRACT_NOT_APPROVED`

### Xem hành vi khi ledger chết

Tắt `ledger-service` rồi bấm Duyệt một lệnh đang `PENDING`. Sau khoảng ba giây (`read-timeout`),
lệnh **giữ nguyên** `POSTING` chứ không thành `FAILED`, và API trả `200`. Bật ledger lên rồi bấm
**Thử lại** — lệnh sang `POSTED` với đúng một bút toán.


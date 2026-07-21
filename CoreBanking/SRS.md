# ĐẶC TẢ YÊU CẦU PHẦN MỀM (SOFTWARE REQUIREMENTS SPECIFICATION - SRS)
## Tính năng: Kiểm soát Hạn mức Giao dịch Ngày (Daily Limit Control) & Cảnh báo

---

## 1. TỔNG QUAN DỰ ÁN & BỐI CẢNH
Hệ thống Core Banking hiện tại quản lý thông tin khách hàng (`Customer`) và tài khoản ngân hàng (`BankAccount`). Trước tình trạng lừa đảo chuyển tiền trực tuyến tăng cao, hệ thống cần bổ sung tính năng **Kiểm soát hạn mức và cảnh báo** nhằm đảm bảo an toàn tài sản cho khách hàng.

Nhiệm vụ chính:
1. Thiết lập hạn mức giao dịch trong ngày (`dailyLimit`) cho mỗi tài khoản ngân hàng (Mặc định 50,000,000 VNĐ).
2. Lưu vết lịch sử giao dịch (`TransactionHistory`).
3. Kiểm soát thời gian thực: Trước khi lưu log giao dịch và trừ tiền, tự động tính tổng số tiền đã chuyển thành công trong ngày hôm nay. Nếu giao dịch mới vượt hạn mức, chặn giao dịch và trả lỗi HTTP Code 429.
4. Cung cấp API cập nhật hạn mức giao dịch theo nhu cầu khách hàng.

---

## 2. THIẾT KẾ CẤU TRÚC LƯU TRỮ (DATA MODEL DESIGN)

### 2.1. Bảng `bank_accounts` (Bổ sung thuộc tính)
- `daily_limit` (DECIMAL(19,4), NOT NULL, Default: `50000000.0000`): Quản lý hạn mức chuyển tiền tối đa trong một ngày.

### 2.2. Bảng `transaction_histories` (Tạo mới)
- `id` (BIGINT, PRIMARY KEY, AUTO_INCREMENT): Định danh giao dịch.
- `source_account_number` (VARCHAR(50), NOT NULL): Số tài khoản chuyển.
- `target_account_number` (VARCHAR(50), NOT NULL): Số tài khoản nhận.
- `amount` (DECIMAL(19,4), NOT NULL): Số tiền giao dịch.
- `transaction_time` (DATETIME, NOT NULL): Thời gian thực hiện giao dịch.
- `status` (VARCHAR(20), NOT NULL): Trạng thái giao dịch (`SUCCESS`, `FAILED`).
- `description` (VARCHAR(255)): Nội dung giao dịch.

### 2.3. Tối ưu hóa Index (Database Indexing Strategy)
Tạo Composite Index để tăng tốc độ tính `SUM(amount)` theo khoảng thời gian ngày:
```sql
CREATE INDEX idx_source_time_status 
ON transaction_histories(source_account_number, transaction_time, status);
```
**Tác dụng**: Giúp truy vấn tính tổng số tiền trong ngày đạt độ phức tạp $O(\log N)$ và trích xuất dữ liệu trực tiếp từ B-Tree Index (Covering Index) mà không cần quét toàn bộ bảng (Full Table Scan).

---

## 3. THUẬT TOÁN TÍNH TỔNG TIỀN VÀ KIỂM TRA HẠN MỨC (PSEUDO-CODE)

### 3.1. Mã giả (Pseudo-code)

```text
ALGORITHM TransferMoneyWithDailyLimitCheck(sourceAccNum, targetAccNum, amount):
    1. INPUT: sourceAccNum, targetAccNum, amount
    2. VALIDATE: sourceAccNum != targetAccNum, amount > 0
    
    3. sourceAccount = FIND BankAccount BY sourceAccNum
       IF sourceAccount IS NULL THEN THROW BusinessException(404, "Tài khoản nguồn không tồn tại")
       
    4. targetAccount = FIND BankAccount BY targetAccNum
       IF targetAccount IS NULL THEN THROW BusinessException(404, "Tài khoản đích không tồn tại")
       
    5. IF sourceAccount.balance < amount THEN
           THROW BusinessException(400, "Số dư tài khoản không đủ")
           
    6. // Xác định khoảng thời gian 24h của ngày hiện tại (00:00:00 -> 23:59:59)
       startOfDay = GET_START_OF_CURRENT_DAY() // YYYY-MM-DD 00:00:00
       endOfDay = GET_END_OF_CURRENT_DAY()     // YYYY-MM-DD 23:59:59.999
       
    7. // Tính tổng số tiền đã giao dịch thành công trong ngày
       todayTotal = EXECUTE_QUERY:
           SELECT COALESCE(SUM(t.amount), 0) 
           FROM TransactionHistory t 
           WHERE t.sourceAccountNumber = sourceAccNum 
             AND t.transactionTime >= startOfDay 
             AND t.transactionTime <= endOfDay 
             AND t.status = 'SUCCESS'
             
    8. newTotal = todayTotal + amount
    
    9. IF sourceAccount.dailyLimit IS NOT NULL AND newTotal > sourceAccount.dailyLimit THEN
           THROW BusinessException(429, "Quý khách đã vượt hạn mức giao dịch trong ngày")
           
   10. // Thực hiện chuyển tiền (Atomic Transaction)
       sourceAccount.balance = sourceAccount.balance - amount
       targetAccount.balance = targetAccount.balance + amount
       SAVE(sourceAccount)
       SAVE(targetAccount)
       
   11. transactionLog = CREATE TransactionHistory(sourceAccNum, targetAccNum, amount, NOW(), 'SUCCESS')
       SAVE(transactionLog)
       
   12. RETURN transactionLog
END ALGORITHM
```

---

## 4. SƠ ĐỒ LUỒNG XỬ LÝ GIAO DỊCH (SEQUENCE DIAGRAM)

```mermaid
sequenceDiagram
    autonumber
    actor Client as Khách hàng / Frontend
    participant Controller as BankAccountController
    participant Service as BankAccountService
    participant TxRepo as TransactionHistoryRepository
    participant AccRepo as BankAccountRepository
    participant DB as MySQL Database

    Client->>Controller: POST /api/v1/bankAccounts/transfer
    Controller->>Service: transfer(TransferRequest)
    Service->>AccRepo: findByAccountNumber(source)
    AccRepo-->>Service: BankAccount (source)
    Service->>AccRepo: findByAccountNumber(target)
    AccRepo-->>Service: BankAccount (target)
    
    Service->>TxRepo: calculateTotalAmountToday(source, startOfDay, endOfDay)
    TxRepo->>DB: SUM(amount) WHERE status='SUCCESS' AND time IN TODAY
    DB-->>TxRepo: todayTotal Amount
    TxRepo-->>Service: todayTotal
    
    alt todayTotal + amount > dailyLimit
        Service-->>Controller: Throw BusinessException(429, "Quý khách đã vượt hạn mức...")
        Controller-->>Client: HTTP 429 Too Many Requests
    else Hạn mức hợp lệ & Số dư đủ
        Service->>DB: Update Balance & Save TransactionHistory
        DB-->>Service: Success
        Service-->>Controller: TransactionHistory object
        Controller-->>Client: HTTP 200 OK (ApiResponse)
    end
```

---

## 5. ĐẶC TẢ API & XỬ LÝ NGOẠI LỆ

### 5.1. API Thực hiện chuyển khoản
- **Endpoint**: `POST /api/v1/bankAccounts/transfer`
- **Request Body**:
```json
{
  "sourceAccountNumber": "ACC123456",
  "targetAccountNumber": "ACC654321",
  "amount": 10000000.0,
  "description": "Chuyển tiền mua sắm"
}
```
- **Response Success (200 OK)**:
```json
{
  "status": 200,
  "message": "Giao dịch chuyển khoản thành công",
  "data": {
    "id": 1,
    "sourceAccountNumber": "ACC123456",
    "targetAccountNumber": "ACC654321",
    "amount": 10000000.0,
    "transactionTime": "2026-07-21T08:00:00",
    "status": "SUCCESS",
    "description": "Chuyển tiền mua sắm"
  }
}
```
- **Response Error Vượt Hạn Mức (429 Too Many Requests)**:
```json
{
  "code": 429,
  "message": "Quý khách đã vượt hạn mức giao dịch trong ngày",
  "data": null
}
```

### 5.2. API Cập nhật hạn mức ngày
- **Endpoint**: `PUT /api/v1/bankAccounts/{accountNumber}/daily-limit`
- **Request Body**:
```json
{
  "dailyLimit": 100000000.0
}
```
- **Response Success (200 OK)**:
```json
{
  "status": 200,
  "message": "Cập nhật hạn mức giao dịch theo ngày thành công",
  "data": {
    "id": 1,
    "accountNumber": "ACC123456",
    "balance": 150000000.0,
    "dailyLimit": 100000000.0
  }
}
```

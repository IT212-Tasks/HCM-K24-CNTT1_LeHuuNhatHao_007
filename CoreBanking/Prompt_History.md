# TẬP HỢP CÁC CÂU PROMPT ĐẦY ĐỦ THÀNH PHẦN (PROMPT HISTORY)
## Dự án: CoreBanking - Tính năng Kiểm soát Hạn mức Giao dịch Ngày (Daily Limit Control)

Tài liệu này ghi lại toàn bộ lịch sử các câu Prompt chuẩn được xây dựng theo mô hình **5 Thành tố Cốt lõi (Mega-Prompt Standard)**:
1. **Role (Vai trò)**: Xác định chuyên môn và góc nhìn làm việc của AI.
2. **Context (Bối cảnh)**: Cung cấp thông tin dự án, cấu trúc hiện tại và yêu cầu nghiệp vụ.
3. **Goals (Mục tiêu)**: Định nghĩa rõ ràng danh sách các nhiệm vụ cụ thể cần hoàn thành.
4. **Constraints (Ràng buộc)**: Giới hạn các quy tắc kỹ thuật, bảo mật, tối ưu hiệu năng và phong cách code.
5. **Output Format (Định dạng đầu ra)**: Cấu trúc câu trả lời mong muốn (Markdown, Code Java, JSON,...).

---

## PROMPT 1: PHÂN TÍCH NGHIỆP VỤ & VIẾT TÀI LIỆU SRS (`SRS.md`)

```text
[ROLE]
Bạn là một System Architect và Senior Business Analyst chuyên nghiệp trong lĩnh vực Banking & Financial Software Development, có 10 năm kinh nghiệm thiết kế hệ thống Core Banking.

[CONTEXT]
Dự án CoreBanking (Java Spring Boot 3.x, Gradle, JPA/Hibernate, MySQL) hiện tại có 2 Entity chính là Customer và BankAccount. Trước tình trạng lừa đảo chuyển tiền trực tuyến gia tăng, Giám đốc Quản trị Rủi ro yêu cầu bổ sung gấp tính năng "Kiểm soát hạn mức và Cảnh báo" cho luồng chuyển khoản.
Yêu cầu nghiệp vụ bao gồm:
1. Mỗi tài khoản BankAccount có hạn mức ngày (Daily Limit) mặc định 50,000,000 VNĐ.
2. Trước khi chuyển tiền, phải tính tổng tiền chuyển thành công trong ngày (từ 00:00:00). Nếu tổng giao dịch mới vượt hạn mức, chặn lại.
3. Hỗ trợ API cập nhật hạn mức ngày.
4. Tối ưu thuật toán truy vấn tổng tiền theo ngày.

[GOALS]
Tạo file tài liệu SRS.md chuẩn hóa với các nội dung:
- Phân tích nghiệp vụ và yêu cầu bài toán.
- Thiết kế cấu trúc lưu trữ cho BankAccount và TransactionHistory.
- Viết thuật toán Mã giả (Pseudo-code) chi tiết tính tổng tiền trong khoảng thời gian 24h ngày hiện tại và kiểm tra Daily Limit.
- Thiết kế Sơ đồ Luồng (Sequence Diagram dạng Mermaid) mô tả chi tiết tương tác giữa Client, Controller, Service, Repository và Database.
- Định tả chi tiết các API endpoints và mã lỗi HTTP 429 Too Many Requests.

[CONSTRAINTS]
- Trình bày dạng Markdown chuyên nghiệp, cấu trúc rõ ràng.
- Đảm bảo thuật toán có chiến lược Indexing tối ưu độ phức tạp O(log N).
- Sử dụng ngôn ngữ Tiếng Việt chuẩn mực ngành ngân hàng.

[OUTPUT FORMAT]
Trả về nội dung file SRS.md đầy đủ tiêu đề, các phần phân tích, bảng dữ liệu, mã giả pseudo-code, và sơ đồ Mermaid.
```

---

## PROMPT 2: THIẾT KẾ ENTITY & REPOSITORY TỐI ƯU CÂU TRUY VẤN SUM()

```text
[ROLE]
Bạn là một Senior Java Backend Developer & Database Specialist chuyên sâu về Spring Data JPA, Hibernate và MySQL Query Optimization.

[CONTEXT]
Bài toán yêu cầu bổ sung trường dailyLimit vào Entity BankAccount và tạo mới Entity TransactionHistory để lưu log các giao dịch chuyển khoản. Cần viết phương thức truy vấn tổng số tiền đã giao dịch thành công trong khoảng 00:00:00 đến 23:59:59 ngày hiện tại của tài khoản chuyển tiền.

[GOALS]
1. Cập nhật Entity BankAccount: Thêm trường dailyLimit kiểu BigDecimal, giá trị mặc định 50.000.000 VNĐ.
2. Tạo Entity TransactionHistory: Có các thuộc tính id, sourceAccountNumber, targetAccountNumber, amount, transactionTime, status, description.
3. Thêm Index Composite @Index(name = "idx_source_time_status", columnList = "source_account_number, transaction_time, status") vào TransactionHistory để tối ưu truy vấn.
4. Tạo TransactionHistoryRepository với câu JPQL sum() tối ưu tính tổng số tiền trong khoảng startTime và endTime:
   @Query("SELECT COALESCE(SUM(t.amount), 0) FROM TransactionHistory t WHERE t.sourceAccountNumber = :accountNumber AND t.transactionTime >= :startTime AND t.transactionTime <= :endTime AND t.status = 'SUCCESS'")

[CONSTRAINTS]
- Sử dụng BigDecimal cho tất cả số tiền để tránh sai số thập phân.
- Không fetch toàn bộ dữ liệu về ứng dụng rồi dùng Stream sum; phải tính SUM() trực tiếp dưới Database bằng JPQL.
- Giữ nguyên cấu trúc code hiện tại, sử dụng Lombok (@Getter, @Setter, @Builder, @NoArgsConstructor, @AllArgsConstructor).

[OUTPUT FORMAT]
Cung cấp mã nguồn Java hoàn chỉnh cho BankAccount.java, TransactionHistory.java, BankAccountRepository.java, và TransactionHistoryRepository.java.
```

---

## PROMPT 3: LẬP TRÌNH TÍNH NĂNG CHUYỂN TIỀN VÀ KIỂM TRA HẠN MỨC TRONG BANKACCOUNTSERVICE

```text
[ROLE]
Bạn là một Lead Backend Engineer chuyên xây dựng Core Transaction Services cho hệ thống Ngân hàng có độ tin cậy và tính nhất quán cao (ACID Compliance).

[CONTEXT]
Hệ thống cần bổ sung logic xử lý giao dịch chuyển khoản và cập nhật hạn mức ngày trong BankAccountService. 
Các bước chuyển tiền:
- Kiểm tra sự tồn tại và trạng thái ACTIVE của 2 tài khoản.
- Kiểm tra tài khoản nguồn có đủ số dư hay không.
- Tính tổng số tiền giao dịch thành công trong ngày hôm nay (từ LocalDate.now().atStartOfDay() đến LocalTime.MAX).
- Nếu todayTotal + amount > dailyLimit, ném BusinessException với code 429 và message "Quý khách đã vượt hạn mức giao dịch trong ngày".
- Trừ tiền tài khoản nguồn, cộng tiền tài khoản đích, lưu thông tin vào TransactionHistory với status SUCCESS.

[GOALS]
1. Viết DTO TransferRequest và UpdateDailyLimitRequest có sử dụng jakarta.validation.constraints (@NotBlank, @NotNull, @DecimalMin).
2. Xây dựng class BankAccountService chứa phương thức @Transactional transfer(TransferRequest request) và @Transactional updateDailyLimit(String accountNumber, BigDecimal newLimit).
3. Đảm bảo logic kiểm tra Daily Limit được thực thi BẮT BUỘC trước khi thực hiện trừ tiền và lưu lịch sử.

[CONSTRAINTS]
- Sử dụng @Transactional để đảm bảo tính toàn vẹn dữ liệu khi giao dịch lỗi.
- Xử lý mốc thời gian chính xác theo ngày hiện tại của máy chủ hệ thống.
- Sử dụng BusinessException(429, "Quý khách đã vượt hạn mức giao dịch trong ngày") để đại diện cho lỗi vượt hạn mức.

[OUTPUT FORMAT]
Trả về mã nguồn Java cho TransferRequest.java, UpdateDailyLimitRequest.java, và BankAccountService.java.
```

---

## PROMPT 4: VIẾT REST CONTROLLER VÀ CẬP NHẬT GLOBAL EXCEPTION HANDLER (HTTP 429/403)

```text
[ROLE]
Bạn là một RESTful API & Application Security Expert trong hệ thống Spring Boot.

[CONTEXT]
Cần public các API chuyển khoản và cập nhật hạn mức qua REST Controller, đồng thời cấu hình Global Exception Handler để khi BusinessException có code 429 xảy ra, Client nhận được đúng HTTP Status Code 429 (Too Many Requests) kèm thông báo chi tiết.

[GOALS]
1. Cập nhật BankAccountController với 2 REST endpoints:
   - POST /api/v1/bankAccounts/transfer -> Gọi bankAccountService.transfer()
   - PUT /api/v1/bankAccounts/{accountNumber}/daily-limit -> Gọi bankAccountService.updateDailyLimit()
2. Cập nhật GlobalExceptionHandler để xử lý BusinessException: Trả về ResponseEntity.status(ex.getCode()) chứa ApiResponse.error(ex.getCode(), ex.getMessage()). Khi code = 429, HTTP Status Code sẽ là 429.

[CONSTRAINTS]
- Sử dụng @Valid cho các Request Body.
- Bọc tất cả kết quả trả về trong đối tượng chuẩn ApiResponse<T>.
- Không phá hỏng các Handler hiện tại trong GlobalExceptionHandler (Validation, AuthenticationException, Exception).

[OUTPUT FORMAT]
Mã nguồn Java chi tiết của BankAccountController.java và GlobalExceptionHandler.java.
```

---

## PROMPT 5: TIẾN HÀNH TESTING, ĐÁNH GIÁ VÀ HOÀN THIỆN NỘP BÀI

```text
[ROLE]
Bạn là một Quality Assurance Lead & Peer Reviewer đánh giá bài thi môn AI Application.

[CONTEXT]
Bài làm gồm 3 nhiệm vụ chính:
- Nhiệm vụ 1: SRS.md (Đặc tả bài toán, Pseudo-code, Sequence diagram).
- Nhiệm vụ 2: Source code Java triển khai Entity, Repository, Service, Controller cho Daily Limit.
- Nhiệm vụ 3: GlobalExceptionHandler trả về HTTP 429 kèm thông báo vượt hạn mức.
- Nhiệm vụ 4: File Prompt_History.md đầy đủ các câu prompt chuẩn 5 thành tố.

[GOALS]
Kiểm tra biên dịch dự án với Gradle (./gradlew compileJava), kiểm tra cấu trúc thư mục và đảm bảo cả 2 file SRS.md và Prompt_History.md đều nằm ở root folder của dự án CoreBanking.

[CONSTRAINTS]
- Dự án phải biên dịch thành công 100% không có lỗi syntax.
- File SRS.md và Prompt_History.md phải nằm đúng thư mục gốc.

[OUTPUT FORMAT]
Báo cáo đánh giá tổng quan, kết quả biên dịch và danh sách các file đã hoàn thành.
```

package com.example.library.service;

import com.example.library.common.BizException;
import com.example.library.common.PageResult;
import com.example.library.common.Paging;
import com.example.library.dto.LoanQuery;
import com.example.library.entity.Book;
import com.example.library.entity.BookCopy;
import com.example.library.entity.Loan;
import com.example.library.entity.Notification;
import com.example.library.entity.User;
import com.example.library.repository.BookCopyRepository;
import com.example.library.repository.BookRepository;
import com.example.library.repository.LoanRepository;
import com.example.library.repository.UserRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 借阅服务：借书 / 还书 / 个人借阅 / 借阅记录查询 / 借阅统计
 */
@Service
public class LoanService {

    private final LoanRepository loanRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final UserRepository userRepository;
    private final ReservationService reservationService;
    private final NotificationService notificationService;

    public LoanService(LoanRepository loanRepository,
                       BookRepository bookRepository,
                       BookCopyRepository bookCopyRepository,
                       UserRepository userRepository,
                       ReservationService reservationService,
                       NotificationService notificationService) {
        this.loanRepository = loanRepository;
        this.bookRepository = bookRepository;
        this.bookCopyRepository = bookCopyRepository;
        this.userRepository = userRepository;
        this.reservationService = reservationService;
        this.notificationService = notificationService;
    }

    /**
     * 借书：事务内完成 写借阅记录 → 副本标记已借出 → 库存 -1 → 完成预约
     */
    @Transactional
    public Map<String, Object> borrow(String userId, String bookId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BizException("图书不存在"));
        if ("已废弃".equals(book.getStatus())) {
            throw new BizException("该图书已废弃，不能借阅");
        }
        int stock = book.getStock() == null ? 0 : book.getStock();
        if (stock <= 0) {
            throw new BizException("《" + book.getTitle() + "》已全部借出，暂无可借副本；可先预约，有副本归还后会收到通知");
        }
        List<BookCopy> available = bookCopyRepository.findAvailableByBookId(bookId);
        if (available.isEmpty()) {
            throw new BizException("该图书暂无可借副本，请稍后再试");
        }
        BookCopy copy = available.get(0);
        User user = userRepository.getReferenceById(userId);
        LocalDateTime now = LocalDateTime.now();
        int days = book.getDays() == null || book.getDays() <= 0 ? 30 : book.getDays();

        Loan loan = new Loan();
        loan.setBookCopy(copy);
        loan.setUser(user);
        loan.setBorrowDate(now);
        loan.setDueDate(now.plusDays(days));
        loan.setStatus("未还");
        loanRepository.save(loan);

        copy.setIsBorrowed(Boolean.TRUE);
        bookCopyRepository.save(copy);
        book.setStock(stock - 1);
        bookRepository.save(book);

        reservationService.completeOnBorrow(userId, bookId);
        return toMap(loan);
    }

    /**
     * 还书：事务内完成 借阅记录已还 → 副本可借 → 库存 +1 → 通知预约用户
     */
    @Transactional
    public Map<String, Object> returnBook(String userId, String copyId) {
        Loan loan = loanRepository.findActiveLoan(userId, copyId, "未还")
                .orElseThrow(() -> new BizException("没有找到该副本的未还借阅记录"));
        LocalDateTime now = LocalDateTime.now();
        loan.setReturnDate(now);
        loan.setStatus("已还");
        loanRepository.save(loan);

        BookCopy copy = loan.getBookCopy();
        copy.setIsBorrowed(Boolean.FALSE);
        bookCopyRepository.save(copy);

        Book book = copy.getBook();
        int stock = book.getStock() == null ? 0 : book.getStock();
        book.setStock(stock + 1);
        bookRepository.save(book);

        // 有可借副本后，按预约顺序通知最靠前的一位用户（SSE 实时推送）
        Notification notification = reservationService.notifyWaiting(book.getId());
        Map<String, Object> result = toMap(loan);
        result.put("notifiedReservation", notification != null);
        return result;
    }

    /** 个人借阅查询：全部 / 未还 / 已还 / 超期 + 日期范围 */
    @Transactional(readOnly = true)
    public PageResult<Map<String, Object>> mine(String userId, String status, String startDate,
                                                String endDate, Integer pageNum, Integer pageSize) {
        Specification<Loan> spec = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user").get("id"), userId));
            appendStatus(predicates, root, cb, status);
            appendDateRange(predicates, root, cb, startDate, endDate);
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<Loan> page = loanRepository.findAll(spec,
                Paging.of(pageNum, pageSize, Sort.by(Sort.Direction.DESC, "borrowDate")));
        List<Map<String, Object>> rows = page.getContent().stream().map(this::toMap).toList();
        return new PageResult<>(rows, page.getTotalElements(), page.getNumber() + 1, page.getSize());
    }

    /** 借阅记录查询（管理员）：关键字、状态、超期、日期范围 多条件组合 + 服务端分页 */
    @Transactional(readOnly = true)
    public PageResult<Map<String, Object>> page(LoanQuery query) {
        Specification<Loan> spec = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
                String like = "%" + query.getKeyword().trim() + "%";
                Join<Loan, User> userJoin = root.join("user");
                Join<Loan, BookCopy> copyJoin = root.join("bookCopy");
                Join<BookCopy, Book> bookJoin = copyJoin.join("book");
                predicates.add(cb.or(cb.like(userJoin.get("name"), like), cb.like(bookJoin.get("title"), like)));
            }
            appendStatus(predicates, root, cb, query.getStatus());
            if (Boolean.TRUE.equals(query.getOverdue())) {
                predicates.add(cb.equal(root.get("status"), "未还"));
                predicates.add(cb.lessThan(root.get("dueDate"), LocalDateTime.now()));
            }
            appendDateRange(predicates, root, cb, query.getStartDate(), query.getEndDate());
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<Loan> page = loanRepository.findAll(spec,
                Paging.of(query.getPageNum(), query.getPageSize(), Sort.by(Sort.Direction.DESC, "borrowDate")));
        List<Map<String, Object>> rows = page.getContent().stream().map(this::toMap).toList();
        return new PageResult<>(rows, page.getTotalElements(), page.getNumber() + 1, page.getSize());
    }

    /** 首页个人借阅汇总 */
    @Transactional(readOnly = true)
    public Map<String, Object> summary(String userId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", loanRepository.countByUserId(userId));
        result.put("unreturned", loanRepository.countByUserIdAndStatus(userId, "未还"));
        result.put("overdue", loanRepository.countOverdueByUserId(userId, LocalDateTime.now()));
        return result;
    }

    /** 借阅统计：按图书类型（没有借阅记录的类型也显示，次数为 0） */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> statsByType() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Object[] row : loanRepository.countGroupByBookType()) {
            counts.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String type : bookRepository.findDistinctTypes()) {
            rows.add(statItem(type, counts.getOrDefault(type, 0L)));
        }
        rows.sort((a, b) -> {
            int compare = Long.compare((Long) b.get("count"), (Long) a.get("count"));
            return compare != 0 ? compare : String.valueOf(a.get("name")).compareTo(String.valueOf(b.get("name")));
        });
        return rows;
    }

    /** 借阅统计：按用户专业 */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> statsByMajor() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Object[] row : loanRepository.countGroupByUserMajor()) {
            counts.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String major : userRepository.findDistinctMajors()) {
            rows.add(statItem(major, counts.getOrDefault(major, 0L)));
        }
        rows.sort((a, b) -> {
            int compare = Long.compare((Long) b.get("count"), (Long) a.get("count"));
            return compare != 0 ? compare : String.valueOf(a.get("name")).compareTo(String.valueOf(b.get("name")));
        });
        return rows;
    }

    /** 首页统计：图书馆整体 + 当前用户 */
    @Transactional(readOnly = true)
    public Map<String, Object> dashboard(String userId) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("books", bookRepository.countByStatusNot("已废弃"));
        map.put("availableStock", bookRepository.sumAvailableStock());
        map.put("users", userRepository.count());
        map.put("loans", loanRepository.count());
        map.put("unreturned", loanRepository.countByStatus("未还"));
        map.put("overdue", loanRepository.countOverdue(LocalDateTime.now()));
        map.put("waitingReservations", reservationService.countWaiting());
        map.put("notifiedReservations", reservationService.countNotified());
        map.put("unreadMessages", notificationService.unreadCount(userId));
        map.put("myLoans", loanRepository.countByUserId(userId));
        map.put("myUnreturned", loanRepository.countByUserIdAndStatus(userId, "未还"));
        map.put("myOverdue", loanRepository.countOverdueByUserId(userId, LocalDateTime.now()));
        return map;
    }

    private Map<String, Object> statItem(String name, long count) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("name", name);
        item.put("count", count);
        return item;
    }

    private void appendStatus(List<Predicate> predicates, Root<Loan> root,
                              jakarta.persistence.criteria.CriteriaBuilder cb, String status) {
        if (status == null || status.isBlank()) {
            return;
        }
        switch (status.trim()) {
            case "未还" -> predicates.add(cb.equal(root.get("status"), "未还"));
            case "已还" -> predicates.add(cb.equal(root.get("status"), "已还"));
            case "超期" -> {
                predicates.add(cb.equal(root.get("status"), "未还"));
                predicates.add(cb.lessThan(root.get("dueDate"), LocalDateTime.now()));
            }
            default -> {
                // 未知状态不限制
            }
        }
    }

    private void appendDateRange(List<Predicate> predicates, Root<Loan> root,
                                 jakarta.persistence.criteria.CriteriaBuilder cb,
                                 String startDate, String endDate) {
        if (startDate != null && !startDate.isBlank()) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("borrowDate"), parseStart(startDate)));
        }
        if (endDate != null && !endDate.isBlank()) {
            predicates.add(cb.lessThanOrEqualTo(root.get("borrowDate"), parseEnd(endDate)));
        }
    }

    private LocalDateTime parseStart(String value) {
        try {
            return LocalDate.parse(value.trim()).atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new BizException("开始日期格式不正确，应为 yyyy-MM-dd");
        }
    }

    private LocalDateTime parseEnd(String value) {
        try {
            return LocalDate.parse(value.trim()).atTime(23, 59, 59);
        } catch (DateTimeParseException e) {
            throw new BizException("结束日期格式不正确，应为 yyyy-MM-dd");
        }
    }

    private Map<String, Object> toMap(Loan loan) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", loan.getId());
        map.put("borrowDate", loan.getBorrowDate());
        map.put("returnDate", loan.getReturnDate());
        map.put("dueDate", loan.getDueDate());
        map.put("status", loan.getStatus());

        boolean overdue = "未还".equals(loan.getStatus()) && loan.getDueDate() != null
                && loan.getDueDate().isBefore(LocalDateTime.now());
        map.put("overdue", overdue);
        map.put("statusText", overdue ? "超期" : loan.getStatus());
        map.put("daysLeft", loan.getDueDate() == null ? null
                : ChronoUnit.DAYS.between(LocalDate.now(), loan.getDueDate().toLocalDate()));

        BookCopy copy = loan.getBookCopy();
        if (copy != null) {
            map.put("copyId", copy.getId());
            Book book = copy.getBook();
            if (book != null) {
                map.put("bookId", book.getId());
                map.put("title", book.getTitle());
                map.put("author", book.getAuthor());
                map.put("type", book.getType());
                map.put("publisher", book.getPublisher());
                map.put("bookDays", book.getDays());
            }
        }
        User user = loan.getUser();
        if (user != null) {
            map.put("userId", user.getId());
            map.put("userName", user.getName());
            map.put("userRole", user.getRole());
            map.put("userMajor", user.getMajor());
            map.put("userPhone", user.getPhone());
        }
        return map;
    }
}
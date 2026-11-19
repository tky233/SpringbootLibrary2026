package com.example.library.service;

import com.example.library.common.BizException;
import com.example.library.common.PageResult;
import com.example.library.common.Paging;
import com.example.library.dto.ReservationQuery;
import com.example.library.entity.Attachment;
import com.example.library.entity.Book;
import com.example.library.entity.Notification;
import com.example.library.entity.Reservation;
import com.example.library.entity.User;
import com.example.library.repository.AttachmentRepository;
import com.example.library.repository.BookRepository;
import com.example.library.repository.ReservationRepository;
import com.example.library.repository.UserRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 图书预约服务
 *
 * 规则：
 *  1. 只有当图书 stock = 0（没有可借副本）时才允许预约；
 *  2. 同一用户对同一本书只能有一个「等待中 / 已通知」的预约；
 *  3. 有副本归还或新增副本后，按预约时间顺序通知最靠前的一位用户；
 *  4. 被通知的用户借到书后，预约状态改为「已完成」。
 */
@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final AttachmentRepository attachmentRepository;
    private final NotificationService notificationService;

    public ReservationService(ReservationRepository reservationRepository,
                              BookRepository bookRepository,
                              UserRepository userRepository,
                              AttachmentRepository attachmentRepository,
                              NotificationService notificationService) {
        this.reservationRepository = reservationRepository;
        this.bookRepository = bookRepository;
        this.userRepository = userRepository;
        this.attachmentRepository = attachmentRepository;
        this.notificationService = notificationService;
    }

    /** 创建预约 */
    @Transactional
    public Map<String, Object> create(String userId, String bookId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BizException("图书不存在"));
        if ("已废弃".equals(book.getStatus())) {
            throw new BizException("该图书已废弃，不能预约");
        }
        int stock = book.getStock() == null ? 0 : book.getStock();
        if (stock > 0) {
            throw new BizException("《" + book.getTitle() + "》目前有可借副本，可以直接借阅，无需预约");
        }
        List<Reservation> active = reservationRepository.findActiveByUserAndBook(userId, bookId,
                List.of(Reservation.STATUS_WAITING, Reservation.STATUS_NOTIFIED));
        if (!active.isEmpty()) {
            throw new BizException("你已经预约过《" + book.getTitle() + "》，请勿重复预约");
        }
        long waitingCount = reservationRepository.countByBookAndStatus(bookId, Reservation.STATUS_WAITING);
        Reservation reservation = new Reservation();
        reservation.setUser(userRepository.getReferenceById(userId));
        reservation.setBook(book);
        reservation.setStatus(Reservation.STATUS_WAITING);
        reservation.setQueueNo((int) waitingCount + 1);
        reservationRepository.save(reservation);
        return toMap(reservation);
    }

    /** 用户取消预约 */
    @Transactional
    public void cancel(String id, String userId) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new BizException("预约记录不存在"));
        if (!reservation.getUser().getId().equals(userId)) {
            throw new BizException("只能取消自己的预约");
        }
        if (!Reservation.STATUS_WAITING.equals(reservation.getStatus())
                && !Reservation.STATUS_NOTIFIED.equals(reservation.getStatus())) {
            throw new BizException("当前预约状态为「" + reservation.getStatus() + "」，不能取消");
        }
        reservation.setStatus(Reservation.STATUS_CANCELED);
        reservation.setFinishTime(LocalDateTime.now());
        reservationRepository.save(reservation);
    }

    /** 用户借到书后，把该用户对这本书的预约标记为已完成 */
    @Transactional
    public void completeOnBorrow(String userId, String bookId) {
        List<Reservation> active = reservationRepository.findActiveByUserAndBook(userId, bookId,
                List.of(Reservation.STATUS_WAITING, Reservation.STATUS_NOTIFIED));
        LocalDateTime now = LocalDateTime.now();
        for (Reservation reservation : active) {
            reservation.setStatus(Reservation.STATUS_FINISHED);
            reservation.setFinishTime(now);
            reservationRepository.save(reservation);
        }
    }

    /**
     * 有可借副本时通知排队最靠前的预约用户。
     * 每新增一个可借副本，最多通知一位用户。
     */
    @Transactional
    public Notification notifyWaiting(String bookId) {
        Book book = bookRepository.findById(bookId).orElse(null);
        if (book == null) {
            return null;
        }
        int stock = book.getStock() == null ? 0 : book.getStock();
        long notified = reservationRepository.countByBookAndStatus(bookId, Reservation.STATUS_NOTIFIED);
        if (stock <= notified) {
            return null;
        }
        List<Reservation> waiting = reservationRepository.findByBookAndStatus(bookId, Reservation.STATUS_WAITING);
        if (waiting.isEmpty()) {
            return null;
        }
        Reservation first = waiting.get(0);
        first.setStatus(Reservation.STATUS_NOTIFIED);
        first.setNotifyTime(LocalDateTime.now());
        reservationRepository.save(first);
        return notificationService.send(
                first.getUser().getId(),
                "预约到书通知",
                "你预约的《" + book.getTitle() + "》已有可借副本，请尽快借阅。",
                Notification.TYPE_RESERVATION,
                first.getId()
        );
    }

    /** 我的预约：分页 + 状态筛选 */
    @Transactional(readOnly = true)
    public PageResult<Map<String, Object>> mine(String userId, String status, Integer pageNum, Integer pageSize) {
        Specification<Reservation> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user").get("id"), userId));
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), status.trim()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<Reservation> page = reservationRepository.findAll(spec,
                Paging.of(pageNum, pageSize, Sort.by(Sort.Direction.DESC, "createTime")));
        List<Map<String, Object>> rows = page.getContent().stream().map(this::toMap).toList();
        return new PageResult<>(rows, page.getTotalElements(), page.getNumber() + 1, page.getSize());
    }

    /** 预约记录管理（管理员 / 操作员）：分页 + 多条件 */
    @Transactional(readOnly = true)
    public PageResult<Map<String, Object>> page(ReservationQuery query) {
        Specification<Reservation> spec = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query.getStatus() != null && !query.getStatus().isBlank()) {
                predicates.add(cb.equal(root.get("status"), query.getStatus().trim()));
            }
            if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
                String like = "%" + query.getKeyword().trim() + "%";
                Join<Reservation, Book> book = root.join("book");
                Join<Reservation, User> user = root.join("user");
                predicates.add(cb.or(cb.like(book.get("title"), like), cb.like(user.get("name"), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<Reservation> page = reservationRepository.findAll(spec,
                Paging.of(query.getPageNum(), query.getPageSize(), Sort.by(Sort.Direction.DESC, "createTime")));
        List<Map<String, Object>> rows = page.getContent().stream().map(this::toMap).toList();
        return new PageResult<>(rows, page.getTotalElements(), page.getNumber() + 1, page.getSize());
    }

    @Transactional(readOnly = true)
    public long countWaiting() {
        return reservationRepository.countByStatus(Reservation.STATUS_WAITING);
    }

    @Transactional(readOnly = true)
    public long countNotified() {
        return reservationRepository.countByStatus(Reservation.STATUS_NOTIFIED);
    }

    private Map<String, Object> toMap(Reservation reservation) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", reservation.getId());
        map.put("status", reservation.getStatus());
        map.put("queueNo", reservation.getQueueNo());
        map.put("createTime", reservation.getCreateTime());
        map.put("notifyTime", reservation.getNotifyTime());
        map.put("finishTime", reservation.getFinishTime());
        Book book = reservation.getBook();
        if (book != null) {
            map.put("bookId", book.getId());
            map.put("bookTitle", book.getTitle());
            map.put("author", book.getAuthor());
            map.put("type", book.getType());
            map.put("stock", book.getStock());
            map.put("coverUrl", coverOf(book.getId()));
        }
        User user = reservation.getUser();
        if (user != null) {
            map.put("userId", user.getId());
            map.put("userName", user.getName());
            map.put("userRole", user.getRole());
            map.put("userPhone", user.getPhone());
            map.put("userMajor", user.getMajor());
        }
        return map;
    }

    private String coverOf(String bookId) {
        return attachmentRepository
                .findFirstByBizTypeAndBizIdAndImageType(Attachment.BIZ_BOOK, bookId, Attachment.TYPE_COVER)
                .map(Attachment::getUrl)
                .orElse(null);
    }
}
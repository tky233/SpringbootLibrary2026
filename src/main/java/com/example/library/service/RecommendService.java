package com.example.library.service;

import com.example.library.common.BizException;
import com.example.library.common.PageResult;
import com.example.library.common.Paging;
import com.example.library.dto.RecommendQuery;
import com.example.library.dto.RecommendRequest;
import com.example.library.dto.ReviewRequest;
import com.example.library.entity.Book;
import com.example.library.entity.BookCopy;
import com.example.library.entity.BookRecommend;
import com.example.library.entity.Notification;
import com.example.library.entity.User;
import com.example.library.repository.BookCopyRepository;
import com.example.library.repository.BookRecommendRepository;
import com.example.library.repository.BookRepository;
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
 * 推荐图书 / 审阅图书记录
 */
@Service
public class RecommendService {

    private final BookRecommendRepository recommendRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public RecommendService(BookRecommendRepository recommendRepository,
                            BookRepository bookRepository,
                            BookCopyRepository bookCopyRepository,
                            UserRepository userRepository,
                            NotificationService notificationService) {
        this.recommendRepository = recommendRepository;
        this.bookRepository = bookRepository;
        this.bookCopyRepository = bookCopyRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    /**
     * 推荐图书：图书馆已有同名图书时返回该书信息，否则提交审核
     */
    @Transactional
    public Map<String, Object> add(String userId, RecommendRequest request) {
        if (request.getBookName() == null || request.getBookName().isBlank()) {
            throw new BizException("请输入书名");
        }
        String bookName = request.getBookName().trim();
        Book existing = bookRepository.findFirstByTitle(bookName).orElse(null);
        if (existing != null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("exists", true);
            result.put("message", "图书馆已有《" + bookName + "》，无需推荐，可直接借阅");
            result.put("book", baseBook(existing));
            return result;
        }
        BookRecommend recommend = new BookRecommend();
        recommend.setUser(userRepository.getReferenceById(userId));
        recommend.setBookName(bookName);
        recommend.setAuthor(request.getAuthor());
        recommend.setPublisher(request.getPublisher());
        recommend.setPrice(request.getPrice());
        recommend.setStatus("待审核");
        recommendRepository.save(recommend);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("exists", false);
        result.put("message", "推荐已提交，等待管理员审阅");
        result.put("recommend", toMap(recommend));
        return result;
    }

    /** 我的推荐（教师） */
    @Transactional(readOnly = true)
    public PageResult<Map<String, Object>> mine(String userId, Integer pageNum, Integer pageSize) {
        Specification<BookRecommend> spec = (root, query, cb) ->
                cb.equal(root.get("user").get("id"), userId);
        Page<BookRecommend> page = recommendRepository.findAll(spec,
                Paging.of(pageNum, pageSize, Sort.by(Sort.Direction.DESC, "createTime")));
        List<Map<String, Object>> rows = page.getContent().stream().map(this::toMap).toList();
        return new PageResult<>(rows, page.getTotalElements(), page.getNumber() + 1, page.getSize());
    }

    /** 推荐列表（管理员）：状态 + 关键字 组合查询 */
    @Transactional(readOnly = true)
    public PageResult<Map<String, Object>> page(RecommendQuery query) {
        Specification<BookRecommend> spec = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query.getStatus() != null && !query.getStatus().isBlank()) {
                predicates.add(cb.equal(root.get("status"), query.getStatus().trim()));
            }
            if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
                String like = "%" + query.getKeyword().trim() + "%";
                Join<BookRecommend, User> userJoin = root.join("user");
                predicates.add(cb.or(cb.like(root.get("bookName"), like), cb.like(userJoin.get("name"), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<BookRecommend> page = recommendRepository.findAll(spec,
                Paging.of(query.getPageNum(), query.getPageSize(), Sort.by(Sort.Direction.DESC, "createTime")));
        List<Map<String, Object>> rows = page.getContent().stream().map(this::toMap).toList();
        return new PageResult<>(rows, page.getTotalElements(), page.getNumber() + 1, page.getSize());
    }

    /** 审阅通过：加入图书列表并按库存生成副本 */
    @Transactional
    public Map<String, Object> approve(String recommendId, ReviewRequest request) {
        BookRecommend recommend = recommendRepository.findById(recommendId)
                .orElseThrow(() -> new BizException("推荐记录不存在"));
        if (!"待审核".equals(recommend.getStatus())) {
            throw new BizException("该推荐已审阅，不能重复操作");
        }
        Book book = new Book();
        book.setTitle(recommend.getBookName());
        book.setAuthor(recommend.getAuthor());
        book.setPublisher(recommend.getPublisher());
        book.setType(request.getType() == null || request.getType().isBlank() ? "其他" : request.getType().trim());
        book.setDays(request.getDays() == null || request.getDays() <= 0 ? 30 : request.getDays());
        book.setPrice(recommend.getPrice() == null ? 0D : recommend.getPrice());
        int stock = request.getStock() == null || request.getStock() < 1 ? 1 : request.getStock();
        book.setStock(stock);
        book.setStatus("正常");
        book.setIntroduction("由 " + recommend.getUser().getName() + " 推荐，管理员审阅后入库");
        bookRepository.save(book);
        for (int i = 0; i < stock; i++) {
            BookCopy copy = new BookCopy();
            copy.setBook(book);
            copy.setIsBorrowed(Boolean.FALSE);
            bookCopyRepository.save(copy);
        }
        recommend.setStatus("已通过");
        recommend.setReason(null);
        recommendRepository.save(recommend);

        notificationService.send(recommend.getUser().getId(), "推荐图书已入库",
                "你推荐的《" + book.getTitle() + "》已通过审阅并加入图书馆藏。",
                Notification.TYPE_SYSTEM, recommend.getId());

        Map<String, Object> result = baseBook(book);
        result.put("recommendId", recommend.getId());
        return result;
    }

    /** 驳回推荐 */
    @Transactional
    public void reject(String recommendId, String reason) {
        BookRecommend recommend = recommendRepository.findById(recommendId)
                .orElseThrow(() -> new BizException("推荐记录不存在"));
        if (!"待审核".equals(recommend.getStatus())) {
            throw new BizException("该推荐已审阅，不能重复操作");
        }
        if (reason == null || reason.isBlank()) {
            throw new BizException("请填写驳回理由");
        }
        recommend.setStatus("已驳回");
        recommend.setReason(reason.trim());
        recommendRepository.save(recommend);

        notificationService.send(recommend.getUser().getId(), "推荐图书被驳回",
                "你推荐的《" + recommend.getBookName() + "》未通过审阅，理由：" + reason.trim(),
                Notification.TYPE_SYSTEM, recommend.getId());
    }

    private Map<String, Object> toMap(BookRecommend recommend) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", recommend.getId());
        map.put("bookName", recommend.getBookName());
        map.put("author", recommend.getAuthor());
        map.put("publisher", recommend.getPublisher());
        map.put("price", recommend.getPrice());
        map.put("status", recommend.getStatus());
        map.put("reason", recommend.getReason());
        map.put("createTime", recommend.getCreateTime());
        User user = recommend.getUser();
        if (user != null) {
            map.put("userId", user.getId());
            map.put("userName", user.getName());
            map.put("userRole", user.getRole());
            map.put("userMajor", user.getMajor());
        }
        return map;
    }

    private Map<String, Object> baseBook(Book book) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", book.getId());
        map.put("title", book.getTitle());
        map.put("author", book.getAuthor());
        map.put("type", book.getType());
        map.put("publisher", book.getPublisher());
        map.put("days", book.getDays());
        map.put("price", book.getPrice());
        map.put("stock", book.getStock());
        map.put("status", book.getStatus());
        map.put("introduction", book.getIntroduction());
        map.put("createTime", book.getCreateTime());
        return map;
    }
}
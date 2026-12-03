package com.example.library.service;

import com.example.library.common.BizException;
import com.example.library.common.PageResult;
import com.example.library.common.Paging;
import com.example.library.dto.BookForm;
import com.example.library.dto.BookQuery;
import com.example.library.entity.Attachment;
import com.example.library.entity.Book;
import com.example.library.entity.BookCopy;
import com.example.library.entity.Reservation;
import com.example.library.repository.AttachmentRepository;
import com.example.library.repository.BookCopyRepository;
import com.example.library.repository.BookRepository;
import com.example.library.repository.LoanRepository;
import com.example.library.repository.ReservationRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 图书服务：多条件分页查询、增删改、副本管理、封面与相关图片
 */
@Service
public class BookService {

    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final AttachmentRepository attachmentRepository;
    private final LoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final FileStorageService fileStorageService;
    private final ReservationService reservationService;
    private final com.example.library.ai.BookSemanticService bookSemanticService;

    public BookService(BookRepository bookRepository,
                       BookCopyRepository bookCopyRepository,
                       AttachmentRepository attachmentRepository,
                       LoanRepository loanRepository,
                       ReservationRepository reservationRepository,
                       FileStorageService fileStorageService,
                       ReservationService reservationService,
                       com.example.library.ai.BookSemanticService bookSemanticService) {
        this.bookRepository = bookRepository;
        this.bookCopyRepository = bookCopyRepository;
        this.attachmentRepository = attachmentRepository;
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.fileStorageService = fileStorageService;
        this.reservationService = reservationService;
        this.bookSemanticService = bookSemanticService;
    }

    /** 图书分页 + 多条件组合查询 */
    @Transactional(readOnly = true)
    public PageResult<Map<String, Object>> page(BookQuery query) {
        Specification<Book> spec = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (hasText(query.getKeyword())) {
                String like = "%" + query.getKeyword().trim() + "%";
                predicates.add(cb.or(
                        cb.like(root.get("title"), like),
                        cb.like(root.get("author"), like),
                        cb.like(root.get("type"), like),
                        cb.like(root.get("publisher"), like)
                ));
            }
            if (hasText(query.getTitle())) {
                predicates.add(cb.like(root.get("title"), "%" + query.getTitle().trim() + "%"));
            }
            if (hasText(query.getAuthor())) {
                predicates.add(cb.like(root.get("author"), "%" + query.getAuthor().trim() + "%"));
            }
            if (hasText(query.getType())) {
                predicates.add(cb.equal(root.get("type"), query.getType().trim()));
            }
            if (hasText(query.getPublisher())) {
                predicates.add(cb.like(root.get("publisher"), "%" + query.getPublisher().trim() + "%"));
            }
            if (hasText(query.getStatus())) {
                predicates.add(cb.equal(root.get("status"), query.getStatus().trim()));
            }
            if (Boolean.TRUE.equals(query.getAvailableOnly())) {
                predicates.add(cb.equal(root.get("status"), "正常"));
                predicates.add(cb.greaterThan(root.get("stock"), 0));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<Book> page = bookRepository.findAll(spec,
                Paging.of(query.getPageNum(), query.getPageSize(),
                        Sort.by(Sort.Order.desc("createTime"), Sort.Order.desc("id"))));
        List<Map<String, Object>> rows = decorate(page.getContent());
        return new PageResult<>(rows, page.getTotalElements(), page.getNumber() + 1, page.getSize());
    }

    /** 图书详情：基本信息 + 图片 + 副本 + 预约数量 */
    @Transactional(readOnly = true)
    public Map<String, Object> detail(String bookId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BizException("图书不存在"));
        Map<String, Object> map = baseMap(book);
        List<Attachment> attachments = attachmentRepository
                .findByBizTypeAndBizIdOrderByImageTypeDescSortNoAsc(Attachment.BIZ_BOOK, bookId);
        List<Map<String, Object>> images = new ArrayList<>();
        Attachment cover = null;
        for (Attachment attachment : attachments) {
            if (Attachment.TYPE_COVER.equals(attachment.getImageType()) && cover == null) {
                cover = attachment;
            } else {
                images.add(imageMap(attachment));
            }
        }
        map.put("coverUrl", cover == null ? null : cover.getUrl());
        map.put("coverId", cover == null ? null : cover.getId());
        map.put("images", images);
        map.put("copyCount", bookCopyRepository.countByBookId(bookId));
        map.put("borrowedCount", bookCopyRepository.countBorrowedByBookId(bookId));
        map.put("reservedCount", reservationRepository.countByBookAndStatuses(bookId,
                List.of(Reservation.STATUS_WAITING, Reservation.STATUS_NOTIFIED)));
        map.put("copies", copyMaps(bookId));
        return map;
    }

    /** 新增图书：保存图书 → 按库存生成副本 → 保存封面/相关图片 */
    @Transactional
    public Map<String, Object> create(BookForm form, MultipartFile cover, MultipartFile[] images) {
        validate(form);
        int stock = form.getStock() == null ? 1 : form.getStock();
        if (stock < 1) {
            throw new BizException("库存必须大于 0");
        }
        Book book = new Book();
        applyForm(book, form);
        book.setStock(stock);
        book.setStatus("正常");
        bookRepository.save(book);

        for (int i = 0; i < stock; i++) {
            BookCopy copy = new BookCopy();
            copy.setBook(book);
            copy.setIsBorrowed(Boolean.FALSE);
            bookCopyRepository.save(copy);
        }
        saveAttachments(book.getId(), cover, images);
        // 作业四：入库后异步生成语义向量（若标签为空还会按规则补标签与书架位置）
        bookSemanticService.scheduleIndex(book.getId());
        return detail(book.getId());
    }

    /** 编辑图书：只修改基本信息；可选替换封面、追加相关图片 */
    @Transactional
    public Map<String, Object> update(String bookId, BookForm form, MultipartFile cover, MultipartFile[] images) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BizException("图书不存在"));
        if ("已废弃".equals(book.getStatus())) {
            throw new BizException("已废弃的图书不能编辑");
        }
        validate(form);
        applyForm(book, form);
        bookRepository.save(book);

        if (cover != null && !cover.isEmpty()) {
            Attachment oldCover = attachmentRepository
                    .findFirstByBizTypeAndBizIdAndImageType(Attachment.BIZ_BOOK, bookId, Attachment.TYPE_COVER)
                    .orElse(null);
            Attachment newCover = fileStorageService.storeBookImage(cover, bookId, Attachment.TYPE_COVER, 0);
            if (newCover != null) {
                attachmentRepository.save(newCover);
            }
            if (oldCover != null) {
                attachmentRepository.delete(oldCover);
                fileStorageService.deleteQuietly(oldCover);
            }
        }
        if (images != null && images.length > 0) {
            int sortNo = nextSortNo(bookId);
            for (MultipartFile image : images) {
                if (image == null || image.isEmpty()) {
                    continue;
                }
                Attachment attachment = fileStorageService.storeBookImage(
                        image, bookId, Attachment.TYPE_RELATED, sortNo++);
                if (attachment != null) {
                    attachmentRepository.save(attachment);
                }
            }
        }
        // 作业四：图书信息变化后重建语义索引，保证智能搜索与 AI 助手拿到的是最新数据
        bookSemanticService.scheduleIndex(bookId);
        return detail(bookId);
    }

    /** 删除某张图片（封面或相关图片） */
    @Transactional
    public void deleteImage(String bookId, String attachmentId) {
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new BizException("图片不存在"));
        if (!Attachment.BIZ_BOOK.equals(attachment.getBizType()) || !bookId.equals(attachment.getBizId())) {
            throw new BizException("图片与图书不匹配");
        }
        attachmentRepository.delete(attachment);
        fileStorageService.deleteQuietly(attachment);
    }

    /** 废弃图书：有外借副本或未还记录时不能废弃 */
    @Transactional
    public void scrap(String bookId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BizException("图书不存在"));
        if ("已废弃".equals(book.getStatus())) {
            throw new BizException("该图书已经是废弃状态");
        }
        long unreturned = loanRepository.countUnreturnedByBookId(bookId);
        long borrowedCopies = bookCopyRepository.countBorrowedByBookId(bookId);
        if (unreturned > 0 || borrowedCopies > 0) {
            throw new BizException("《" + book.getTitle() + "》还有外借副本未归还，全部归还后才能废弃");
        }
        book.setStatus("已废弃");
        bookRepository.save(book);
    }

    /** 图书副本列表 */
    @Transactional(readOnly = true)
    public Map<String, Object> copies(String bookId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BizException("图书不存在"));
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("bookId", book.getId());
        map.put("title", book.getTitle());
        map.put("stock", book.getStock());
        map.put("borrowed", bookCopyRepository.countBorrowedByBookId(bookId));
        map.put("copies", copyMaps(bookId));
        return map;
    }

    /** 新增副本：库存 +1；若有预约用户则通知 */
    @Transactional
    public Map<String, Object> addCopy(String bookId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BizException("图书不存在"));
        BookCopy copy = new BookCopy();
        copy.setBook(book);
        copy.setIsBorrowed(Boolean.FALSE);
        bookCopyRepository.save(copy);
        book.setStock((book.getStock() == null ? 0 : book.getStock()) + 1);
        bookRepository.save(book);
        boolean notified = reservationService.notifyWaiting(bookId) != null;
        Map<String, Object> result = copies(bookId);
        result.put("notifiedReservation", notified);
        return result;
    }

    /** 删除副本：借阅中或存在借阅历史的副本不能删除，删除后库存 -1 */
    @Transactional
    public Map<String, Object> deleteCopy(String copyId) {
        BookCopy copy = bookCopyRepository.findById(copyId)
                .orElseThrow(() -> new BizException("副本不存在"));
        if (Boolean.TRUE.equals(copy.getIsBorrowed())) {
            throw new BizException("该副本正在借阅中，不能删除");
        }
        long history = loanRepository.countByCopyId(copyId);
        if (history > 0) {
            throw new BizException("该副本存在 " + history + " 条借阅记录，为保证借阅历史完整不能删除");
        }
        Book book = copy.getBook();
        bookCopyRepository.delete(copy);
        book.setStock(Math.max(0, (book.getStock() == null ? 0 : book.getStock()) - 1));
        bookRepository.save(book);
        return copies(book.getId());
    }

    /** 全部图书类型 */
    @Transactional(readOnly = true)
    public List<String> types() {
        return bookRepository.findDistinctTypes();
    }

    // ==================== 内部辅助 ====================

    private void validate(BookForm form) {
        if (!hasText(form.getTitle())) {
            throw new BizException("请输入书名");
        }
        if (form.getTitle().trim().length() > 30) {
            throw new BizException("书名不能超过 30 个字符");
        }
        if (!hasText(form.getAuthor())) {
            throw new BizException("请输入作者");
        }
        if (!hasText(form.getType())) {
            throw new BizException("请输入图书类型");
        }
        if (!hasText(form.getPublisher())) {
            throw new BizException("请输入出版社");
        }
        if (form.getDays() == null || form.getDays() <= 0) {
            throw new BizException("还书期限必须大于 0 天");
        }
        if (form.getPrice() != null && form.getPrice() < 0) {
            throw new BizException("价格不能为负数");
        }
    }

    private void applyForm(Book book, BookForm form) {
        book.setTitle(form.getTitle().trim());
        book.setAuthor(form.getAuthor().trim());
        book.setType(form.getType().trim());
        book.setPublisher(form.getPublisher().trim());
        book.setDays(form.getDays());
        book.setPrice(form.getPrice() == null ? 0D : form.getPrice());
        book.setIntroduction(form.getIntroduction() == null ? null : form.getIntroduction().trim());
        // 作业四：标签可由「AI 智能分类」按钮自动填充，位置留空时按类型推导书架
        book.setTags(hasText(form.getTags()) ? form.getTags().trim() : null);
        book.setLocation(hasText(form.getLocation())
                ? form.getLocation().trim()
                : com.example.library.ai.LibraryTaxonomy.shelfOf(form.getType().trim(), form.getTags()));
    }

    private void saveAttachments(String bookId, MultipartFile cover, MultipartFile[] images) {
        if (cover != null && !cover.isEmpty()) {
            Attachment attachment = fileStorageService.storeBookImage(cover, bookId, Attachment.TYPE_COVER, 0);
            if (attachment != null) {
                attachmentRepository.save(attachment);
            }
        }
        if (images != null) {
            int sortNo = 0;
            for (MultipartFile image : images) {
                if (image == null || image.isEmpty()) {
                    continue;
                }
                Attachment attachment = fileStorageService.storeBookImage(
                        image, bookId, Attachment.TYPE_RELATED, sortNo++);
                if (attachment != null) {
                    attachmentRepository.save(attachment);
                }
            }
        }
    }

    private int nextSortNo(String bookId) {
        return attachmentRepository.findByBizTypeAndBizId(Attachment.BIZ_BOOK, bookId).stream()
                .filter(item -> Attachment.TYPE_RELATED.equals(item.getImageType()))
                .map(Attachment::getSortNo)
                .filter(java.util.Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(0) + 1;
    }

    private List<Map<String, Object>> decorate(List<Book> books) {
        if (books.isEmpty()) {
            return List.of();
        }
        List<String> ids = books.stream().map(Book::getId).toList();
        Map<String, long[]> copyStats = new HashMap<>();
        for (Object[] row : bookCopyRepository.countGroupByBookIds(ids)) {
            copyStats.put(String.valueOf(row[0]), new long[]{
                    ((Number) row[1]).longValue(),
                    row[2] == null ? 0L : ((Number) row[2]).longValue()
            });
        }
        Map<String, List<Attachment>> attachmentMap = new HashMap<>();
        for (Attachment attachment : attachmentRepository.findByBizTypeAndBizIdIn(Attachment.BIZ_BOOK, ids)) {
            attachmentMap.computeIfAbsent(attachment.getBizId(), key -> new ArrayList<>()).add(attachment);
        }
        Map<String, Long> reservationCounts = new HashMap<>();
        for (Object[] row : reservationRepository.countGroupByBookIds(ids,
                List.of(Reservation.STATUS_WAITING, Reservation.STATUS_NOTIFIED))) {
            reservationCounts.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        List<Map<String, Object>> rows = new ArrayList<>(books.size());
        for (Book book : books) {
            Map<String, Object> map = baseMap(book);
            long[] stats = copyStats.getOrDefault(book.getId(), new long[]{0L, 0L});
            map.put("copyCount", stats[0]);
            map.put("borrowedCount", stats[1]);
            map.put("reservedCount", reservationCounts.getOrDefault(book.getId(), 0L));
            List<Attachment> attachments = attachmentMap.getOrDefault(book.getId(), List.of());
            String coverUrl = attachments.stream()
                    .filter(item -> Attachment.TYPE_COVER.equals(item.getImageType()))
                    .map(Attachment::getUrl)
                    .findFirst().orElse(null);
            long relatedCount = attachments.stream()
                    .filter(item -> Attachment.TYPE_RELATED.equals(item.getImageType()))
                    .count();
            map.put("coverUrl", coverUrl);
            map.put("imageCount", relatedCount);
            rows.add(map);
        }
        return rows;
    }

    private Map<String, Object> baseMap(Book book) {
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
        map.put("tags", book.getTags());
        map.put("tagList", splitTags(book.getTags()));
        map.put("location", book.getLocation() == null || book.getLocation().isBlank()
                ? com.example.library.ai.LibraryTaxonomy.shelfOf(book.getType(), book.getTags()) : book.getLocation());
        map.put("createTime", book.getCreateTime());
        map.put("updateTime", book.getUpdateTime());
        return map;
    }

    /** 标签字符串 -> 列表（前端用 chip 展示） */
    private List<String> splitTags(String tags) {
        if (!hasText(tags)) {
            return List.of();
        }
        List<String> list = new ArrayList<>();
        for (String tag : tags.split("[\\s,，]+")) {
            if (!tag.isBlank() && !list.contains(tag)) {
                list.add(tag);
            }
        }
        return list;
    }

    private List<Map<String, Object>> copyMaps(String bookId) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (BookCopy copy : bookCopyRepository.findAllByBookId(bookId)) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", copy.getId());
            map.put("isBorrowed", Boolean.TRUE.equals(copy.getIsBorrowed()));
            map.put("createTime", copy.getCreateTime());
            map.put("loanCount", loanRepository.countByCopyId(copy.getId()));
            rows.add(map);
        }
        return rows;
    }

    private Map<String, Object> imageMap(Attachment attachment) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", attachment.getId());
        map.put("url", attachment.getUrl());
        map.put("imageType", attachment.getImageType());
        map.put("fileName", attachment.getFileName());
        map.put("fileSize", attachment.getFileSize());
        map.put("sortNo", attachment.getSortNo());
        map.put("createTime", attachment.getCreateTime());
        return map;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
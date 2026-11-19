package com.example.library.service;

import com.example.library.common.PageResult;
import com.example.library.common.Paging;
import com.example.library.entity.OperationLog;
import com.example.library.repository.OperationLogRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 操作日志服务：保存（AOP 调用）与分页查询
 */
@Service
public class OperationLogService {

    private final OperationLogRepository repository;

    public OperationLogService(OperationLogRepository repository) {
        this.repository = repository;
    }

    /** 使用独立事务保存日志，保证业务回滚时日志仍然保留 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void save(OperationLog log) {
        repository.save(log);
    }

    public PageResult<OperationLog> page(Integer pageNum, Integer pageSize, String module,
                                         String username, String result, String operation,
                                         String startDate, String endDate) {
        Specification<OperationLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (module != null && !module.isBlank()) {
                predicates.add(cb.equal(root.get("module"), module.trim()));
            }
            if (username != null && !username.isBlank()) {
                predicates.add(cb.like(root.get("username"), "%" + username.trim() + "%"));
            }
            if (result != null && !result.isBlank()) {
                predicates.add(cb.equal(root.get("result"), result.trim()));
            }
            if (operation != null && !operation.isBlank()) {
                predicates.add(cb.like(root.get("operation"), "%" + operation.trim() + "%"));
            }
            if (startDate != null && !startDate.isBlank()) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createTime"),
                        LocalDate.parse(startDate.trim()).atStartOfDay()));
            }
            if (endDate != null && !endDate.isBlank()) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createTime"),
                        LocalDate.parse(endDate.trim()).atTime(23, 59, 59)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<OperationLog> page = repository.findAll(spec,
                Paging.of(pageNum, pageSize, Sort.by(Sort.Direction.DESC, "createTime")));
        return PageResult.of(page, item -> item);
    }
}
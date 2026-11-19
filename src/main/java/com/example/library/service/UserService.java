package com.example.library.service;

import com.example.library.common.BizException;
import com.example.library.common.PageResult;
import com.example.library.common.Paging;
import com.example.library.dto.UserInfo;
import com.example.library.dto.UserQuery;
import com.example.library.entity.Admin;
import com.example.library.entity.Operator;
import com.example.library.entity.Student;
import com.example.library.entity.Teacher;
import com.example.library.entity.User;
import com.example.library.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 用户查询服务（管理员）：服务端分页 + 多条件组合查询
 */
@Service
public class UserService {

    private static final Map<String, Class<? extends User>> ROLE_CLASSES = Map.of(
            "管理员", Admin.class,
            "操作员", Operator.class,
            "学生", Student.class,
            "教师", Teacher.class
    );

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PageResult<UserInfo> page(UserQuery query) {
        Specification<User> spec = buildSpecification(query);
        Page<User> page = userRepository.findAll(spec,
                Paging.of(query.getPageNum(), query.getPageSize(),
                        Sort.by(Sort.Order.desc("createTime"), Sort.Order.asc("name"))));
        return PageResult.of(page, UserInfo::of);
    }

    @Transactional(readOnly = true)
    public UserInfo detail(String id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BizException("用户不存在"));
        return UserInfo.of(user);
    }

    private Specification<User> buildSpecification(UserQuery query) {
        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (hasText(query.getName())) {
                predicates.add(cb.like(root.get("name"), "%" + query.getName().trim() + "%"));
            }
            if (hasText(query.getRole())) {
                Class<? extends User> roleClass = ROLE_CLASSES.get(query.getRole().trim());
                if (roleClass == null) {
                    throw new BizException("未知的角色：" + query.getRole());
                }
                predicates.add(cb.equal(root.type(), roleClass));
            }
            if (hasText(query.getMajor())) {
                predicates.add(cb.like(root.get("major"), "%" + query.getMajor().trim() + "%"));
            }
            if (hasText(query.getPhone())) {
                predicates.add(cb.like(root.get("phone"), "%" + query.getPhone().trim() + "%"));
            }
            LocalDateTime start = parseStart(query.getStartTime());
            if (start != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createTime"), start));
            }
            LocalDateTime end = parseEnd(query.getEndTime());
            if (end != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createTime"), end));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private LocalDateTime parseStart(String value) {
        if (!hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim()).atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new BizException("创建开始日期格式不正确，应为 yyyy-MM-dd");
        }
    }

    private LocalDateTime parseEnd(String value) {
        if (!hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim()).atTime(23, 59, 59);
        } catch (DateTimeParseException e) {
            throw new BizException("创建结束日期格式不正确，应为 yyyy-MM-dd");
        }
    }
}
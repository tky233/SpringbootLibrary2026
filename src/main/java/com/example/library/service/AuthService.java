package com.example.library.service;

import com.example.library.common.BizException;
import com.example.library.common.UserContext;
import com.example.library.dto.LoginRequest;
import com.example.library.dto.LoginResult;
import com.example.library.dto.RegisterRequest;
import com.example.library.dto.UserInfo;
import com.example.library.entity.Admin;
import com.example.library.entity.Operator;
import com.example.library.entity.Student;
import com.example.library.entity.Teacher;
import com.example.library.entity.User;
import com.example.library.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

/**
 * 认证服务：登录（验证码 + 令牌）、注册、退出、当前用户
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final CaptchaService captchaService;
    private final TokenService tokenService;

    public AuthService(UserRepository userRepository,
                       CaptchaService captchaService,
                       TokenService tokenService) {
        this.userRepository = userRepository;
        this.captchaService = captchaService;
        this.tokenService = tokenService;
    }

    @Transactional
    public LoginResult login(LoginRequest request) {
        captchaService.verify(request.getCaptchaId(), request.getCaptcha());
        User user = userRepository.findFirstByNameAndPassword(request.getName().trim(), request.getPassword())
                .orElseThrow(() -> new BizException("用户名或密码不正确"));
        LocalDateTime now = LocalDateTime.now();
        user.setLoginTime(now);
        userRepository.save(user);
        String token = tokenService.issue(user);
        return new LoginResult(token, UserInfo.of(user));
    }

    @Transactional
    public UserInfo register(RegisterRequest request) {
        String name = trim(request.getName());
        String password = trim(request.getPassword());
        String phone = trim(request.getPhone());
        String major = trim(request.getMajor());
        String role = trim(request.getRole());

        if (name.length() < 2 || name.length() > 20) {
            throw new BizException("姓名长度需在 2~20 个字符之间");
        }
        if (password.length() < 3 || password.length() > 20) {
            throw new BizException("密码长度需在 3~20 个字符之间");
        }
        if (!phone.matches("^1[3-9]\\d{9}$")) {
            throw new BizException("手机号格式不正确，请填写 11 位手机号");
        }
        if (userRepository.existsByName(name)) {
            throw new BizException("该用户名已注册，同名账号不能重复注册");
        }
        if (userRepository.existsByPhone(phone)) {
            throw new BizException("该手机号已被注册，请更换手机号");
        }

        User user = switch (role) {
            case "管理员" -> {
                Admin admin = new Admin();
                admin.setPermissionLevel(request.getPermissionLevel());
                admin.setEntryTime(parseDate(request.getEntryTime(), "请选择入职时间"));
                yield admin;
            }
            case "操作员" -> {
                Operator operator = new Operator();
                operator.setArea(required(request.getArea(), "负责区域"));
                operator.setDuty(required(request.getDuty(), "职务"));
                yield operator;
            }
            case "教师" -> {
                Teacher teacher = new Teacher();
                teacher.setCollege(required(request.getCollege(), "所属学院"));
                teacher.setTitle(required(request.getTitle(), "职称"));
                yield teacher;
            }
            case "学生" -> {
                Student student = new Student();
                student.setGrade(required(request.getGrade(), "年级"));
                student.setCollege(required(request.getCollege(), "所属学院"));
                yield student;
            }
            default -> throw new BizException("角色只能是：管理员、操作员、学生、教师");
        };

        user.setName(name);
        user.setPassword(password);
        user.setPhone(phone);
        user.setMajor(major);
        LocalDateTime now = LocalDateTime.now();
        user.setCreateTime(now);
        user.setUpdateTime(now);
        userRepository.save(user);
        return UserInfo.of(user);
    }

    public void logout() {
        tokenService.revoke(UserContext.getToken());
    }

    public UserInfo me() {
        return UserInfo.of(UserContext.require());
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String required(String value, String label) {
        String text = trim(value);
        if (text.isEmpty()) {
            throw new BizException("请填写" + label);
        }
        return text;
    }

    private LocalDate parseDate(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BizException(message);
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new BizException("日期格式不正确，应为 yyyy-MM-dd");
        }
    }
}
package com.example.library.aspect;

import com.example.library.annotation.OpLog;
import com.example.library.common.UserContext;
import com.example.library.dto.LoginRequest;
import com.example.library.dto.RegisterRequest;
import com.example.library.entity.OperationLog;
import com.example.library.entity.User;
import com.example.library.service.OperationLogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * AOP 操作日志切面
 *
 * 对被 @OpLog 标注的 Controller 方法做环绕增强，记录：
 *  操作模块、操作名称、目标方法、操作人/角色、请求参数（已脱敏）、结果、失败原因、IP、耗时。
 */
@Aspect
@Component
public class OperationLogAspect {

    private static final Logger log = LoggerFactory.getLogger(OperationLogAspect.class);
    private static final int MAX_PARAM_LENGTH = 2000;
    private static final int MAX_ERROR_LENGTH = 500;
    /** 参数脱敏：password / captcha 等字段 */
    private static final Pattern SENSITIVE = Pattern.compile(
            "(\"(?:password|oldPassword|newPassword|captcha)\"\\s*:\\s*)\"[^\"]*\"",
            Pattern.CASE_INSENSITIVE);

    private final OperationLogService operationLogService;
    private final ObjectMapper objectMapper;

    public OperationLogAspect(OperationLogService operationLogService, ObjectMapper objectMapper) {
        this.operationLogService = operationLogService;
        this.objectMapper = objectMapper;
    }

    @Around("@annotation(opLog)")
    public Object around(ProceedingJoinPoint joinPoint, OpLog opLog) throws Throwable {
        long start = System.currentTimeMillis();
        Throwable error = null;
        try {
            return joinPoint.proceed();
        } catch (Throwable throwable) {
            error = throwable;
            throw throwable;
        } finally {
            record(joinPoint, opLog, start, error);
        }
    }

    private void record(ProceedingJoinPoint joinPoint, OpLog opLog, long start, Throwable throwable) {
        long cost = System.currentTimeMillis() - start;
        try {
            User user = UserContext.get();
            OperationLog entity = new OperationLog();
            entity.setModule(opLog.module());
            entity.setOperation(opLog.operation());
            entity.setMethod(joinPoint.getSignature().getDeclaringType().getSimpleName()
                    + "." + joinPoint.getSignature().getName());
            entity.setUserId(user == null ? null : user.getId());
            if (user == null) {
                // 登录 / 注册接口在拦截器之前执行，这里从请求参数中补充操作人信息（密码已脱敏）
                LoginRequest loginRequest = findLoginRequest(joinPoint.getArgs());
                RegisterRequest registerRequest = findRegisterRequest(joinPoint.getArgs());
                if (loginRequest != null) {
                    entity.setUsername(loginRequest.getName());
                } else if (registerRequest != null) {
                    entity.setUsername(registerRequest.getName());
                    entity.setRole(registerRequest.getRole());
                } else {
                    entity.setUsername("未登录");
                }
            } else {
                entity.setUsername(user.getName());
            }
            if (user != null) {
                entity.setRole(user.getRole());
            }
            entity.setParams(describeArgs(joinPoint.getArgs()));
            entity.setResult(throwable == null ? "成功" : "失败");
            entity.setErrorMsg(throwable == null ? null : truncate(throwable.getMessage(), MAX_ERROR_LENGTH));
            entity.setIp(clientIp());
            entity.setCostMs(cost);
            operationLogService.save(entity);
        } catch (Exception e) {
            // 日志记录失败不能影响正常业务
            log.warn("AOP 操作日志记录失败：{}", e.getMessage());
        }
    }

    private LoginRequest findLoginRequest(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof LoginRequest request) {
                return request;
            }
        }
        return null;
    }

    private RegisterRequest findRegisterRequest(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof RegisterRequest request) {
                return request;
            }
        }
        return null;
    }

    private String describeArgs(Object[] args) {
        List<Object> values = new ArrayList<>();
        for (Object arg : args) {
            if (arg == null) {
                continue;
            }
            if (arg instanceof HttpServletRequest || arg instanceof HttpServletResponse) {
                continue;
            }
            if (arg instanceof MultipartFile file) {
                Map<String, Object> fileInfo = new LinkedHashMap<>();
                fileInfo.put("fileName", file.getOriginalFilename());
                fileInfo.put("size", file.getSize());
                values.add(fileInfo);
                continue;
            }
            if (arg instanceof MultipartFile[] files) {
                List<Map<String, Object>> list = new ArrayList<>();
                for (MultipartFile file : files) {
                    Map<String, Object> fileInfo = new LinkedHashMap<>();
                    fileInfo.put("fileName", file.getOriginalFilename());
                    fileInfo.put("size", file.getSize());
                    list.add(fileInfo);
                }
                values.add(list);
                continue;
            }
            if (arg instanceof byte[] || arg.getClass().isArray()) {
                continue;
            }
            values.add(arg);
        }
        try {
            String json = objectMapper.writeValueAsString(values);
            json = SENSITIVE.matcher(json).replaceAll("$1\"***\"");
            return truncate(json, MAX_PARAM_LENGTH);
        } catch (Exception e) {
            return truncate(String.valueOf(values), MAX_PARAM_LENGTH);
        }
    }

    private String clientIp() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max) + "...";
    }
}
package com.example.library.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解：被标注的 Controller 方法由 AOP 切面记录到 operationlog 表。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OpLog {

    /** 模块名称：用户 / 图书 / 借阅 / 预约 / 推荐 / 统计 / 系统 */
    String module();

    /** 操作名称，如「新增图书」 */
    String operation();
}
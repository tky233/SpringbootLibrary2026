package com.example.library;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * SpringbootLibrary2026 启动类
 *
 * 图书馆借阅管理系统（作业三）
 * 技术栈：Spring Boot 3 + Spring Data JPA + MySQL + 纯静态前端（Vue3 + Axios + jQuery）
 */
@SpringBootApplication
@EnableScheduling
@EnableTransactionManagement
public class LibraryApplication {

    public static void main(String[] args) {
        SpringApplication.run(LibraryApplication.class, args);
        System.out.println("""
                ============================================================
                  SpringbootLibrary2026 启动成功
                  后端接口：http://localhost:8080/api
                  前端页面：http://localhost:8080/app/index.html
                  上传目录：./uploads（可用 LIBRARY_UPLOAD_DIR 覆盖）
                ============================================================
                """);
    }
}
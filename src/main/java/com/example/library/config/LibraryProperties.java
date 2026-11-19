package com.example.library.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 项目自定义配置（application.yml 中的 library.*）
 */
@Component
@ConfigurationProperties(prefix = "library")
public class LibraryProperties {

    /** 上传目录 */
    private String uploadDir = "uploads";

    /** 单张图片最大字节数 */
    private long maxImageSize = 5 * 1024 * 1024;

    /** 允许的图片扩展名 */
    private String allowedImageTypes = "jpg,jpeg,png,gif,webp,bmp";

    /** 登录令牌有效期（小时） */
    private int tokenExpireHours = 24;

    public Path uploadPath() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public String getUploadDir() {
        return uploadDir;
    }

    public void setUploadDir(String uploadDir) {
        this.uploadDir = uploadDir;
    }

    public long getMaxImageSize() {
        return maxImageSize;
    }

    public void setMaxImageSize(long maxImageSize) {
        this.maxImageSize = maxImageSize;
    }

    public String getAllowedImageTypes() {
        return allowedImageTypes;
    }

    public void setAllowedImageTypes(String allowedImageTypes) {
        this.allowedImageTypes = allowedImageTypes;
    }

    public int getTokenExpireHours() {
        return tokenExpireHours;
    }

    public void setTokenExpireHours(int tokenExpireHours) {
        this.tokenExpireHours = tokenExpireHours;
    }
}
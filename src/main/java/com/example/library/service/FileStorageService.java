package com.example.library.service;

import com.example.library.common.BizException;
import com.example.library.config.LibraryProperties;
import com.example.library.entity.Attachment;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

/**
 * 文件存储服务：图书封面与相关图片保存到 uploads/books/年月/ 目录，
 * 数据库只保存访问 URL 与文件元数据。
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private final LibraryProperties properties;

    public FileStorageService(LibraryProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(properties.uploadPath().resolve("books"));
            log.info("图书图片上传目录：{}", properties.uploadPath());
        } catch (IOException e) {
            throw new IllegalStateException("创建上传目录失败：" + properties.uploadPath(), e);
        }
    }

    /**
     * 保存一张图书图片
     *
     * @param file      上传文件
     * @param bookId    图书 id
     * @param imageType COVER / RELATED
     * @param sortNo    排序号
     * @return 未持久化的附件实体（由业务层保存）
     */
    public Attachment storeBookImage(MultipartFile file, String bookId, String imageType, int sortNo) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > properties.getMaxImageSize()) {
            throw new BizException("图片「" + file.getOriginalFilename() + "」超过大小限制（5MB）");
        }
        String originalName = file.getOriginalFilename() == null ? "image" : file.getOriginalFilename();
        originalName = Path.of(originalName).getFileName().toString();
        String extension = extensionOf(originalName);
        if (extension == null || !allowedTypes().contains(extension)) {
            throw new BizException("不支持的图片格式：" + originalName + "，仅支持 "
                    + properties.getAllowedImageTypes());
        }
        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()
                && !contentType.startsWith("image/")
                && !"application/octet-stream".equalsIgnoreCase(contentType)) {
            throw new BizException("文件「" + originalName + "」不是图片");
        }

        String relativeDir = "books/" + LocalDate.now().format(MONTH);
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path targetDir = properties.uploadPath().resolve(relativeDir);
        Path target = targetDir.resolve(storedName).normalize();
        if (!target.startsWith(properties.uploadPath())) {
            throw new BizException("非法的文件路径");
        }
        try {
            Files.createDirectories(targetDir);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BizException("保存图片失败：" + originalName, e);
        }

        Attachment attachment = new Attachment();
        attachment.setBizType(Attachment.BIZ_BOOK);
        attachment.setBizId(bookId);
        attachment.setImageType(imageType);
        attachment.setFileName(originalName);
        attachment.setStoredName(relativeDir + "/" + storedName);
        attachment.setUrl("/uploads/" + relativeDir + "/" + storedName);
        attachment.setContentType(contentType == null || contentType.isBlank() ? guessContentType(extension) : contentType);
        attachment.setFileSize(file.getSize());
        attachment.setSortNo(sortNo);
        return attachment;
    }

    /** 删除磁盘文件（删除失败只记录日志，不影响业务） */
    public void deleteQuietly(Attachment attachment) {
        if (attachment == null || attachment.getStoredName() == null) {
            return;
        }
        Path target = properties.uploadPath().resolve(attachment.getStoredName()).normalize();
        if (!target.startsWith(properties.uploadPath())) {
            log.warn("拒绝删除上传目录之外的文件：{}", attachment.getStoredName());
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            log.warn("删除图片文件失败：{}", target, e);
        }
    }

    private java.util.Set<String> allowedTypes() {
        String value = properties.getAllowedImageTypes() == null ? "" : properties.getAllowedImageTypes();
        return Arrays.stream(value.split(","))
                .map(item -> item.trim().toLowerCase(Locale.ROOT))
                .filter(item -> !item.isEmpty())
                .collect(java.util.stream.Collectors.toSet());
    }

    private String extensionOf(String fileName) {
        int index = fileName.lastIndexOf('.');
        if (index < 0 || index == fileName.length() - 1) {
            return null;
        }
        return fileName.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    private String guessContentType(String extension) {
        return switch (extension) {
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            case "bmp" -> "image/bmp";
            default -> "image/jpeg";
        };
    }
}
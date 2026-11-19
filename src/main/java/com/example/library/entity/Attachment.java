package com.example.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 附件实体（图书封面 / 相关图片）
 *
 * 设计说明：
 *  - 采用「业务类型 + 业务主键」的通用附件模型，bizType=BOOK 表示图书附件；
 *  - 一本图书可以有 1 张封面（imageType=COVER）和 N 张相关图片（imageType=RELATED）；
 *  - 文件本身存放在 uploads 目录，数据库只保存 URL、原始文件名、大小等元数据；
 *  - 删除图书图片只删附件记录与文件，不影响图书本身。
 */
@Entity
@Table(name = "attachment")
public class Attachment extends Base {

    private static final long serialVersionUID = 1L;

    public static final String BIZ_BOOK = "BOOK";
    public static final String TYPE_COVER = "COVER";
    public static final String TYPE_RELATED = "RELATED";

    /** 业务类型 */
    @Column(name = "bizType", length = 20, nullable = false)
    private String bizType = BIZ_BOOK;

    /** 业务主键（图书 id） */
    @Column(name = "bizId", length = 36, nullable = false)
    private String bizId;

    /** 图片类型：COVER / RELATED */
    @Column(name = "imageType", length = 10, nullable = false)
    private String imageType = TYPE_RELATED;

    /** 原始文件名 */
    @Column(name = "fileName", length = 255)
    private String fileName;

    /** 磁盘存储文件名 */
    @Column(name = "storedName", length = 255)
    private String storedName;

    /** 访问地址 */
    @Column(name = "url", length = 500)
    private String url;

    /** MIME 类型 */
    @Column(name = "contentType", length = 100)
    private String contentType;

    /** 文件大小（字节） */
    @Column(name = "fileSize")
    private Long fileSize;

    /** 同一本书图片的排序号 */
    @Column(name = "sortNo")
    private Integer sortNo = 0;

    public String getBizType() {
        return bizType;
    }

    public void setBizType(String bizType) {
        this.bizType = bizType;
    }

    public String getBizId() {
        return bizId;
    }

    public void setBizId(String bizId) {
        this.bizId = bizId;
    }

    public String getImageType() {
        return imageType;
    }

    public void setImageType(String imageType) {
        this.imageType = imageType;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getStoredName() {
        return storedName;
    }

    public void setStoredName(String storedName) {
        this.storedName = storedName;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }

    public Integer getSortNo() {
        return sortNo;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
    }
}
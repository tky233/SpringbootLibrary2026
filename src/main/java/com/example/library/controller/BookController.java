package com.example.library.controller;

import com.example.library.annotation.OpLog;
import com.example.library.annotation.RequirePermission;
import com.example.library.common.PageResult;
import com.example.library.common.Result;
import com.example.library.dto.BookForm;
import com.example.library.dto.BookQuery;
import com.example.library.service.BookService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 图书接口：分页查询、详情、新增/编辑（含封面与相关图片上传）、废弃、副本管理
 */
@RestController
@RequestMapping("/api/books")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    /** 图书分页 + 多条件组合查询（登录即可访问） */
    @GetMapping("/page")
    @OpLog(module = "图书", operation = "图书查询")
    public Result<PageResult<Map<String, Object>>> page(BookQuery query) {
        return Result.ok(bookService.page(query));
    }

    @GetMapping("/types")
    public Result<List<String>> types() {
        return Result.ok(bookService.types());
    }

    @GetMapping("/{id}")
    @OpLog(module = "图书", operation = "查看图书详情")
    public Result<Map<String, Object>> detail(@PathVariable String id) {
        return Result.ok(bookService.detail(id));
    }

    /** 新增图书：multipart 表单，字段 + cover（封面）+ images（多张相关图片） */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequirePermission("book:add")
    @OpLog(module = "图书", operation = "新增图书")
    public Result<Map<String, Object>> create(@Valid @ModelAttribute BookForm form,
                                              @RequestParam(value = "cover", required = false) MultipartFile cover,
                                              @RequestParam(value = "images", required = false) MultipartFile[] images) {
        return Result.ok("添加成功，已按库存自动生成副本", bookService.create(form, cover, images));
    }

    /** 编辑图书（只改基本信息；可替换封面、追加相关图片） */
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequirePermission("book:edit")
    @OpLog(module = "图书", operation = "编辑图书")
    public Result<Map<String, Object>> update(@PathVariable String id,
                                              @Valid @ModelAttribute BookForm form,
                                              @RequestParam(value = "cover", required = false) MultipartFile cover,
                                              @RequestParam(value = "images", required = false) MultipartFile[] images) {
        return Result.ok("修改成功", bookService.update(id, form, cover, images));
    }

    @PostMapping("/{id}/scrap")
    @RequirePermission("book:scrap")
    @OpLog(module = "图书", operation = "废弃图书")
    public Result<Void> scrap(@PathVariable String id) {
        bookService.scrap(id);
        return Result.ok("废弃成功，状态已改为「已废弃」，借阅记录已保留", null);
    }

    @GetMapping("/{id}/copies")
    @RequirePermission("book:copy")
    @OpLog(module = "图书", operation = "查看图书副本")
    public Result<Map<String, Object>> copies(@PathVariable String id) {
        return Result.ok(bookService.copies(id));
    }

    @PostMapping("/{id}/copies")
    @RequirePermission("book:copy")
    @OpLog(module = "图书", operation = "新增图书副本")
    public Result<Map<String, Object>> addCopy(@PathVariable String id) {
        return Result.ok("副本新增成功，库存 +1", bookService.addCopy(id));
    }

    @DeleteMapping("/copies/{copyId}")
    @RequirePermission("book:copy")
    @OpLog(module = "图书", operation = "删除图书副本")
    public Result<Map<String, Object>> deleteCopy(@PathVariable String copyId) {
        return Result.ok("副本删除成功，库存 -1", bookService.deleteCopy(copyId));
    }

    @DeleteMapping("/{bookId}/images/{attachmentId}")
    @RequirePermission({"book:edit", "book:add"})
    @OpLog(module = "图书", operation = "删除图书图片")
    public Result<Void> deleteImage(@PathVariable String bookId, @PathVariable String attachmentId) {
        bookService.deleteImage(bookId, attachmentId);
        return Result.ok("图片已删除", null);
    }
}
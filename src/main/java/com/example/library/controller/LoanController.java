package com.example.library.controller;

import com.example.library.annotation.OpLog;
import com.example.library.annotation.RequirePermission;
import com.example.library.common.PageResult;
import com.example.library.common.Result;
import com.example.library.common.UserContext;
import com.example.library.dto.IdRequest;
import com.example.library.dto.LoanQuery;
import com.example.library.service.LoanService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 借阅接口：借书、还书、个人借阅、借阅记录查询、借阅统计
 */
@RestController
@RequestMapping("/api/loans")
public class LoanController {

    private final LoanService loanService;

    public LoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @PostMapping("/borrow")
    @RequirePermission("borrow")
    @OpLog(module = "借阅", operation = "借书")
    public Result<Map<String, Object>> borrow(@RequestBody IdRequest request) {
        String bookId = request.getBookId() != null ? request.getBookId() : request.getId();
        if (bookId == null || bookId.isBlank()) {
            throw new IllegalArgumentException("缺少图书 id");
        }
        return Result.ok("借阅成功", loanService.borrow(UserContext.require().getId(), bookId));
    }

    @PostMapping("/return")
    @RequirePermission("return")
    @OpLog(module = "借阅", operation = "还书")
    public Result<Map<String, Object>> returnBook(@RequestBody IdRequest request) {
        String copyId = request.getCopyId() != null ? request.getCopyId() : request.getId();
        if (copyId == null || copyId.isBlank()) {
            throw new IllegalArgumentException("缺少副本 id");
        }
        Map<String, Object> result = loanService.returnBook(UserContext.require().getId(), copyId);
        String message = Boolean.TRUE.equals(result.get("notifiedReservation"))
                ? "归还成功，已通知预约该书的读者" : "归还成功";
        return Result.ok(message, result);
    }

    @GetMapping("/mine")
    @OpLog(module = "借阅", operation = "个人借阅查询")
    public Result<PageResult<Map<String, Object>>> mine(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer pageSize) {
        return Result.ok(loanService.mine(UserContext.require().getId(), status, startDate, endDate,
                pageNum, pageSize));
    }

    @GetMapping("/page")
    @RequirePermission("loan:query")
    @OpLog(module = "借阅", operation = "借阅记录查询")
    public Result<PageResult<Map<String, Object>>> page(LoanQuery query) {
        return Result.ok(loanService.page(query));
    }

    @GetMapping("/summary")
    public Result<Map<String, Object>> summary() {
        return Result.ok(loanService.summary(UserContext.require().getId()));
    }

    @GetMapping("/stats/type")
    @RequirePermission("stats")
    @OpLog(module = "统计", operation = "按图书类型统计")
    public Result<List<Map<String, Object>>> statsByType() {
        return Result.ok(loanService.statsByType());
    }

    @GetMapping("/stats/major")
    @RequirePermission("stats")
    @OpLog(module = "统计", operation = "按用户专业统计")
    public Result<List<Map<String, Object>>> statsByMajor() {
        return Result.ok(loanService.statsByMajor());
    }

    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        return Result.ok(loanService.dashboard(UserContext.require().getId()));
    }
}
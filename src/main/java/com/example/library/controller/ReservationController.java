package com.example.library.controller;

import com.example.library.annotation.OpLog;
import com.example.library.annotation.RequirePermission;
import com.example.library.common.PageResult;
import com.example.library.common.Result;
import com.example.library.common.UserContext;
import com.example.library.dto.IdRequest;
import com.example.library.dto.ReservationQuery;
import com.example.library.service.ReservationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 图书预约接口
 */
@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    /** 预约图书：仅在无可借副本时允许 */
    @PostMapping
    @RequirePermission("myReservations")
    @OpLog(module = "预约", operation = "预约图书")
    public Result<Map<String, Object>> create(@RequestBody IdRequest request) {
        String bookId = request.getBookId() != null ? request.getBookId() : request.getId();
        if (bookId == null || bookId.isBlank()) {
            throw new IllegalArgumentException("缺少图书 id");
        }
        return Result.ok("预约成功，有副本归还后会通知你", reservationService.create(UserContext.require().getId(), bookId));
    }

    @GetMapping("/mine")
    @RequirePermission("myReservations")
    @OpLog(module = "预约", operation = "我的预约查询")
    public Result<PageResult<Map<String, Object>>> mine(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer pageSize) {
        return Result.ok(reservationService.mine(UserContext.require().getId(), status, pageNum, pageSize));
    }

    /** 预约记录管理（管理员 / 操作员） */
    @GetMapping("/page")
    @RequirePermission("reservation:manage")
    @OpLog(module = "预约", operation = "预约记录查询")
    public Result<PageResult<Map<String, Object>>> page(ReservationQuery query) {
        return Result.ok(reservationService.page(query));
    }

    @PostMapping("/{id}/cancel")
    @RequirePermission("myReservations")
    @OpLog(module = "预约", operation = "取消预约")
    public Result<Void> cancel(@PathVariable String id) {
        reservationService.cancel(id, UserContext.require().getId());
        return Result.ok("预约已取消", null);
    }
}
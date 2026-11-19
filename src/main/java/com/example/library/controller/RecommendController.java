package com.example.library.controller;

import com.example.library.annotation.OpLog;
import com.example.library.annotation.RequirePermission;
import com.example.library.common.PageResult;
import com.example.library.common.Result;
import com.example.library.common.UserContext;
import com.example.library.dto.RecommendQuery;
import com.example.library.dto.RecommendRequest;
import com.example.library.dto.ReviewRequest;
import com.example.library.service.RecommendService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 推荐图书 / 审阅推荐接口
 */
@RestController
@RequestMapping("/api/recommendations")
public class RecommendController {

    private final RecommendService recommendService;

    public RecommendController(RecommendService recommendService) {
        this.recommendService = recommendService;
    }

    /** 推荐图书（教师）：已有同名图书返回该书信息，否则提交审核 */
    @PostMapping
    @RequirePermission("recommend")
    @OpLog(module = "推荐", operation = "推荐图书")
    public Result<Map<String, Object>> add(@RequestBody RecommendRequest request) {
        Map<String, Object> result = recommendService.add(UserContext.require().getId(), request);
        return Result.ok(String.valueOf(result.get("message")), result);
    }

    /** 我的推荐（教师） */
    @GetMapping("/mine")
    @RequirePermission("recommend")
    @OpLog(module = "推荐", operation = "我的推荐查询")
    public Result<PageResult<Map<String, Object>>> mine(
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer pageSize) {
        return Result.ok(recommendService.mine(UserContext.require().getId(), pageNum, pageSize));
    }

    /** 推荐列表（管理员审阅） */
    @GetMapping("/page")
    @RequirePermission("review")
    @OpLog(module = "推荐", operation = "推荐审阅列表")
    public Result<PageResult<Map<String, Object>>> page(RecommendQuery query) {
        return Result.ok(recommendService.page(query));
    }

    @PostMapping("/{id}/approve")
    @RequirePermission("review")
    @OpLog(module = "推荐", operation = "审阅通过推荐图书")
    public Result<Map<String, Object>> approve(@PathVariable String id, @RequestBody ReviewRequest request) {
        return Result.ok("审阅通过，图书已加入图书馆藏", recommendService.approve(id, request));
    }

    @PostMapping("/{id}/reject")
    @RequirePermission("review")
    @OpLog(module = "推荐", operation = "驳回推荐图书")
    public Result<Void> reject(@PathVariable String id, @RequestBody ReviewRequest request) {
        recommendService.reject(id, request.getReason());
        return Result.ok("已驳回推荐，理由已记录", null);
    }
}
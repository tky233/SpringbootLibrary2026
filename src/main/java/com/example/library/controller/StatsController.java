package com.example.library.controller;

import com.example.library.annotation.RequirePermission;
import com.example.library.common.Result;
import com.example.library.common.UserContext;
import com.example.library.service.LoanService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 首页统计接口
 */
@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final LoanService loanService;

    public StatsController(LoanService loanService) {
        this.loanService = loanService;
    }

    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        return Result.ok(loanService.dashboard(UserContext.require().getId()));
    }

    @GetMapping("/summary")
    public Result<Map<String, Object>> summary() {
        return Result.ok(loanService.summary(UserContext.require().getId()));
    }
}
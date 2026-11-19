package com.example.library.controller;

import com.example.library.annotation.RequirePermission;
import com.example.library.common.PageResult;
import com.example.library.common.Result;
import com.example.library.entity.OperationLog;
import com.example.library.service.OperationLogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志接口（AOP 记录，管理员查看）
 */
@RestController
@RequestMapping("/api/logs")
public class LogController {

    private final OperationLogService operationLogService;

    public LogController(OperationLogService operationLogService) {
        this.operationLogService = operationLogService;
    }

    @GetMapping("/page")
    @RequirePermission("log:query")
    public Result<PageResult<OperationLog>> page(
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String result,
            @RequestParam(required = false) String operation,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return Result.ok(operationLogService.page(pageNum, pageSize, module, username, result,
                operation, startDate, endDate));
    }
}
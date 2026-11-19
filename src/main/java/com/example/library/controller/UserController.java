package com.example.library.controller;

import com.example.library.annotation.OpLog;
import com.example.library.annotation.RequirePermission;
import com.example.library.common.PageResult;
import com.example.library.common.Result;
import com.example.library.dto.UserInfo;
import com.example.library.dto.UserQuery;
import com.example.library.service.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户信息查询接口（管理员）：服务端分页 + 多条件组合查询
 * 作业要求：只查询，不能修改/新增/删除。
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/page")
    @RequirePermission("user:query")
    @OpLog(module = "用户", operation = "用户信息查询")
    public Result<PageResult<UserInfo>> page(UserQuery query) {
        return Result.ok(userService.page(query));
    }

    @GetMapping("/{id}")
    @RequirePermission("user:query")
    @OpLog(module = "用户", operation = "查看用户详情")
    public Result<UserInfo> detail(@PathVariable String id) {
        return Result.ok(userService.detail(id));
    }
}
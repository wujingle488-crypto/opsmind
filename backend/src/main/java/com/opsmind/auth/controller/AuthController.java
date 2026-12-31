package com.opsmind.auth.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.opsmind.auth.dto.LoginRequest;
import com.opsmind.auth.dto.RegisterRequest;
import com.opsmind.auth.dto.UserVO;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.auth.service.AuthService;
import com.opsmind.common.api.Result;
import com.opsmind.common.exception.BizException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "用户与权限")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Resource
    private AuthService authService;

    @Operation(summary = "登录")
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @Operation(summary = "注册")
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return Result.ok();
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.ok();
    }

    @Operation(summary = "当前登录用户")
    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(authService.currentUserVO());
    }

    @Operation(summary = "修改个人资料")
    @PutMapping("/profile")
    public Result<Void> updateProfile(@RequestParam(required = false) String realName,
                                      @RequestParam(required = false) String phone,
                                      @RequestParam(required = false) String email,
                                      @RequestParam(required = false) String dept) {
        authService.updateProfile(realName, phone, email, dept);
        return Result.ok();
    }

    @Operation(summary = "修改密码")
    @PutMapping("/password")
    public Result<Void> changePassword(@RequestParam String oldPassword, @RequestParam String newPassword) {
        authService.changePassword(oldPassword, newPassword);
        return Result.ok();
    }

    @Operation(summary = "用户列表（管理员）")
    @GetMapping("/users")
    public Result<List<SysUser>> users(@RequestParam(required = false) String role,
                                       @RequestParam(required = false) String keyword) {
        if (!StpUtil.hasRole("ADMIN")) {
            throw new BizException("仅管理员可查看用户列表");
        }
        return Result.ok(authService.listUsers(role, keyword));
    }

    @Operation(summary = "运维人员列表（派单用）")
    @GetMapping("/engineers")
    public Result<List<UserVO>> engineers() {
        return Result.ok(authService.listEngineers().stream().map(UserVO::from).toList());
    }

    @Operation(summary = "启用/禁用用户")
    @PutMapping("/users/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        if (!StpUtil.hasRole("ADMIN")) {
            throw new BizException("仅管理员可启用或禁用用户");
        }
        authService.updateUserStatus(id, status);
        return Result.ok();
    }
}

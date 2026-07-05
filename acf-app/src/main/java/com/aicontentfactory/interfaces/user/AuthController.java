package com.aicontentfactory.interfaces.user;

import com.aicontentfactory.application.user.UserApplicationService;
import com.aicontentfactory.application.user.dto.LoginResult;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.user.model.User;
import com.aicontentfactory.interfaces.user.dto.LoginRequest;
import com.aicontentfactory.interfaces.user.dto.RegisterRequest;
import com.aicontentfactory.interfaces.user.dto.UserVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserApplicationService userApplicationService;

    @PostMapping("/register")
    public Result<LoginResult> register(@Valid @RequestBody RegisterRequest request) {
        LoginResult result = userApplicationService.register(request.getPhone(), request.getPassword());
        return Result.ok(result);
    }

    @PostMapping("/login")
    public Result<LoginResult> login(@Valid @RequestBody LoginRequest request) {
        LoginResult result = userApplicationService.login(request.getPhone(), request.getPassword());
        return Result.ok(result);
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();
        User user = userApplicationService.getMe(userId);
        return Result.ok(UserVO.from(user));
    }
}

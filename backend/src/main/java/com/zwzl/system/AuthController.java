package com.zwzl.system;

import com.zwzl.common.CurrentUser;
import com.zwzl.common.R;
import com.zwzl.common.auth.TokenStore;
import com.zwzl.system.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final TokenStore tokens;
    public AuthController(AuthService auth, TokenStore tokens) { this.auth = auth; this.tokens = tokens; }

    record LoginReq(@NotBlank String username, @NotBlank String password) {}

    @PostMapping("/login")
    public R<Map<String, Object>> login(@Valid @RequestBody LoginReq req) { return R.ok(auth.login(req.username(), req.password())); }

    @GetMapping("/me")
    public R<Map<String, Object>> me() { return R.ok(auth.me(CurrentUser.get())); }

    @PostMapping("/logout")
    public R<Void> logout(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        tokens.revoke(h != null && h.startsWith("Bearer ") ? h.substring(7) : null);
        return R.ok(null);
    }
}

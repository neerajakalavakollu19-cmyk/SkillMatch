package com.skillmatch;

import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
class AuthController {
    final AuthService auth;
    final Access access;
    AuthController(AuthService auth,Access access) { this.auth=auth; this.access=access; }

    @PostMapping("/api/candidates/register") @ResponseStatus(HttpStatus.CREATED)
    Map<String,Object> candidate(@RequestBody Map<String,Object> body) { return auth.register(Role.CANDIDATE,body); }
    @PostMapping("/api/recruiters/register") @ResponseStatus(HttpStatus.CREATED)
    Map<String,Object> recruiter(@RequestBody Map<String,Object> body) { return auth.register(Role.RECRUITER,body); }
    @PostMapping("/api/auth/login")
    Map<String,Object> login(@RequestBody Map<String,Object> body) { return auth.login(body); }
    @PostMapping("/api/auth/forgot")
    Map<String,Object> forgot(@RequestBody Map<String,Object> body) { return auth.forgot(body); }
    @PostMapping("/api/auth/verify") @ResponseStatus(HttpStatus.NO_CONTENT)
    void verify(@RequestBody Map<String,Object> body) { auth.consume("VERIFY",body); }
    @PostMapping("/api/auth/reset") @ResponseStatus(HttpStatus.NO_CONTENT)
    void reset(@RequestBody Map<String,Object> body) { auth.consume("RESET",body); }
    @PostMapping("/api/auth/resend")
    Map<String,Object> resend(Principal principal) { return auth.resend(access.user(principal)); }
    @PostMapping("/api/auth/logout") @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(Principal principal) { auth.logout(access.user(principal)); }
    @GetMapping("/api/auth/me")
    Map<String,Object> me(Principal principal) { return AuthService.accountView(access.user(principal)); }
}

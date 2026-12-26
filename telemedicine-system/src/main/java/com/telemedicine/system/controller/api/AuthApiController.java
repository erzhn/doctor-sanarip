package com.telemedicine.system.controller.api;

import com.telemedicine.system.config.AppProperties;
import com.telemedicine.system.dto.ApiModels.LoginRequest;
import com.telemedicine.system.dto.ApiModels.MeResponse;
import com.telemedicine.system.dto.ApiModels.TokenResponse;
import com.telemedicine.system.model.User;
import com.telemedicine.system.security.JwtService;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Вход")
public class AuthApiController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserService userService;
    private final AppProperties properties;

    @PostMapping("/auth/login")
    @Operation(summary = "Получить токен по логину и паролю")
    @SecurityRequirements
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        UsernamePasswordAuthenticationToken credentials =
                UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password());
        credentials.setDetails(new WebAuthenticationDetails(http)); // адрес нужен для ограничения числа попыток
        Authentication auth = authenticationManager.authenticate(credentials);
        return new TokenResponse(jwtService.issue((UserPrincipal) auth.getPrincipal()), "Bearer",
                properties.security().jwtTtl().toSeconds());
    }

    @GetMapping("/me")
    @Operation(summary = "Текущий пользователь")
    public MeResponse me(@AuthenticationPrincipal UserPrincipal principal) {
        User user = userService.getById(principal.getId());
        return new MeResponse(user.getId(), user.getUsername(), user.getFullName(), user.getRole());
    }
}

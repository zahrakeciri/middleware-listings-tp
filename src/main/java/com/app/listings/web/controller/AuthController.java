package com.app.listings.web.controller;

import com.app.listings.application.service.UserService;
import com.app.listings.domain.entity.User;
import com.app.listings.web.dto.UserRequestDto;
import com.app.listings.web.dto.UserResponseDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponseDto register(@Valid @RequestBody UserRequestDto request) {
        User user = userService.register(request);
        return UserResponseDto.from(user);
    }

    @GetMapping("/me")
    public UserResponseDto me(Authentication authentication) {
        String email = authentication.getName();
        return UserResponseDto.from(userService.findByEmail(email));
    }
}
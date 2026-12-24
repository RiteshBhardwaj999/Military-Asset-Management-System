package com.example.militaryassetmanagementsystem.web;

import com.example.militaryassetmanagementsystem.dto.AuthDtos.ChangePasswordRequest;
import com.example.militaryassetmanagementsystem.dto.AuthDtos.LoginRequest;
import com.example.militaryassetmanagementsystem.dto.AuthDtos.LoginResponse;
import com.example.militaryassetmanagementsystem.dto.AuthDtos.UserDto;
import com.example.militaryassetmanagementsystem.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return userService.login(request);
    }

    @GetMapping("/me")
    public UserDto me() {
        return userService.me();
    }

    @PostMapping("/change-password")
    public LoginResponse changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return userService.changePassword(request);
    }
}

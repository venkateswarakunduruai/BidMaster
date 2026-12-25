package com.bidlive.service;

import com.bidlive.dto.AuthResponse;
import com.bidlive.dto.LoginRequest;
import com.bidlive.dto.RegisterRequest;
import com.bidlive.dto.UserDto;
import com.bidlive.entity.User;

public interface AuthService {
    AuthResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request, String clientKey);
    UserDto toUserDto(User user);
}

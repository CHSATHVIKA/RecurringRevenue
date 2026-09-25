package com.klef.sdp.service;

import java.util.List;

import org.springframework.security.core.userdetails.UserDetailsService;

import com.klef.sdp.dto.LoginRequest;
import com.klef.sdp.dto.UserRequest;
import com.klef.sdp.dto.UserResponse;

public interface UserService extends UserDetailsService {

    UserResponse registerUser(UserRequest userRequest);

    UserResponse getUserById(Long id);

    List<UserResponse> getAllUsers();

    UserResponse updateUser(Long id, UserRequest userRequest);

    void deleteUser(Long id);

    UserResponse loginUser(LoginRequest loginRequest);
}
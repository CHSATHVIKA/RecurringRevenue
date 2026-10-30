package com.klef.sdp.service;

import com.klef.sdp.dto.SubscriptionResponse;
import com.klef.sdp.dto.UserRequest;
import com.klef.sdp.dto.UserResponse;

import java.util.List;

public interface UserService {

    UserResponse registerUser(UserRequest request);

    UserResponse getUserById(Long id);

    List<UserResponse> getAllUsers();

    UserResponse updateUser(Long id, UserRequest request);

    void deleteUser(Long id);

    String login(String email, String password);

    List<SubscriptionResponse> getUserSubscriptions(Long id);
}
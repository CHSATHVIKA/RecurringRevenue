package com.klef.sdp.service;

import com.klef.sdp.entity.User;

import java.util.List;

public interface UserService {

    User registerUser(User user);

    User getUserById(Long id);

    List<User> getAllUsers();

    User updateUser(Long id, User user);

    void deleteUser(Long id);
}
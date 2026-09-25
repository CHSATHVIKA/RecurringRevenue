package com.klef.sdp.service;

import com.klef.sdp.dto.LoginRequest;
import com.klef.sdp.dto.UserRequest;
import com.klef.sdp.dto.UserResponse;
import com.klef.sdp.entity.User;
import com.klef.sdp.exceptions.ResourceNotFoundException;
import com.klef.sdp.exceptions.UnauthorizedException;
import com.klef.sdp.repository.UserRepository;
import com.klef.sdp.security.JwtUtil;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;


    @Override
    public UserResponse registerUser(UserRequest userRequest) {

        if (userRepository.findByEmail(userRequest.getEmail()).isPresent()) {
            throw new RuntimeException("Email already registered");
        }

        if (userRepository.findByContact(userRequest.getContact()).isPresent()) {
            throw new RuntimeException("Contact number already registered");
        }

        User user = new User();

        user.setName(userRequest.getName());
        user.setEmail(userRequest.getEmail());
        user.setPassword(passwordEncoder.encode(userRequest.getPassword()));
        user.setContact(userRequest.getContact());
        user.setRole(userRequest.getRole());

        User savedUser = userRepository.save(user);

        return convertToResponse(savedUser);
    }


    @Override
    public UserResponse getUserById(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found with id: " + id
                        ));

        return convertToResponse(user);
    }


    @Override
    public List<UserResponse> getAllUsers() {

        return userRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }


    @Override
    public UserResponse updateUser(
            Long id,
            UserRequest userRequest) {

        User existingUser = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found with id: " + id
                        ));

        existingUser.setName(userRequest.getName());
        existingUser.setEmail(userRequest.getEmail());

        if (userRequest.getPassword() != null
                && !userRequest.getPassword().isBlank()) {

            existingUser.setPassword(
                    passwordEncoder.encode(
                            userRequest.getPassword()
                    )
            );
        }

        existingUser.setContact(userRequest.getContact());
        existingUser.setRole(userRequest.getRole());

        User updatedUser = userRepository.save(existingUser);

        return convertToResponse(updatedUser);
    }


    @Override
    public void deleteUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found with id: " + id
                        ));

        userRepository.delete(user);
    }


    @Override
    public UserDetails loadUserByUsername(String username) {

        User user = userRepository.findByEmail(username)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found with email: " + username
                        ));

        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPassword())
                .roles(user.getRole())
                .build();
    }


    @Override
    public UserResponse loginUser(LoginRequest loginRequest) {

        User user = userRepository.findByEmail(
                loginRequest.getEmail()
        ).orElseThrow(() ->
                new ResourceNotFoundException(
                        "User not found with email: "
                        + loginRequest.getEmail()
                ));

        if (!passwordEncoder.matches(
                loginRequest.getPassword(),
                user.getPassword())) {

            throw new UnauthorizedException(
                    "Invalid email or password"
            );
        }

        UserDetails userDetails =
                loadUserByUsername(loginRequest.getEmail());

        String token = jwtUtil.generateToken(userDetails);

        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .contact(user.getContact())
                .role(user.getRole())
                .token(token)
                .build();
    }


    private UserResponse convertToResponse(User user) {

        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .contact(user.getContact())
                .role(user.getRole())
                .build();
    }
}
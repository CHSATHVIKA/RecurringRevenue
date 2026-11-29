package com.klef.sdp.service;

import com.klef.sdp.client.SubscriptionClient;
import com.klef.sdp.dto.SubscriptionResponse;
import com.klef.sdp.dto.UserRequest;
import com.klef.sdp.dto.UserResponse;
import com.klef.sdp.entity.User;
import com.klef.sdp.exceptions.ResourceNotFoundException;
import com.klef.sdp.exceptions.UnauthorizedException;
import com.klef.sdp.repository.UserRepository;
import com.klef.sdp.security.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.klef.sdp.entity.Role;

import java.util.List;

@Service
@Transactional
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final SubscriptionClient subscriptionClient;

    public UserServiceImpl(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil,
            SubscriptionClient subscriptionClient) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.subscriptionClient = subscriptionClient;
    }

    @Override
    public UserResponse registerUser(UserRequest request) {

        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new IllegalArgumentException("Email already registered");
        }

        if (request.getContact() != null && userRepository.findByContact(request.getContact()).isPresent()) {
            throw new IllegalArgumentException("Contact number already registered");
        }

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setContact(request.getContact());
        user.setRole(parseRole(request.getRole()));

        User savedUser = userRepository.save(user);

        return convertToResponse(savedUser);
    }

    @Override
    public String login(String email, String password) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new UnauthorizedException("Invalid email or password"));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        // Role goes into the token so every service can authorize by role
        return jwtUtil.generateToken(user.getEmail(), roleOf(user).name());
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found with id: " + id));

        return convertToResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {

        return userRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Override
    public UserResponse updateUser(Long id, UserRequest request) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found with id: " + id));

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setContact(request.getContact());

        if (request.getRole() != null && !request.getRole().isBlank()) {
            user.setRole(parseRole(request.getRole()));
        }

        if (request.getPassword() != null &&
                !request.getPassword().isBlank()) {

            user.setPassword(
                    passwordEncoder.encode(request.getPassword())
            );
        }

        User updatedUser = userRepository.save(user);

        return convertToResponse(updatedUser);
    }

    @Override
    public void deleteUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found with id: " + id));

        userRepository.delete(user);
    }

    @Override
    public List<SubscriptionResponse> getUserSubscriptions(Long id) {

        // Make sure the user exists first
        getUserById(id);

        // Call SubscriptionService using Feign
        return subscriptionClient.getSubscriptionsByUserId(id);
    }

    private UserResponse convertToResponse(User user) {

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getContact(),
                roleOf(user).name()
        );
    }

    private Role parseRole(String role) {

        if (role == null || role.isBlank()) {
            return Role.USER;
        }

        try {
            return Role.valueOf(role.trim().toUpperCase());
        } catch (Exception e) {
            throw new IllegalArgumentException("Role must be one of ADMIN, MANAGER, USER");
        }
    }

    // Users created before roles were added have no role -> treat as USER
    private Role roleOf(User user) {
        return user.getRole() == null ? Role.USER : user.getRole();
    }
}
package com.klef.sdp.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRequest {

    @NotBlank(message = "Name is required")
    @Size(min = 2, max = 50, message = "Name must be 2 to 50 characters")
    private String name;

    @Email(message = "Invalid Email")
    @NotBlank(message = "Email is required")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 6, message = "Password must be at least 6 characters")
    private String password;

    @NotBlank(message = "Contact is required")
    @Pattern(regexp = "^[6-9]\\d{9}$", message = "Invalid Contact Number")
    private String contact;

    // Optional: defaults to USER when not sent
    @Pattern(regexp = "ADMIN|MANAGER|USER", message = "Role must be one of ADMIN, MANAGER, USER")
    @Schema(
        description = "User role",
        allowableValues = {"ADMIN", "MANAGER", "USER"},
        example = "USER"
    )
    private String role;

    public UserRequest(String name, String email, String password, String contact) {
        this(name, email, password, contact, null);
    }
}

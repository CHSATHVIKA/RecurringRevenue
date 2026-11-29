package com.klef.sdp.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(unique = true, nullable = false)
    private String contact;

    // Nullable column so existing rows are not broken by ddl-auto=update;
    // a missing role is treated as USER in the service layer.
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Role role;

    public User(Long id, String name, String email, String password, String contact) {
        this(id, name, email, password, contact, Role.USER);
    }
}
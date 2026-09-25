package com.klef.sdp.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users")
@Data
//getter setters toString
@NoArgsConstructor
//constructor with no fields
@AllArgsConstructor 
//constructor with all fields
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false)
    private String name;
    @Column(unique = true, nullable = false)
    private String email;
    @Column(nullable=false)
    private String password;
    @Column(unique = true, nullable = false)
    private String contact;
    @Column(nullable=false)
    private String role;
}
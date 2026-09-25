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
//constructor with all fieldsok next
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private String email;

    private String password;

    private String contact;

    private String role;
}
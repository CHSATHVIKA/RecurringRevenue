package com.klef.sdp.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.klef.sdp.entity.User;

public interface UserRepository extends JpaRepository<User, Long>{

}

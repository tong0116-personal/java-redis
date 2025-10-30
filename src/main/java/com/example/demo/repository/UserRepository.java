package com.example.demo.repository;

import com.example.demo.entity.UserEntity;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserRepository {
    UserEntity selectUserByUserId(@Param("userId") String userId);

    List<Integer> getAllUserIds();

    void insertUser(@Param("user") UserEntity user);

    void updateUser(@Param("user") UserEntity user);
}

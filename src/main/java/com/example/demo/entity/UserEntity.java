package com.example.demo.entity;

import lombok.Data;

@Data
public class UserEntity {
    private Integer userId;
    private String userName;
    private String password;
    private Integer age;
    private String gender;
    private String email;
}

package com.example.demo.dto;

import lombok.Data;

@Data
public class UserDTO {
    private Integer userId;
    private String userName;
    private String password;
    private Integer age;
    private String gender;
    private String email;
}

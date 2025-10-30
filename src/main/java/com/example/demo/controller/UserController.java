package com.example.demo.controller;

import com.example.demo.dto.UserDTO;
import com.example.demo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/user")
public class UserController {

    @Autowired
    private UserService userService;

    @GetMapping("/getUser/{userId}")
    public UserDTO getUser(@PathVariable("userId") String userId) {
        return userService.getUser(userId);
    }

    @RequestMapping("/insertUser")
    public void insertUser(@RequestBody UserDTO user) {
        userService.insertUser(user);
    }

    @RequestMapping("/updateUser")
    public void updateUser(@RequestBody UserDTO user) {
        userService.updateUser(user);
    }
}

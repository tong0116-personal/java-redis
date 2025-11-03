package com.example.demo.controller;

import com.example.demo.request.RedPackageRequest;
import com.example.demo.response.RedPackageResponse;
import com.example.demo.service.RedPackageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
public class RedPackageController {

    @Autowired
    private RedPackageService redPackageService;

    @PostMapping("/grab")
    private String grabRedPackage(String redPackageKey, String userId) {
        return redPackageService.grab(redPackageKey, userId);
    }

    @PostMapping("/send")
    private RedPackageResponse sendRedPackage(@RequestBody RedPackageRequest request) {
        return redPackageService.send(request);
    }
}

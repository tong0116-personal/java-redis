package com.example.demo.service;

import com.example.demo.request.RedPackageRequest;
import com.example.demo.response.RedPackageResponse;

import java.math.BigDecimal;

public interface RedPackageService {
    RedPackageResponse send(RedPackageRequest request);

    String grab(String redPackageKey, String userId);
}

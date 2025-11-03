package com.example.demo.response;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class RedPackageResponse {

    private String key;
    BigDecimal[] amounts;

}

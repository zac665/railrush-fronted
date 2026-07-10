package com.railrush.controller;

import com.railrush.common.result.Result;
import com.railrush.pojo.dto.WalletRecordDTO;
import com.railrush.service.WalletService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

@RestController
@Slf4j
@RequestMapping("/wallet")
public class WalletController {

    @Autowired
    private WalletService walletService;

    @GetMapping
    public Result getWallet(){
        return walletService.getWallet();
    }

    @PostMapping("/recharge")
    public Result recharge(@RequestBody Map<String, BigDecimal> amount){
        return walletService.recharge(amount.get("amount"));
    }

    @GetMapping("/records")
    public Result getWalletRecords(WalletRecordDTO walletRecordDTO){
        return walletService.getWalletRecords(walletRecordDTO);
    }
}

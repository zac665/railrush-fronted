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

    /**
     * 获取钱包信息
     * @return
     */
    @GetMapping
    public Result getWallet(){
        return walletService.getWallet();
    }

    /**
     * 充值
     * @param amount
     * @return
     */
    @PostMapping("/recharge")
    public Result recharge(@RequestBody Map<String, BigDecimal> amount){
        return walletService.recharge(amount.get("amount"));
    }

    /**
     * 获取钱包记录
     * @param walletRecordDTO
     * @return
     */
    @GetMapping("/records")
    public Result getWalletRecords(WalletRecordDTO walletRecordDTO){
        return walletService.getWalletRecords(walletRecordDTO);
    }

    @PostMapping("/register")
    public Result registerWallet(){
        return walletService.registerWallet();
    }

    @DeleteMapping
    public Result deleteWallet(){
        return walletService.deleteWallet();
    }
}

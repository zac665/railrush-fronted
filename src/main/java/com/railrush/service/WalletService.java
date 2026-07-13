package com.railrush.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.railrush.common.result.Result;
import com.railrush.pojo.dto.WalletRecordDTO;
import com.railrush.pojo.entity.Wallet;

import java.math.BigDecimal;

public interface WalletService extends IService<Wallet> {
    Result getWallet();

    Result recharge(BigDecimal amount);

    Result getWalletRecords(WalletRecordDTO walletRecordDTO);

    Result registerWallet();

    Result deleteWallet();
}

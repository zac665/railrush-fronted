package com.railrush.service.impl;

import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.common.constant.WalletConstant;
import com.railrush.common.result.Result;
import com.railrush.common.util.UserContext;
import com.railrush.mapper.WalletMapper;
import com.railrush.pojo.dto.PageDTO;
import com.railrush.pojo.dto.WalletRecordDTO;
import com.railrush.pojo.entity.Wallet;
import com.railrush.pojo.entity.WalletRecord;
import com.railrush.pojo.vo.WalletVO;
import com.railrush.service.WalletRecordService;
import com.railrush.service.WalletService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@Slf4j
public class WalletServiceImpl extends ServiceImpl<WalletMapper, Wallet> implements WalletService {

    @Autowired
    private WalletRecordService walletRecordService;

    @Override
    public Result getWallet() {
        Long userId = UserContext.getUserId();
        if(userId == null){
            return Result.fail("用户未登录");
        }
        Wallet wallet = query().eq(userId != null, "user_id", userId).one();
        if(wallet ==null){
            return Result.fail("钱包未注册");
        }
        WalletVO walletVO =new WalletVO();
        walletVO.setBalance(wallet.getBalance());
        return Result.ok(walletVO);
    }

    @Override
    public Result recharge(BigDecimal amount) {
        Long userId = UserContext.getUserId();
        if(userId == null){
            return Result.fail("用户未登录");
        }
        log.info("用户: {} 充值: {}元", userId, amount);
        Wallet wallet = query().eq("user_id", userId).one();
        if(wallet == null){
            return Result.fail("钱包未注册");
        }
        if(amount == null || amount.doubleValue() <= 0){
            return Result.fail("充值金额必须大于零");
        }
        if(amount.doubleValue() > 10000){
            return Result.fail("充值金额不能超过10000元");
        }
        wallet.setBalance(wallet.getBalance().add(amount));
        wallet.setUpdatedAt(LocalDateTime.now());
        updateById(wallet);

        // 添加钱包记录
        WalletRecord walletRecord = new WalletRecord();
        walletRecord.setUserId(userId);
        walletRecord.setWalletId(wallet.getId());
        walletRecord.setAmount(amount);
        walletRecord.setType(WalletConstant.WALLET_RECORD_RECHARGE);
        walletRecord.setCreatedAt(LocalDateTime.now());
        walletRecordService.save(walletRecord);
        return Result.ok("充值成功,金额:"+amount+"元");
    }

    @Override
    public Result getWalletRecords(WalletRecordDTO walletRecordDTO) {
        Long userId = UserContext.getUserId();
        if(userId == null){
            return Result.fail("用户未登录");
        }
        Page<WalletRecord> page=walletRecordDTO.toMPPage(new OrderItem().setAsc(false).setColumn("created_at"));
        log.info("分页查询钱包记录, page: {}, size: {}", page.getCurrent(), page.getSize());
        Page<WalletRecord> walletRecordPage = walletRecordService.query()
                .eq("user_id", userId)
                .eq(walletRecordDTO.getType() != null, "type", walletRecordDTO.getType())
                .page(page);

        return Result.ok(PageDTO.of(walletRecordPage, WalletRecordDTO.class));
    }
}

package com.railrush.service.impl;

import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.railrush.common.constant.RedisKeyConstant;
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
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class WalletServiceImpl extends ServiceImpl<WalletMapper, Wallet> implements WalletService {

    @Autowired
    private WalletRecordService walletRecordService;
    @Autowired
    private RedissonClient redissonClient;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper=new ObjectMapper().registerModule(new JavaTimeModule());

    private void evictWalletCache(Long userId){
        stringRedisTemplate.delete(RedisKeyConstant.WALLET_CACHE_PREFIX+userId);
    }

    @Override
    public Result getWallet() {
        Long userId = UserContext.getUserId();
        if(userId == null){
            return Result.fail("用户未登录");
        }
        String cacheKey=RedisKeyConstant.WALLET_CACHE_PREFIX+userId;
        String cache=stringRedisTemplate.opsForValue().get(cacheKey);
        if(cache!=null){
            try{
                return Result.ok(objectMapper.readValue(cache, WalletVO.class));
            }catch (Exception e){
                log.warn("缓存数据解析失败, cache: {}", cache, e);
            }
        }
        Wallet wallet = query().eq(userId != null, "user_id", userId).one();
        if(wallet ==null){
            return Result.fail("钱包未注册，请先注册");
        }
        WalletVO walletVO =new WalletVO();
        walletVO.setBalance(wallet.getBalance());
        walletVO.setUpdatedAt(wallet.getUpdatedAt());
        try {
            String cacheValue = objectMapper.writeValueAsString(walletVO);
            int ttl=RedisKeyConstant.LIST_CACHE_EXPIRE_TIME
                    + ThreadLocalRandom.current().nextInt(60*2);
            stringRedisTemplate.opsForValue().set(cacheKey, cacheValue, ttl, TimeUnit.SECONDS);
        }catch (Exception e){
            log.warn("缓存数据写入失败, walletVO: {}", walletVO, e);
        }
        return Result.ok(walletVO);
    }

    @Override
    public Result recharge(BigDecimal amount) {
        Long userId = UserContext.getUserId();
        if(userId == null){
            return Result.fail("用户未登录");
        }
        if(amount == null || amount.doubleValue() <= 0){
            return Result.fail("充值金额必须大于零");
        }
        if(amount.doubleValue() > 10000){
            return Result.fail("充值金额不能超过10000元");
        }
        //分布式锁
        RLock lock=redissonClient.getLock(RedisKeyConstant.WALLET_RECHARGE_LOCK+userId);
        boolean locked=false;
        try {
            locked=lock.tryLock(3,10, TimeUnit.SECONDS);
            if(!locked){
                return Result.fail("操作正在处理中，请稍后重试");
            }
            log.info("用户: {} 充值: {}元", userId, amount);
            Wallet wallet = query().eq("user_id", userId).one();
            if(wallet == null){
                return Result.fail("钱包未注册");
            }
            wallet.setBalance(wallet.getBalance().add(amount));
            wallet.setUpdatedAt(LocalDateTime.now());
            updateById(wallet);
            // 删除缓存
            evictWalletCache(userId);
            // 添加钱包记录
            WalletRecord walletRecord = new WalletRecord();
            walletRecord.setUserId(userId);
            walletRecord.setWalletId(wallet.getId());
            walletRecord.setAmount(amount);
            walletRecord.setType(WalletConstant.WALLET_RECORD_RECHARGE);
            walletRecord.setCreatedAt(LocalDateTime.now());
            walletRecordService.save(walletRecord);
            return Result.ok("充值成功,金额:"+amount+"元");
        } catch (InterruptedException e) {
            log.warn("充值获取锁被中断,userId:{}",userId,e);
            return Result.fail("系统繁忙，请稍后重试");
        } finally {
            if(locked&&lock.isHeldByCurrentThread()){
                lock.unlock();
            }
        }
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

    @Override
    public Result registerWallet() {
        if(UserContext.getUserId() == null){
            return Result.fail("用户未登录");
        }
        if(query().eq("user_id", UserContext.getUserId()).one() != null){
            return Result.fail("钱包已存在");
        }
        Wallet wallet = new Wallet();
        wallet.setUserId(UserContext.getUserId());
        wallet.setBalance(BigDecimal.ZERO);
        wallet.setUpdatedAt(LocalDateTime.now());
        save(wallet);
        return Result.ok("钱包注册成功");
    }

    @Override
    public Result deleteWallet() {
        if(UserContext.getUserId() == null){
            return Result.fail("用户未登录");
        }
        Wallet wallet = query().eq("user_id", UserContext.getUserId()).one();
        if(wallet == null){
            return Result.fail("钱包不存在");
        }
        List<WalletRecord> walletRecords = walletRecordService.query()
                .eq("wallet_id", wallet.getId())
                .list();
        if(!walletRecords.isEmpty()){
            walletRecords.stream().map(WalletRecord::getId).forEach(walletRecordService::removeById);
        }
        removeById(wallet.getId());
        evictWalletCache(UserContext.getUserId());

        return Result.ok("钱包删除成功");
    }
}

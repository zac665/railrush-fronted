package com.railrush.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.common.constant.RefundConstant;
import com.railrush.common.constant.WalletConstant;
import com.railrush.common.result.Result;
import com.railrush.common.util.UserContext;
import com.railrush.mapper.OrderMapper;
import com.railrush.mapper.RefundMapper;
import com.railrush.pojo.dto.RefundDTO;
import com.railrush.pojo.entity.*;
import com.railrush.pojo.vo.OrderDetail;
import com.railrush.pojo.vo.RefundVO;
import com.railrush.service.RefundService;
import com.railrush.service.TrainStockService;
import com.railrush.service.WalletRecordService;
import com.railrush.service.WalletService;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class RefundServiceImpl extends ServiceImpl<RefundMapper, Refund> implements RefundService {

    @Autowired
    private OrderServiceImpl orderServiceImpl;
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private RedissonClient redissonClient;
    @Autowired
    private WalletService walletService;
    @Autowired
    private WalletRecordService walletRecordService;
    @Autowired
    private TrainStockService trainStockService;

    @Override
    public Result refund(String orderNo, RefundDTO refundDTO) {
        Long currentUserId = UserContext.getUserId();
        if (currentUserId == null) {
            return Result.fail("用户未登录");
        }
        RLock lock = redissonClient.getLock(RedisKeyConstant.ORDER_REFUND_LOCK + orderNo);
        boolean locked = false;
        try {
            locked = lock.tryLock(3, 10, TimeUnit.SECONDS);
            if (!locked) {
                return Result.fail("退票正在处理中，请稍后再试");
            }
            Order order = orderMapper.selectByOrderNo(orderNo);
            if (order == null) {
                return Result.fail("订单不存在");
            }
            if (!currentUserId.equals(order.getUserId())) {
                return Result.fail("无权操作此订单");
            }
            if (order.getStatus() != OrderConstant.ORDER_STATUS_PAID) {
                return Result.fail("该订单状态不可退票");
            }
            Refund existRefund = query().eq("order_no", orderNo).one();
            if (existRefund != null) {
                return Result.fail("该订单已申请退票");
            }
            LocalDateTime time = LocalDateTime.of(order.getTrainDate(), order.getStartTime().toLocalTime());
            if (!LocalDateTime.now().isBefore(time.minusHours(RefundConstant.REFUND_TIMEOUT))) {
                return Result.fail("退票时间已过");
            }
            OrderDetail orderDetail = orderServiceImpl.getOrderDetail(order);
            // 先创建退款记录，状态为处理中
            Refund refund = new Refund();
            refund.setOrderId(order.getId());
            refund.setUserId(order.getUserId());
            refund.setOrderNo(order.getOrderNo());
            refund.setTotalAmount(orderDetail.getTotalAmount());
            refund.setRefundFee(orderDetail.getRefundFee());
            refund.setRefundAmount(orderDetail.getRefundAmount());
            refund.setReason(refundDTO.getReason());
            refund.setRemark(refundDTO.getRemark());
            refund.setStatus(RefundConstant.REFUND_STATUS_PROCESSING);
            refund.setCreatedAt(LocalDateTime.now());
            save(refund);
            // 发送MQ消息进行异步处理
            Map<String, Object> map = new HashMap<>();
            map.put("orderId", order.getId());
            map.put("userId", order.getUserId());
            map.put("orderNo", order.getOrderNo());
            map.put("refundId", refund.getId());
            // 补充库存返还所需字段
            map.put("trainId", order.getTrainId());
            map.put("trainNo", order.getTrainNo());
            map.put("trainDate", order.getTrainDate().toString());
            map.put("seatType", order.getSeatType());
            map.put("seatCount", order.getSeatCount());
            try {
                rabbitTemplate.convertAndSend(RefundConstant.REFUND_QUEUE, map);
            } catch (Exception mqEx) {
                // MQ发送失败：删除已落库的退款记录，防止永久卡在"处理中"
                log.error("退款MQ消息发送失败，回滚退款记录, orderNo={}", orderNo, mqEx);
                removeById(refund.getId());
                return Result.fail("系统繁忙，退票申请未提交成功，请稍后重试");
            }
            return Result.ok();
        } catch (InterruptedException e) {
            log.warn("退票获取锁被中断, orderNo={}", orderNo, e);
            return Result.fail("系统繁忙，请稍后重试");
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    @Override
    public Result getRefund(String orderNo) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if(order == null) return Result.fail("订单不存在");
        Refund refund = query().eq("order_no", orderNo).one();
        if(refund == null){
            return Result.fail("退票记录不存在");
        }

        RefundVO refundVO = new RefundVO();
        BeanUtils.copyProperties(refund, refundVO);
        refundVO.setTrainNo(order.getTrainNo());
        refundVO.setFromStationName(order.getFromStationName());
        refundVO.setToStationName(order.getToStationName());
        refundVO.setTrainDate(order.getTrainDate());
        refundVO.setStartTime(order.getStartTime());

        return Result.ok(refundVO);
    }

    /**
     * 处理退票事务
     * @param refund     退票记录
     * @param trainId    车次ID
     * @param trainDate  车次日期
     * @param seatType   座席类型
     * @param seatCount  座席数量
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processRefundTransaction(Refund refund, Long trainId, LocalDate trainDate, String seatType, int seatCount) {
        //CAS:原子地将processing->success，影响0行说明已处理(幂等)
        boolean casSuccess = update()
                .eq("id", refund.getId())
                .eq("status", RefundConstant.REFUND_STATUS_PROCESSING)
                .set("status", RefundConstant.REFUND_STATUS_SUCCESS)
                .update();
        if(!casSuccess){
            log.warn("退票处理重复,跳过,orderNo={}", refund.getOrderNo());
            return;
        }

        //更新订单为已退票
        orderServiceImpl.update()
                .eq("order_no", refund.getOrderNo())
                .set("status", OrderConstant.ORDER_STATUS_REFUND)
                .update();

        //钱包加钱+写流水
        Long userId=refund.getUserId();
        Wallet wallet=walletService.query().eq("user_id", userId).one();
        if(wallet!=null){
            wallet.setBalance(wallet.getBalance().add(refund.getRefundAmount()));
            walletService.updateById(wallet);

            WalletRecord walletRecord = new WalletRecord();
            walletRecord.setUserId(userId);
            walletRecord.setWalletId(wallet.getId());
            walletRecord.setAmount(refund.getRefundAmount());
            walletRecord.setType(WalletConstant.WALLET_RECORD_REFUND);
            walletRecord.setOrderId(refund.getOrderId());
            walletRecord.setRemark("退票退款:" + refund.getOrderNo());
            walletRecord.setCreatedAt(LocalDateTime.now());
            walletRecordService.save(walletRecord);
        }

        //数据库库存返还（带下界保护，防止sold变为负数）
        boolean stockUpdated = trainStockService.update(
                new LambdaUpdateWrapper<TrainStock>()
                        .eq(TrainStock::getTrainId, trainId)
                        .eq(TrainStock::getTrainDate,trainDate)
                        .eq(TrainStock::getSeatType, seatType)
                        .ge(TrainStock::getSold, seatCount)
                        .setSql("sold=sold-" + seatCount)
        );
        if (!stockUpdated) {
            log.error("订单{}数据库库存返还失败，sold不足", refund.getOrderNo());
            throw new RuntimeException("订单" + refund.getOrderNo() + "数据库库存返还失败");
        }
    }

}

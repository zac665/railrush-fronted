package com.railrush.listener;

import cn.hutool.core.util.StrUtil;
import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RefundConstant;
import com.railrush.common.constant.WalletConstant;
import com.railrush.pojo.entity.Refund;
import com.railrush.pojo.entity.Wallet;
import com.railrush.pojo.entity.WalletRecord;
import com.railrush.service.OrderService;
import com.railrush.service.RefundService;
import com.railrush.service.WalletRecordService;
import com.railrush.service.WalletService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Component
@Slf4j
public class RefundQueueListener {

    @Autowired
    private RefundService refundService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private WalletService walletService;
    @Autowired
    private WalletRecordService walletRecordService;

    @RabbitListener(queues = RefundConstant.REFUND_QUEUE)
    public void handleRefundMessage(Map<String, Object> message) {
        String orderNo = (String) message.get("orderNo");
        try {
            Refund existRefund = refundService.query().eq("order_no",orderNo).one();
            if(existRefund != null){
                log.info("订单{}已存在退款记录，不再重复处理", orderNo);
                return;
            }
            // 创建退款记录
            Refund refund = new Refund();
            refund.setOrderId(((Number) message.get("orderId")).longValue());
            refund.setUserId(((Number) message.get("userId")).longValue());
            refund.setOrderNo(orderNo);
            refund.setTotalAmount(new BigDecimal(message.get("totalAmount").toString()));
            refund.setRefundFee(new BigDecimal(message.get("refundFee").toString()));
            refund.setRefundAmount(new BigDecimal(message.get("refundAmount").toString()));
            refund.setReason((String) message.get("reason"));
            if(StrUtil.isNotBlank((String) message.get("remark"))){
                refund.setRemark((String) message.get("remark"));
            }
            refund.setStatus(((Number) message.get("status")).intValue());
            refund.setCreatedAt(LocalDateTime.now());
            refundService.save(refund);
            // 更新订单状态
            orderService.update()
                    .eq("order_no", orderNo)
                    .set("status", OrderConstant.ORDER_STATUS_REFUND)
                    .update();
            // 更新用户钱包余额
            Long userId = refund.getUserId();
            Wallet wallet=walletService.query().eq("user_id", userId).one();
            if(wallet != null) {
                wallet.setBalance(wallet.getBalance().add(refund.getTotalAmount()));
                walletService.updateById(wallet);
                // 保存钱包记录
                WalletRecord walletRecord = new WalletRecord();
                walletRecord.setUserId(userId);
                walletRecord.setWalletId(wallet.getId());
                walletRecord.setAmount(refund.getTotalAmount());
                walletRecord.setType(WalletConstant.WALLET_RECORD_REFUND);
                walletRecord.setOrderId(refund.getOrderId());
                walletRecord.setRemark("退票退款:" + orderNo);
                walletRecord.setCreatedAt(LocalDateTime.now());
                walletRecordService.save(walletRecord);
            }
        }catch (DuplicateKeyException e){
            log.info("订单{}已存在退款记录，不再重复处理", orderNo);
        }catch (Exception e) {
            log.error("处理订单消息异常: orderNo={}:{}",orderNo, e.getMessage(), e);
            throw e;
        }
    }
}

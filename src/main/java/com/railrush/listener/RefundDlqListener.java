package com.railrush.listener;

import com.railrush.common.constant.RefundConstant;
import com.railrush.pojo.entity.Refund;
import com.railrush.service.RefundService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 退款死信队列监听器
 * 当退款消息在主队列重试耗尽后进入DLQ，由此监听器负责兜底清理：
 * 将退款记录标记为失败，防止退款永久卡在"处理中"状态。
 */
@Slf4j
@Component
public class RefundDlqListener {

    @Autowired
    private RefundService refundService;

    @RabbitListener(queues = RefundConstant.REFUND_DLQ)
    public void handleDeadLetterRefund(Map<String, Object> message) {
        String orderNo = (String) message.get("orderNo");
        log.warn("收到退款死信消息，开始兜底处理: {}", message);

        try {
            Refund refund = refundService.query().eq("order_no", orderNo).one();
            if (refund == null) {
                log.warn("订单{}退款记录不存在，跳过死信处理", orderNo);
                return;
            }
            // 仅当仍处于"处理中"时才标记为失败（CAS幂等）
            boolean updated = refundService.update()
                    .eq("id", refund.getId())
                    .eq("status", RefundConstant.REFUND_STATUS_PROCESSING)
                    .set("status", RefundConstant.REFUND_STATUS_FAILED)
                    .update();
            if (updated) {
                log.info("订单{}退款死信兜底处理完成，状态已置为失败", orderNo);
            } else {
                log.info("订单{}退款已处理过，跳过死信兜底", orderNo);
            }
        } catch (Exception e) {
            // DLQ处理失败仅记录日志，不再抛异常（避免DLQ无限重试循环）
            log.error("订单{}退款死信兜底处理异常，需人工介入", orderNo, e);
        }
    }
}

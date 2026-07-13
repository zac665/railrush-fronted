package com.railrush.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.railrush.common.result.Result;
import com.railrush.pojo.dto.RefundDTO;
import com.railrush.pojo.entity.Refund;

import java.util.Map;

public interface RefundService extends IService<Refund> {
    Result refund(String orderNo, RefundDTO refundDTO);

    Result getRefund(String orderNo);

}

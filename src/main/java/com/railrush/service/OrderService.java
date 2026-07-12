package com.railrush.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.railrush.common.result.Result;
import com.railrush.pojo.dto.*;
import com.railrush.pojo.entity.Order;
import jakarta.servlet.http.HttpServletRequest;

public interface OrderService extends IService<Order> {
    Result confirm(OrderConfirmDTO orderConfirmDTO);

    Result submit(HttpServletRequest request, OrderSubmitDTO orderSubmitDTO);

    Result status(String orderNo);

    Result getOrders(OrderDTO orderDTO);

    Result getOrderDetails(String orderNo);

    Result cancelOrder(String orderNo);

    Result payOrder(String orderNo, PayOrderDTO payOrderDTO);
}

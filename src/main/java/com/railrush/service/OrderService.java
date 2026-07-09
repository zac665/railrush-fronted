package com.railrush.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.railrush.common.result.Result;
import com.railrush.pojo.dto.OrderConfirmDTO;
import com.railrush.pojo.dto.OrderSubmitDTO;
import com.railrush.pojo.entity.Order;
import jakarta.servlet.http.HttpServletRequest;

public interface OrderService extends IService<Order> {
    Result confirm(OrderConfirmDTO orderConfirmDTO);

    Result submit(HttpServletRequest request, OrderSubmitDTO orderSubmitDTO);

    Result status(String orderId);

    Result getOrders();

    Result getOrderDetails(Long orderId);

    Result cancelOrder(Long orderId);
}

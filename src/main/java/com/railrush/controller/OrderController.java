package com.railrush.controller;

import com.railrush.common.result.Result;
import com.railrush.pojo.dto.OrderConfirmDTO;
import com.railrush.pojo.dto.OrderSubmitDTO;
import com.railrush.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@RequestMapping("/orders")
public class OrderController {

    @Autowired
    private OrderService orderService;

    /**
     * 订单确认
     */
    @GetMapping("/confirm")
    public Result confirm(OrderConfirmDTO orderConfirmDTO) {
        return orderService.confirm(orderConfirmDTO);
    }

    /**
     * 订单提交
     */
    @PostMapping("/submit")
    public Result submit(HttpServletRequest request,
                         @RequestBody OrderSubmitDTO orderSubmitDTO) {
        return orderService.submit(request, orderSubmitDTO);
    }

    /**
     * 订单状态
     */
    @GetMapping("/{orderId}/status")
    public Result status(@PathVariable String orderId) {
        return orderService.status(orderId);
    }

    @GetMapping
    public Result getOrders() {
        return orderService.getOrders();
    }

    @GetMapping("/{orderId}")
    public Result getOrderDetails(@PathVariable Long orderId) {
        return orderService.getOrderDetails(orderId);
    }

    @PostMapping("/{orderId}/cancel")
    public Result cancelOrder(@PathVariable Long orderId) {
        return orderService.cancelOrder(orderId);
    }
}

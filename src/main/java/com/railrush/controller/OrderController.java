package com.railrush.controller;

import com.railrush.common.result.Result;
import com.railrush.pojo.dto.*;
import com.railrush.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@RequestMapping("/order")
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
    @GetMapping("/{orderNo}/status")
    public Result status(@PathVariable String orderNo) {
        return orderService.status(orderNo);
    }

    @GetMapping
    public Result getOrders(OrderDTO orderDTO) {
        return orderService.getOrders(orderDTO);
    }

    @GetMapping("/{orderNo}")
    public Result getOrderDetails(@PathVariable String orderNo) {
        return orderService.getOrderDetails(orderNo);
    }

    @PostMapping("/{orderNo}/cancel")
    public Result cancelOrder(@PathVariable String orderNo) {
        return orderService.cancelOrder(orderNo);
    }

    @PostMapping("/pay/{orderNo}")
    public Result payOrder(@PathVariable String orderNo, @RequestBody PayOrderDTO payOrderDTO) {
        return orderService.payOrder(orderNo, payOrderDTO);
    }
}

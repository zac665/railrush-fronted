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

    @GetMapping("/confirm")
    public Result confirm(OrderConfirmDTO orderConfirmDTO) {
        return orderService.confirm(orderConfirmDTO);
    }

    @PostMapping("/submit")
    public Result submit(HttpServletRequest request,
                         @RequestBody OrderSubmitDTO orderSubmitDTO) {
        return orderService.submit(request, orderSubmitDTO);
    }
}

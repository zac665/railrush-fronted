package com.railrush.controller;

import com.railrush.common.result.Result;
import com.railrush.pojo.dto.RefundDTO;
import com.railrush.service.RefundService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@RequestMapping("/refund")
public class RefundController {

    @Autowired
    private RefundService refundService;

    @GetMapping("/{orderNo}")
    public Result getRefund(@PathVariable String orderNo){
        return refundService.getRefund(orderNo);
    }

    @PostMapping("/{orderNo}")
    public Result refund(@PathVariable String orderNo, @RequestBody RefundDTO refundDTO) {
        return refundService.refund(orderNo, refundDTO);
    }

}

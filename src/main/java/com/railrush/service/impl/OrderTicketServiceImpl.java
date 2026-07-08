package com.railrush.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.mapper.OrderTicketMapper;
import com.railrush.pojo.entity.OrderTicket;
import com.railrush.service.OrderTicketService;
import org.springframework.stereotype.Service;

@Service
public class OrderTicketServiceImpl extends ServiceImpl<OrderTicketMapper, OrderTicket> implements OrderTicketService {
}

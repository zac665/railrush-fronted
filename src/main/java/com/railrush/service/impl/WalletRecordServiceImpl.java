package com.railrush.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.mapper.WalletRecordMapper;
import com.railrush.pojo.entity.WalletRecord;
import com.railrush.service.WalletRecordService;
import org.springframework.stereotype.Service;

@Service
public class WalletRecordServiceImpl extends ServiceImpl<WalletRecordMapper, WalletRecord> implements WalletRecordService {
}

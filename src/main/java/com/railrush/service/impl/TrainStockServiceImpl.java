package com.railrush.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.common.result.PageResult;
import com.railrush.common.result.Result;
import com.railrush.common.util.UserContext;
import com.railrush.mapper.AuthMapper;
import com.railrush.mapper.TrainStockMapper;
import com.railrush.pojo.dto.TrainStockDTO;
import com.railrush.mapper.TrainMapper;
import com.railrush.pojo.entity.Train;
import com.railrush.pojo.entity.TrainStock;
import com.railrush.pojo.vo.TrainStockVO;
import com.railrush.service.TrainStockService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TrainStockServiceImpl extends ServiceImpl<TrainStockMapper, TrainStock> implements TrainStockService {

    @Autowired
    private TrainMapper trainMapper;
    @Autowired
    private AuthMapper authMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public Result getTrainStocks(TrainStockDTO trainStockDTO) {
        Page<TrainStock> trainStockPage = trainStockDTO.toMPPage(new OrderItem().setColumn("train_date").setAsc(false));

        //获取查询条件
        String trainNo = trainStockDTO.getTrainNo();
        LocalDate trainDate = trainStockDTO.getTrainDate();
        String seatType = trainStockDTO.getSeatType();
        //查询（空字符串不当作筛选条件）
        trainStockPage = query()
                .eq(trainDate != null, "train_date", trainDate)
                .eq(StrUtil.isNotBlank(seatType), "seat_type", seatType)
                .page(trainStockPage);
        //建立id与trainNo的映射
        List<TrainStock> trainStocks = trainStockPage.getRecords();
        Set<Long> trainIds = trainStocks.stream().map(TrainStock::getTrainId).collect(Collectors.toSet());
        Map<Long,String> trainNoMap=trainIds.isEmpty()?Map.of():
                trainMapper.selectBatchIds(trainIds).stream()
                        .collect(Collectors.toMap(Train::getId, Train::getTrainNo));
        //转换成VO
        List<TrainStockVO> trainStockVOs=trainStocks.stream()
                .map(ts->new TrainStockVO(
                        ts.getId(),
                        trainNoMap.get(ts.getTrainId()),
                        ts.getTrainDate(),
                        ts.getSeatType(),
                        ts.getPrice(),
                        ts.getTotal(),
                        ts.getSold(),
                        ts.getStock()
                )).collect(Collectors.toList());

        return Result.ok(new PageResult<>(trainStockPage.getTotal(), trainStockVOs));
    }

    @Override
    public Result addStock(TrainStockDTO trainStockDTO) {
        if(isAdmin() <=0){
            if(isAdmin() == 0){
                return Result.fail("用户未登录");
            }
            return Result.fail("用户无权限");
        }
        String trainNo = trainStockDTO.getTrainNo();
        LocalDate trainDate = trainStockDTO.getTrainDate();
        String seatType = trainStockDTO.getSeatType();
        BigDecimal price = trainStockDTO.getPrice();
        Integer total = trainStockDTO.getTotal();
        if (trainNo == null || trainDate == null || seatType == null || price == null || total == null) {
            return Result.fail("参数不能为空");
        }
        TrainStock trainStock = new TrainStock();
        Train train = trainMapper.selectByTrainNo(trainNo);
        if (train == null) {
            return Result.fail("列车不存在");
        }
        trainStock.setTrainId(train.getId());
        trainStock.setTrainDate(trainDate);
        trainStock.setSeatType(seatType);
        trainStock.setPrice(price);
        trainStock.setTotal(total);
        trainStock.setSold(0);
        save(trainStock);
        evictTrainsCache(trainDate);

        return Result.ok("添加成功");
    }

    @Override
    public Result updateStock(TrainStockDTO trainStockDTO, Long id) {
        if(isAdmin() <=0){
            if(isAdmin() == 0){
                return Result.fail("用户未登录");
            }
            return Result.fail("用户无权限");
        }
        TrainStock trainStock = getById(id);
        if (trainStock == null) {
            return Result.fail("车票不存在");
        }
        Train train = trainMapper.selectByTrainNo(trainStockDTO.getTrainNo());
        if (train == null) {
            return Result.fail("列车不存在");
        }
        Long trainId = trainStock.getTrainId();
        LocalDate trainDate = trainStockDTO.getTrainDate();
        String seatType = trainStockDTO.getSeatType();
        BigDecimal price = trainStockDTO.getPrice();
        Integer total = trainStockDTO.getTotal();
        if(trainId==null || trainDate==null || seatType==null || price==null || total==null){
            return Result.fail("参数不能为空");
        }
        trainStock.setTrainId(trainId);
        trainStock.setTrainDate(trainDate);
        trainStock.setSeatType(seatType);
        trainStock.setPrice(price);
        trainStock.setTotal(total);
        updateById(trainStock);
        evictTrainsCache(trainDate);

        return Result.ok("修改成功");
    }

    @Override
    public Result deleteStock(Long id) {
        if(isAdmin() <=0){
            if(isAdmin() == 0){
                return Result.fail("用户未登录");
            }
            return Result.fail("用户无权限");
        }
        TrainStock trainStock = getById(id);
        if (trainStock != null) {
            removeById(id);
            evictTrainsCache(trainStock.getTrainDate());
        }
        return Result.ok("删除成功");
    }

    private int isAdmin() {
        Long userId = UserContext.getUserId();
        if(userId == null){
            return 0;
        }
        String authRole=authMapper.selectById(userId).getRole();
        if(!"admin".equals(authRole)){
            return -1;
        }
        return 1;
    }

    private void evictTrainsCache(LocalDate trainDate) {
        if(trainDate == null){
            return;
        }
        //按前缀 SCAN 匹配删除
        String pattern= RedisKeyConstant.TRAIN_LIST_CACHE_KEY+"*:" +trainDate;
        Set<String> cacheKeys=stringRedisTemplate.keys(pattern);
        if(cacheKeys!=null && !cacheKeys.isEmpty()){
            stringRedisTemplate.delete(cacheKeys);
        }
    }
}


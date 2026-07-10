package com.railrush.pojo.dto;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor

public class PageQuery implements Serializable {
    private int page;
    private int pageSize;
    private String sortBy;
    private boolean isAsc;

    public <T> Page<T> toMPPage(OrderItem ...items) {
        Page<T> page=Page.of(this.page, this.pageSize);
        if(StrUtil.isNotBlank(this.sortBy)){
            page.addOrder(new OrderItem().setColumn(this.sortBy).setAsc(this.isAsc));
        }else if(items!=null){
            page.addOrder(items);
        }
        return page;
    }

    public <T> Page<T> toMPPageDefaultSortByUpdateTime() {
        return toMPPage(new OrderItem().setColumn("update_time").setAsc(false));
    }
    public <T> Page<T> toMPPageDefaultSortBycreateTime() {
        return toMPPage(new OrderItem().setColumn("create_time").setAsc(false));
    }
}

package com.example.sys.module.demo.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.sys.module.demo.customer.entity.DemoCustomer;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DemoCustomerMapper extends BaseMapper<DemoCustomer> {
}

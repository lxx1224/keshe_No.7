package com.waimai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.waimai.common.BusinessException;
import com.waimai.common.Result;
import com.waimai.entity.Address;
import com.waimai.mapper.AddressMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 收货地址接口
 */
@RestController
@RequestMapping("/api/address")
@RequiredArgsConstructor
public class AddressController {

    private final AddressMapper addressMapper;

    @GetMapping("/list")
    public Result<List<Address>> list(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return Result.ok(addressMapper.selectList(new LambdaQueryWrapper<Address>()
                .eq(Address::getUserId, userId).orderByDesc(Address::getIsDefault)));
    }

    /** 校验必填字段，返回错误提示；合法则返回 null */
    private String validate(Address address) {
        if (isBlank(address.getConsignee())) return "收货人不能为空";
        if (isBlank(address.getPhone())) return "联系电话不能为空";
        if (!address.getPhone().matches("^1[3-9]\\d{9}$")) return "联系电话格式不正确（11位手机号）";
        if (isBlank(address.getDetail())) return "详细地址不能为空";
        return null;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    @PostMapping
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> add(@RequestBody Address address, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        String error = validate(address);
        if (error != null) return Result.error(error);
        address.setId(null);
        address.setUserId(userId);
        if (address.getIsDefault() != null && address.getIsDefault() == 1) {
            addressMapper.update(null, new LambdaUpdateWrapper<Address>()
                    .eq(Address::getUserId, userId).set(Address::getIsDefault, 0));
        }
        addressMapper.insert(address);
        return Result.ok();
    }

    @PutMapping
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> update(@RequestBody Address address, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        Address db = addressMapper.selectById(address.getId());
        if (db == null || !db.getUserId().equals(userId)) throw new BusinessException("地址不存在");
        String error = validate(address);
        if (error != null) return Result.error(error);
        if (address.getIsDefault() != null && address.getIsDefault() == 1) {
            addressMapper.update(null, new LambdaUpdateWrapper<Address>()
                    .eq(Address::getUserId, userId).set(Address::getIsDefault, 0));
        }
        address.setUserId(userId);
        addressMapper.updateById(address);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        Address db = addressMapper.selectById(id);
        if (db == null || !db.getUserId().equals(userId)) throw new BusinessException("地址不存在");
        addressMapper.deleteById(id);
        return Result.ok();
    }
}

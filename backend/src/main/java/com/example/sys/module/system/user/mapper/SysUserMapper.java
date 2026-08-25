package com.example.sys.module.system.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.sys.module.system.user.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 原子扣减 Token 用量：token_used += tokens，配额 > 0 时 clamp 到配额上限。
     * 使用数据库行锁保证并发安全，避免 read-modify-write 的丢失更新。
     */
    @Update("UPDATE sys_user SET token_used = " +
            "CASE WHEN token_quota > 0 AND token_used + #{tokens} > token_quota THEN token_quota " +
            "ELSE token_used + #{tokens} END " +
            "WHERE id = #{userId} AND deleted = 0")
    int deductTokensAtomic(@Param("userId") Long userId, @Param("tokens") long tokens);

    /**
     * 查询用户当前 Token 已用量（原子读，配合扣减后返回前端）。
     */
    @Update("SELECT token_used FROM sys_user WHERE id = #{userId} AND deleted = 0")
    Long selectTokenUsed(@Param("userId") Long userId);
}

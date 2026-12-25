package com.yuan.malladmin.mapper;

import com.yuan.malladmin.model.AdminAccount;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AdminAccountMapper {
    AdminAccount selectByUsername(@Param("username") String username);
    AdminAccount selectAccessStateById(@Param("adminId") Long adminId);
    List<String> selectPermissionCodesByAdminId(@Param("adminId") Long adminId);
    int insert(AdminAccount account);
    int insertRoleByCode(@Param("adminId") Long adminId, @Param("roleCode") String roleCode);
}

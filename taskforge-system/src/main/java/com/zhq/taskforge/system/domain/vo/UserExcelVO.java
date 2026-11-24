package com.zhq.taskforge.system.domain.vo;

import com.alibaba.excel.annotation.ExcelProperty;

import lombok.Data;

/**
 * 用户导入 / 导出行。表头须与 @ExcelProperty 一致。
 */
@Data
public class UserExcelVO {

    @ExcelProperty("用户名称")
    private String userName;

    @ExcelProperty("用户昵称")
    private String nickName;

    @ExcelProperty("手机号")
    private String phonenumber;

    @ExcelProperty("邮箱")
    private String email;

    /** 0=男 1=女 2=未知 */
    @ExcelProperty("性别")
    private String sex;

    /** 0=正常 1=停用 */
    @ExcelProperty("状态")
    private String status;
}

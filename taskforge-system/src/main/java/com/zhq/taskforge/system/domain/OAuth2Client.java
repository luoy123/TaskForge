package com.zhq.taskforge.system.domain;

import java.io.Serial;
import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

@Data
@TableName("pmhub_oauth2_client")
public class OAuth2Client implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String clientName;

    private String clientId;

    private String clientSecret;

    private String img;

    /** 授权回调，authorize 时必须与请求 redirect_uri 精确相等 */
    private String redirectUri;
}

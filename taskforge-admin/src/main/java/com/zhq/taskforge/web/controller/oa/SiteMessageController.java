package com.zhq.taskforge.web.controller.oa;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.common.websocket.RealtimeMessagePush;
import com.zhq.taskforge.oa.domain.SiteMessage;
import com.zhq.taskforge.oa.service.ISiteMessageService;
import com.zhq.taskforge.oa.service.MessageSender;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "站内消息")
@RestController
@RequestMapping("/oa/message")
public class SiteMessageController {

    @Autowired
    private ISiteMessageService siteMessageService;

    @Autowired
    private MessageSender messageSender;

    @Autowired(required = false)
    private RealtimeMessagePush realtimeMessagePush;

    @GetMapping("/my")
    @Operation(summary = "我的消息（未读在前）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.OA_MESSAGE_LIST + "', '*:*:*')")
    public R<List<SiteMessage>> my() {
        return R.ok(siteMessageService.listMine());
    }

    /** body: ["id1","id2"] */
    @PutMapping("/read")
    @Operation(summary = "标已读")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.OA_MESSAGE_READ + "', '*:*:*')")
    public R<Void> read(@RequestBody List<String> ids) {
        siteMessageService.markRead(ids);
        return R.ok();
    }

    /**
     * WebSocket 当前连接数（不是 Redis 在线用户 / J2）。
     */
    @GetMapping("/onlineCount")
    @Operation(summary = "WebSocket 连接数（非 Redis 在线用户）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.OA_MESSAGE_LIST + "', '*:*:*')")
    public R<Integer> onlineCount() {
        int n = realtimeMessagePush == null ? 0 : realtimeMessagePush.onlineCount();
        return R.ok(n);
    }

    /**
     * 管理员给自己推一条（落库 + 实时），方便没业务数据时测 F18。
     * 注意：hasAnyAuthority('*:*:*') 对超管无效（权限集里未必有字面量 *:*:*），故用 isAdmin。
     */
    @PostMapping("/pushTest")
    @Operation(summary = "推送测试消息给自己")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.OA_MESSAGE_LIST + "', '*:*:*')")
    public R<Void> pushTest() {
        Long uid = SecurityUtils.getUserId();
        if (!SecurityUtils.isAdmin(uid)) {
            throw new ServiceException("仅管理员可推送测试消息");
        }
        messageSender.send(uid, "WebSocket 测试", "这是一条测试站内信", "ws_test", null);
        return R.ok();
    }
}

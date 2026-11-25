package com.zhq.taskforge.web.controller.oa;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.oa.domain.SiteMessage;
import com.zhq.taskforge.oa.service.ISiteMessageService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "站内消息")
@RestController
@RequestMapping("/oa/message")
public class SiteMessageController {

    @Autowired
    private ISiteMessageService siteMessageService;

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
}

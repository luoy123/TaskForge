package com.zhq.taskforge.web.controller.project;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.project.domain.vo.PublicFileLinkCreateVO;
import com.zhq.taskforge.project.domain.vo.PublicFileLinkVO;
import com.zhq.taskforge.project.service.IPublicFileLinkService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/public/link")
@Tag(name = "公共文件分享")
public class PublicFileLinkController {

    @Autowired
    private IPublicFileLinkService linkService;

    @PostMapping("/create")
    @Operation(summary = "创建分享链接")
    @Log(title = "公共文件分享", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_LINK_CREATE + "')")
    public R<PublicFileLinkVO> create(@RequestBody PublicFileLinkCreateVO body) {
        return R.ok(linkService.create(
                body == null ? null : body.getFileId(),
                body == null ? null : body.getExpireTime()));
    }

    @GetMapping("/list")
    @Operation(summary = "我的分享链接")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_LINK_LIST + "')")
    public R<List<PublicFileLinkVO>> list() {
        return R.ok(linkService.listMine());
    }

    @PostMapping("/disable")
    @Operation(summary = "停用分享链接")
    @Log(title = "公共文件分享", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_LINK_DISABLE + "')")
    public R<Void> disable(@RequestBody Map<String, String> body) {
        linkService.disable(body == null ? null : body.get("id"));
        return R.ok();
    }

    /** 匿名下载：SecurityConfig permitAll，勿加 @PreAuthorize */
    @GetMapping("/open")
    @Operation(summary = "凭 token 匿名下载")
    public void open(@RequestParam("token") String token, HttpServletResponse response) throws Exception {
        linkService.openByToken(token, response);
    }
}

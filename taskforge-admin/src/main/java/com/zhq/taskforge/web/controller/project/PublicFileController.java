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
import org.springframework.web.multipart.MultipartFile;

import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.project.domain.vo.PublicFileQueryVO;
import com.zhq.taskforge.project.domain.vo.PublicFileVO;
import com.zhq.taskforge.project.service.IPublicFileService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/public/file")
@Tag(name = "公共网盘")
public class PublicFileController {

    @Autowired
    private IPublicFileService publicFileService;

    @PostMapping("/list")
    @Operation(summary = "列出当前目录")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_LIST + "')")
    public R<List<PublicFileVO>> list(@RequestBody(required = false) PublicFileQueryVO query) {
        String parentId = query == null ? null : query.getParentId();
        return R.ok(publicFileService.list(parentId));
    }

    @PostMapping("/mkdir")
    @Operation(summary = "新建文件夹")
    @Log(title = "公共网盘", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_MKDIR + "')")
    public R<PublicFileVO> mkdir(@RequestBody Map<String, String> body) {
        return R.ok(publicFileService.mkdir(
                body == null ? null : body.get("parentId"),
                body == null ? null : body.get("folderName")));
    }

    @PostMapping("/upload")
    @Operation(summary = "上传文件")
    @Log(title = "公共网盘", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_UPLOAD + "')")
    public R<PublicFileVO> upload(@RequestParam("file") MultipartFile file,
            @RequestParam(value = "parentId", required = false) String parentId) throws Exception {
        return R.ok(publicFileService.upload(parentId, file));
    }

    @PostMapping("/rename")
    @Operation(summary = "重命名")
    @Log(title = "公共网盘", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_RENAME + "')")
    public R<Void> rename(@RequestBody Map<String, String> body) {
        publicFileService.rename(body.get("id"), body.get("fileName"));
        return R.ok();
    }

    @PostMapping("/delete")
    @Operation(summary = "删除")
    @Log(title = "公共网盘", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_REMOVE + "')")
    public R<Void> delete(@RequestBody Map<String, String> body) throws Exception {
        publicFileService.delete(body.get("id"));
        return R.ok();
    }

    @GetMapping("/download")
    @Operation(summary = "登录下载（仅本人或超管）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_DOWNLOAD + "')")
    public void download(@RequestParam("id") String id, HttpServletResponse response) throws Exception {
        publicFileService.download(id, response);
    }
}

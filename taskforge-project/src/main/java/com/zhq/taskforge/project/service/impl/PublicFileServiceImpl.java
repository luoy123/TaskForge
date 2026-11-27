package com.zhq.taskforge.project.service.impl;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.common.utils.file.FileUploadUtils;
import com.zhq.taskforge.project.domain.PublicFile;
import com.zhq.taskforge.project.domain.vo.PublicFileVO;
import com.zhq.taskforge.project.mapper.PublicFileMapper;
import com.zhq.taskforge.project.service.IPublicFileService;

import jakarta.servlet.http.HttpServletResponse;

@Service
public class PublicFileServiceImpl implements IPublicFileService {

    @Autowired
    private PublicFileMapper publicFileMapper;

    @Override
    public List<PublicFileVO> list(String parentId) {
        String user = SecurityUtils.getUsername();
        String pid = blankToNull(parentId);
        assertParentOwned(pid, user);

        LambdaQueryWrapper<PublicFile> qw = new LambdaQueryWrapper<PublicFile>()
                .eq(PublicFile::getCreateBy, user);
        if (pid == null) {
            qw.and(w -> w.isNull(PublicFile::getParentId).or().eq(PublicFile::getParentId, ""));
        } else {
            qw.eq(PublicFile::getParentId, pid);
        }
        qw.orderByDesc(PublicFile::getFileType).orderByDesc(PublicFile::getCreateTime);

        List<PublicFileVO> rows = new ArrayList<>();
        for (PublicFile f : publicFileMapper.selectList(qw)) {
            rows.add(toVo(f));
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PublicFileVO mkdir(String parentId, String folderName) {
        if (!StringUtils.hasText(folderName)) {
            throw new ServiceException("文件夹名不能为空");
        }
        String user = SecurityUtils.getUsername();
        String pid = blankToNull(parentId);
        assertParentOwned(pid, user);
        String name = folderName.trim();
        assertNameUnique(pid, user, name, null);

        LocalDateTime now = LocalDateTime.now();
        PublicFile row = new PublicFile();
        row.setParentId(pid);
        row.setFileType(PublicFile.TYPE_DIR);
        row.setFileName(name);
        row.setFileSize(0L);
        row.setExtension("dir");
        row.setFileUrl("-");
        row.setPathName("-");
        row.setCreateBy(user);
        row.setCreateTime(now);
        row.setUpdateBy(user);
        row.setUpdateTime(now);
        row.setDeleted(0);
        publicFileMapper.insert(row);
        return toVo(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PublicFileVO upload(String parentId, MultipartFile file) throws Exception {
        String user = SecurityUtils.getUsername();
        String pid = blankToNull(parentId);
        assertParentOwned(pid, user);
        if (file == null || file.isEmpty() || !StringUtils.hasText(file.getOriginalFilename())) {
            throw new ServiceException("文件为空");
        }
        String original = file.getOriginalFilename();
        assertNameUnique(pid, user, original, null);

        String absPath = FileUploadUtils.uploadPublicFile(file);
        String ext = FileUploadUtils.getExtension(file);
        LocalDateTime now = LocalDateTime.now();

        PublicFile row = new PublicFile();
        row.setParentId(pid);
        row.setFileType(PublicFile.TYPE_FILE);
        row.setFileName(original);
        row.setFileSize(file.getSize());
        row.setExtension(ext);
        row.setPathName(absPath);
        row.setFileUrl("-");
        row.setCreateBy(user);
        row.setCreateTime(now);
        row.setUpdateBy(user);
        row.setUpdateTime(now);
        row.setDeleted(0);
        publicFileMapper.insert(row);

        row.setFileUrl("/public/file/download?id=" + row.getId());
        publicFileMapper.updateById(row);
        return toVo(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rename(String id, String newName) {
        if (!StringUtils.hasText(newName)) {
            throw new ServiceException("名称不能为空");
        }
        PublicFile row = requireOwned(id);
        String name = newName.trim();
        assertNameUnique(blankToNull(row.getParentId()), row.getCreateBy(), name, id);
        row.setFileName(name);
        row.setUpdateBy(SecurityUtils.getUsername());
        row.setUpdateTime(LocalDateTime.now());
        publicFileMapper.updateById(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String id) throws Exception {
        PublicFile row = requireOwned(id);
        if (PublicFile.TYPE_DIR == row.getFileType()) {
            Long children = publicFileMapper.selectCount(new LambdaQueryWrapper<PublicFile>()
                    .eq(PublicFile::getParentId, id));
            if (children != null && children > 0) {
                throw new ServiceException("文件夹非空，无法删除");
            }
            publicFileMapper.deleteById(id);
            return;
        }
        publicFileMapper.deleteById(id);
        if (StringUtils.hasText(row.getPathName()) && !"-".equals(row.getPathName())) {
            Files.deleteIfExists(java.nio.file.Path.of(row.getPathName()));
        }
    }

    @Override
    public void download(String id, HttpServletResponse response) throws Exception {
        PublicFile row = publicFileMapper.selectById(id);
        if (row == null || PublicFile.TYPE_DIR == row.getFileType()) {
            throw new ServiceException("文件不存在");
        }
        Long uid = SecurityUtils.getUserId();
        if (!SecurityUtils.isAdmin(uid) && !SecurityUtils.getUsername().equals(row.getCreateBy())) {
            throw new ServiceException("无权下载他人文件");
        }
        File disk = new File(row.getPathName());
        if (!disk.exists()) {
            throw new ServiceException("磁盘文件不存在");
        }
        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition",
                "attachment; filename=" + URLEncoder.encode(row.getFileName(), StandardCharsets.UTF_8));
        Files.copy(disk.toPath(), response.getOutputStream());
    }

    private void assertParentOwned(String parentId, String username) {
        if (!StringUtils.hasText(parentId)) {
            return;
        }
        PublicFile parent = publicFileMapper.selectById(parentId);
        if (parent == null || PublicFile.TYPE_DIR != parent.getFileType()) {
            throw new ServiceException("父文件夹不存在");
        }
        if (!SecurityUtils.isAdmin(SecurityUtils.getUserId()) && !username.equals(parent.getCreateBy())) {
            throw new ServiceException("无权使用他人文件夹");
        }
    }

    private PublicFile requireOwned(String id) {
        if (!StringUtils.hasText(id)) {
            throw new ServiceException("id 不能为空");
        }
        PublicFile row = publicFileMapper.selectById(id);
        if (row == null) {
            throw new ServiceException("记录不存在");
        }
        if (!SecurityUtils.isAdmin(SecurityUtils.getUserId())
                && !SecurityUtils.getUsername().equals(row.getCreateBy())) {
            throw new ServiceException("无权操作他人文件");
        }
        return row;
    }

    private void assertNameUnique(String parentId, String username, String name, String excludeId) {
        LambdaQueryWrapper<PublicFile> qw = new LambdaQueryWrapper<PublicFile>()
                .eq(PublicFile::getCreateBy, username)
                .eq(PublicFile::getFileName, name);
        if (parentId == null) {
            qw.and(w -> w.isNull(PublicFile::getParentId).or().eq(PublicFile::getParentId, ""));
        } else {
            qw.eq(PublicFile::getParentId, parentId);
        }
        if (StringUtils.hasText(excludeId)) {
            qw.ne(PublicFile::getId, excludeId);
        }
        if (publicFileMapper.selectCount(qw) > 0) {
            throw new ServiceException("同目录下已存在同名条目");
        }
    }

    /** 空串 / "0" / "null" / "undefined" 均视为根目录 */
    private static String blankToNull(String parentId) {
        if (!StringUtils.hasText(parentId)) {
            return null;
        }
        String p = parentId.trim();
        if ("0".equals(p) || "null".equalsIgnoreCase(p) || "undefined".equalsIgnoreCase(p)) {
            return null;
        }
        return p;
    }

    private static PublicFileVO toVo(PublicFile f) {
        PublicFileVO vo = new PublicFileVO();
        vo.setId(f.getId());
        vo.setParentId(f.getParentId());
        vo.setFileType(f.getFileType());
        vo.setFileName(f.getFileName());
        vo.setFileSize(f.getFileSize());
        vo.setExtension(f.getExtension());
        vo.setCreateTime(f.getCreateTime());
        return vo;
    }
}

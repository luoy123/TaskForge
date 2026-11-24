package com.zhq.taskforge.project.service.impl;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.project.domain.PublicFile;
import com.zhq.taskforge.project.domain.PublicFileLink;
import com.zhq.taskforge.project.domain.vo.PublicFileLinkVO;
import com.zhq.taskforge.project.mapper.PublicFileLinkMapper;
import com.zhq.taskforge.project.mapper.PublicFileMapper;
import com.zhq.taskforge.project.service.IPublicFileCacheService;
import com.zhq.taskforge.project.service.IPublicFileLinkService;

import jakarta.servlet.http.HttpServletResponse;

@Service
public class PublicFileLinkServiceImpl implements IPublicFileLinkService {

    @Autowired
    private PublicFileLinkMapper linkMapper;

    @Autowired
    private PublicFileMapper fileMapper;

    @Autowired
    private IPublicFileCacheService cacheService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PublicFileLinkVO create(String fileId, LocalDateTime expireTime) {
        if (!StringUtils.hasText(fileId)) {
            throw new ServiceException("文件ID不能为空");
        }
        PublicFile file = fileMapper.selectById(fileId);
        if (file == null || PublicFile.TYPE_DIR == file.getFileType()) {
            throw new ServiceException("只能分享文件");
        }
        if (!SecurityUtils.isAdmin(SecurityUtils.getUserId())
                && !SecurityUtils.getUsername().equals(file.getCreateBy())) {
            throw new ServiceException("只能分享自己的文件");
        }
        LocalDateTime expire = expireTime == null ? LocalDateTime.now().plusDays(7) : expireTime;
        if (!expire.isAfter(LocalDateTime.now())) {
            throw new ServiceException("过期时间必须晚于当前时间");
        }

        LocalDateTime now = LocalDateTime.now();
        String user = SecurityUtils.getUsername();
        PublicFileLink link = new PublicFileLink();
        link.setFileId(fileId);
        link.setObjectId(fileId);
        link.setObjectType(PublicFileLink.OBJECT_TYPE_SHARE);
        link.setToken(UUID.randomUUID().toString().replace("-", ""));
        link.setExpireTime(expire);
        link.setStatus(PublicFileLink.STATUS_OK);
        link.setCreateBy(user);
        link.setCreateTime(now);
        link.setUpdateBy(user);
        link.setUpdateTime(now);
        link.setDeleted(0);
        linkMapper.insert(link);
        return toVo(link, file.getFileName());
    }

    @Override
    public List<PublicFileLinkVO> listMine() {
        String user = SecurityUtils.getUsername();
        List<PublicFileLink> links = linkMapper.selectList(new LambdaQueryWrapper<PublicFileLink>()
                .eq(PublicFileLink::getCreateBy, user)
                .eq(PublicFileLink::getObjectType, PublicFileLink.OBJECT_TYPE_SHARE)
                .orderByDesc(PublicFileLink::getCreateTime));
        List<PublicFileLinkVO> rows = new ArrayList<>();
        for (PublicFileLink link : links) {
            String fileName = null;
            PublicFile file = fileMapper.selectById(link.getFileId());
            if (file != null) {
                fileName = file.getFileName();
            }
            rows.add(toVo(link, fileName));
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disable(String id) {
        if (!StringUtils.hasText(id)) {
            throw new ServiceException("链接ID不能为空");
        }
        PublicFileLink link = linkMapper.selectById(id);
        if (link == null) {
            throw new ServiceException("链接不存在");
        }
        if (!SecurityUtils.isAdmin(SecurityUtils.getUserId())
                && !SecurityUtils.getUsername().equals(link.getCreateBy())) {
            throw new ServiceException("无权停用");
        }
        link.setStatus(PublicFileLink.STATUS_DISABLED);
        link.setUpdateBy(SecurityUtils.getUsername());
        link.setUpdateTime(LocalDateTime.now());
        linkMapper.updateById(link);
    }

    @Override
    public void openByToken(String token, HttpServletResponse response) throws Exception {
        if (!StringUtils.hasText(token)) {
            throw new ServiceException("链接无效");
        }
        PublicFileLink link = linkMapper.selectOne(new LambdaQueryWrapper<PublicFileLink>()
                .eq(PublicFileLink::getToken, token)
                .eq(PublicFileLink::getObjectType, PublicFileLink.OBJECT_TYPE_SHARE)
                .last("limit 1"));
        if (link == null) {
            throw new ServiceException("链接不存在");
        }
        if (PublicFileLink.STATUS_DISABLED == link.getStatus()) {
            throw new ServiceException("链接已停用");
        }
        if (link.getExpireTime() != null && link.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new ServiceException("链接已过期");
        }
        PublicFile file = fileMapper.selectById(link.getFileId());
        if (file == null || PublicFile.TYPE_DIR == file.getFileType()) {
            throw new ServiceException("文件已删除");
        }
        File disk = new File(file.getPathName());
        if (!disk.exists()) {
            throw new ServiceException("文件已删除");
        }

        try {
            cacheService.hit(file.getId(), file);
        } catch (Exception ignore) {
            // 计数失败不影响下载
        }

        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition",
                "attachment; filename=" + URLEncoder.encode(file.getFileName(), StandardCharsets.UTF_8));
        Files.copy(disk.toPath(), response.getOutputStream());
    }

    private static PublicFileLinkVO toVo(PublicFileLink link, String fileName) {
        PublicFileLinkVO vo = new PublicFileLinkVO();
        vo.setId(link.getId());
        vo.setFileId(link.getFileId());
        vo.setFileName(fileName);
        vo.setToken(link.getToken());
        vo.setExpireTime(link.getExpireTime());
        vo.setStatus(link.getStatus());
        vo.setCreateTime(link.getCreateTime());
        return vo;
    }
}

package com.zhq.taskforge.project.service.impl;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.project.domain.PublicFile;
import com.zhq.taskforge.project.domain.PublicFileCache;
import com.zhq.taskforge.project.mapper.PublicFileCacheMapper;
import com.zhq.taskforge.project.service.IPublicFileCacheService;

@Service
public class PublicFileCacheServiceImpl implements IPublicFileCacheService {

    @Autowired
    private PublicFileCacheMapper cacheMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void hit(String fileId, PublicFile fileMeta) {
        if (fileId == null || fileMeta == null) {
            return;
        }
        int updated = cacheMapper.incrementHit(fileId);
        if (updated > 0) {
            return;
        }
        PublicFileCache exists = cacheMapper.selectOne(new LambdaQueryWrapper<PublicFileCache>()
                .eq(PublicFileCache::getFileId, fileId)
                .last("limit 1"));
        if (exists != null) {
            cacheMapper.incrementHit(fileId);
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        PublicFileCache row = new PublicFileCache();
        row.setFileId(fileId);
        row.setHitCount(1L);
        row.setFileName(fileMeta.getFileName());
        row.setFileSize(fileMeta.getFileSize() == null ? 0L : fileMeta.getFileSize());
        row.setExtension(fileMeta.getExtension());
        row.setFileUrl(fileMeta.getFileUrl());
        row.setPathName(fileMeta.getPathName());
        row.setCreateBy("system");
        row.setCreateTime(now);
        row.setUpdateBy("system");
        row.setUpdateTime(now);
        row.setDeleted(0);
        cacheMapper.insert(row);
    }
}

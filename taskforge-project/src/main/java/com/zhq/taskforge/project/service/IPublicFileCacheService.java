package com.zhq.taskforge.project.service;

import com.zhq.taskforge.project.domain.PublicFile;

public interface IPublicFileCacheService {

    void hit(String fileId, PublicFile fileMeta);
}

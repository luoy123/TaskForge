package com.zhq.taskforge.project.service;

import java.time.LocalDateTime;
import java.util.List;

import com.zhq.taskforge.project.domain.vo.PublicFileLinkVO;

import jakarta.servlet.http.HttpServletResponse;

public interface IPublicFileLinkService {

    PublicFileLinkVO create(String fileId, LocalDateTime expireTime);

    List<PublicFileLinkVO> listMine();

    void disable(String id);

    void openByToken(String token, HttpServletResponse response) throws Exception;
}

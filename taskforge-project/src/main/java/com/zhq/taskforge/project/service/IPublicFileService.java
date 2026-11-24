package com.zhq.taskforge.project.service;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import com.zhq.taskforge.project.domain.vo.PublicFileVO;

import jakarta.servlet.http.HttpServletResponse;

public interface IPublicFileService {

    List<PublicFileVO> list(String parentId);

    PublicFileVO mkdir(String parentId, String folderName);

    PublicFileVO upload(String parentId, MultipartFile file) throws Exception;

    void rename(String id, String newName);

    void delete(String id) throws Exception;

    void download(String id, HttpServletResponse response) throws Exception;
}

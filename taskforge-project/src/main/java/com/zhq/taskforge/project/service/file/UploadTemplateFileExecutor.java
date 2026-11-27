package com.zhq.taskforge.project.service.file;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.enums.ProjectStatusEnum;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.common.utils.file.FileUploadUtils;
import com.zhq.taskforge.project.domain.ProjectFile;
import com.zhq.taskforge.project.domain.ProjectTask;
import com.zhq.taskforge.project.domain.vo.file.FileVO;
import com.zhq.taskforge.project.mapper.ProjectFileMapper;
import com.zhq.taskforge.project.mapper.ProjectTaskMapper;

/**
 * 模板上传。Bean 名必须与 UploadTypeEnum.TEMPLATE 一致。
 * <p>
 * 任务模板附件上传执行器（入参 id 为任务 ID，type 列存 template）。
 */
@Service("uploadTemplateFileExecutor")
public class UploadTemplateFileExecutor extends UploadAbstractExecutor {

    @Autowired
    private ProjectTaskMapper projectTaskMapper;

    @Autowired
    private ProjectFileMapper projectFileMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileVO upload(MultipartFile file, String id) throws Exception {
        ProjectTask task = projectTaskMapper.selectById(id);
        if (task == null || Integer.valueOf(1).equals(task.getDeleted())) {
            throw new ServiceException("任务不存在");
        }

        String pathName = FileUploadUtils.uploadTemplateFile(file);
        String templateType = ProjectStatusEnum.TEMPLATE.getStatusName();
        LocalDateTime now = LocalDateTime.now();

        List<ProjectFile> olds = projectFileMapper.selectList(new LambdaQueryWrapper<ProjectFile>()
                .eq(ProjectFile::getPtId, id)
                .eq(ProjectFile::getType, templateType)
                .eq(ProjectFile::getDeleted, 0));
        for (ProjectFile old : olds) {
            projectFileMapper.softDelete(old.getId(), now, SecurityUtils.getUsername(), now);
            if (old.getPathName() != null) {
                File disk = new File(old.getPathName());
                if (disk.exists()) {
                    // noinspection ResultOfMethodCallIgnored
                    disk.delete();
                }
            }
        }

        ProjectFile pf = new ProjectFile();
        pf.setType(templateType);
        pf.setPtId(id);
        pf.setProjectId(task.getProjectId());
        pf.setFileName(file.getOriginalFilename());
        pf.setExtension(FileUploadUtils.getExtension(file));
        pf.setFileSize(new BigDecimal(file.getSize()).divide(new BigDecimal("1024"), 2, RoundingMode.HALF_UP));
        pf.setPathName(pathName);
        pf.setFileUrl(pathName);
        pf.setUserId(SecurityUtils.getUserId());
        pf.setCreatedBy(SecurityUtils.getUsername());
        pf.setCreatedTime(now);
        pf.setUpdatedBy(SecurityUtils.getUsername());
        pf.setUpdatedTime(now);
        pf.setDeleted(0);
        projectFileMapper.insert(pf);

        FileVO vo = new FileVO();
        vo.setFileId(pf.getId());
        vo.setFileName(pf.getFileName());
        vo.setFileUrl(pathName);
        return vo;
    }
}
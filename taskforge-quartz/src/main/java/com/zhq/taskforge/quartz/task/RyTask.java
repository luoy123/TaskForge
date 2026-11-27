package com.zhq.taskforge.quartz.task;

import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * 定时任务示例 Bean（对齐若依 ryTask.ryNoParams 写法，供「定时任务」页联调）。
 */
@Component("ryTask")
@Slf4j
public class RyTask {

    public void ryNoParams() {
        log.info("执行无参方法 ryTask.ryNoParams()");
    }

    public void ryParams(String params) {
        log.info("执行有参方法 ryTask.ryParams('{}')", params);
    }
}

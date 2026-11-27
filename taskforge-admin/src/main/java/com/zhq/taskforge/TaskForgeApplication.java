package com.zhq.taskforge;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan({
        "com.zhq.taskforge.system.mapper",
        "com.zhq.taskforge.project.mapper",
        "com.zhq.taskforge.workflow.mapper",
        "com.zhq.taskforge.quartz.mapper",
        "com.zhq.taskforge.generator.mapper",
        "com.zhq.taskforge.materials.mapper",
        "com.zhq.taskforge.oa.mapper"
})
public class TaskForgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(TaskForgeApplication.class, args);
    }

}

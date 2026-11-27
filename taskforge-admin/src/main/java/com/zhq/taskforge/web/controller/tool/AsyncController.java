package com.zhq.taskforge.web.controller.tool;

import java.util.concurrent.Executor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.oa.config.RocketMqProperties;
import com.zhq.taskforge.oa.domain.MessageOutbox;
import com.zhq.taskforge.oa.mq.OutboxDispatcher;
import com.zhq.taskforge.oa.service.IMessageOutboxService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;

/**
 * 异步消息 Outbox 运维管理（Sprint W / F19）
 */
@Tag(name = "异步消息 Outbox")
@RestController
@RequestMapping("/tool/async")
@Slf4j
public class AsyncController {

    @Autowired
    private IMessageOutboxService outboxService;

    @Autowired
    private RocketMqProperties mqProperties;

    @Autowired(required = false)
    private OutboxDispatcher outboxDispatcher;

    @Autowired(required = false)
    @Qualifier("outboxExecutor")
    private Executor outboxExecutor;

    @GetMapping("/list")
    @Operation(summary = "Outbox 分页列表（支持按 status 筛选）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.TOOL_ASYNC_LIST + "', '*:*:*')")
    public R<Page<MessageOutbox>> list(
            @RequestParam(defaultValue = "1") Long pageNum,
            @RequestParam(defaultValue = "10") Long pageSize,
            @RequestParam(required = false) Integer status) {
        return R.ok(outboxService.page(pageNum, pageSize, status));
    }

    /**
     * 仅允许 FAILED 重置为 PENDING，并立即异步触发一次 trySend（兜底 Job 仍生效）。
     */
    @PutMapping("/retry/{id}")
    @Operation(summary = "失败重放：重置为 PENDING 并异步触发投递")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.TOOL_ASYNC_RETRY + "', '*:*:*')")
    public R<Void> retry(@PathVariable String id) {
        outboxService.resetToPending(id);
        triggerAsyncSend(id);
        return R.ok();
    }

    private void triggerAsyncSend(String outboxId) {
        if (outboxDispatcher == null || !mqProperties.isEnabled()) {
            return;
        }
        Runnable task = () -> {
            try {
                outboxDispatcher.trySend(outboxId);
            } catch (Exception e) {
                log.warn("手工重放异步 trySend 失败，交由兜底 Job id={}: {}", outboxId, e.toString());
            }
        };
        if (outboxExecutor != null) {
            outboxExecutor.execute(task);
        } else {
            new Thread(task, "outbox-retry").start();
        }
    }
}

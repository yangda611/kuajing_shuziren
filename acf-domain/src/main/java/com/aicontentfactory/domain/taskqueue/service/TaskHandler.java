package com.aicontentfactory.domain.taskqueue.service;

import com.aicontentfactory.domain.taskqueue.model.TaskJob;

/**
 * 任务处理器领域接口。
 * 每种 taskType 对应一个 TaskHandler 实现。
 * Worker 通过 supports() 匹配后调用 execute()。
 */
public interface TaskHandler {

    /**
     * 是否支持处理该任务类型。
     */
    boolean supports(String taskType);

    /**
     * 执行任务，返回结果 JSON（成功）或抛出异常（失败）。
     * Worker 在调用此方法之前已将 DB 状态变更为 RUNNING。
     */
    String execute(TaskJob job);
}

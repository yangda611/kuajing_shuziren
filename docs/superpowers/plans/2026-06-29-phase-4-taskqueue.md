# Phase 4: Self-Built Task Queue

**Goal:** TaskJob entity + TaskQueueService + TaskWorker + DelayScheduler + task trace API

Create:
1. Domain: TaskJob (bizId, taskType, traceId, payloadJson, status, priority, retryCount, version)
2. Domain: TaskQueueService interface (enqueue, markSuccess, markFailed)
3. Domain: TaskHandler interface (supports, execute)
4. Infrastructure: TaskJobDO, TaskLogDO, Mappers, TaskQueueServiceImpl (Redis List LPUSH + TransactionSynchronizationManager for post-commit)
5. Infrastructure: TaskWorker (BRPOP consumer loop)
6. Infrastructure: DelayScheduler (@Scheduled scan ZSet -> LPUSH)
7. Infrastructure: TaskSweeperJob (@Scheduled scan stale PENDING/RUNNING -> re-enqueue)
8. Controller: GET /api/task/trace/{traceId} → list all tasks in pipeline
9. Tests: mock task flow PENDING→RUNNING→SUCCESS

Tables t_task_job and t_task_log already exist from Phase 0 DDL.

Redis keys: task:queue:{taskType}, task:delay:{taskType}, task:processing:{taskType}

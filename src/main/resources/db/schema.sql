-- 主项目的表结构。程序启动时自动执行，表已经存在就跳过

-- 任务：一个任务一行，status 记录走到哪一步了
CREATE TABLE IF NOT EXISTS agent_task (
    id         VARCHAR(32)  NOT NULL PRIMARY KEY,
    status     VARCHAR(20)  NOT NULL,
    created_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);

-- 对话：一句话一行，seq 是这个任务的第几句，靠它保证顺序
CREATE TABLE IF NOT EXISTS agent_message (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    task_id    VARCHAR(32)  NOT NULL,
    seq        INT          NOT NULL,
    role       VARCHAR(20)  NOT NULL,
    content    TEXT         NOT NULL,
    created_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    UNIQUE KEY uk_task_seq (task_id, seq)
);

-- 审批单：status 有三种，待审批 / 已批准 / 已拒绝
CREATE TABLE IF NOT EXISTS agent_approval (
    id         VARCHAR(32)  NOT NULL PRIMARY KEY,
    task_id    VARCHAR(32)  NOT NULL,
    vm_name    VARCHAR(64)  NOT NULL,
    reason     VARCHAR(500) NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    created_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    KEY idx_task (task_id)
);

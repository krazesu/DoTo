CREATE TABLE comments(
    id                  BIGSERIAL PRIMARY KEY,
    task_id             BIGINT  NOT NULL    REFERENCES tasks(id) ON DELETE CASCADE,
    author_id           BIGINT  NOT NULL    REFERENCES users(id),
    body                VARCHAR(2000)   NOT NULL,
    created_at          TIMESTAMPTZ     NOT NULL  DEFAULT now(),
    updated_at          TIMESTAMPTZ     NOT NULL  DEFAULT now()
);

CREATE INDEX idx_comments_task_created ON comments(task_id, created_at);

CREATE TABLE attachments(
    id                  BIGSERIAL PRIMARY KEY,
    task_id             BIGINT  NOT NULL    REFERENCES tasks(id) ON DELETE CASCADE,
    uploader_id         BIGINT  NOT NULL    REFERENCES users(id),
    file_name           VARCHAR(255)    NOT NULL,
    content_type        VARCHAR(100)    NOT NULL,
    size_bytes          BIGINT          NOT NULL,
    storage_key         VARCHAR(100)    NOT NULL UNIQUE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT now()
);

CREATE TABLE notifications (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT  NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    workspace_id        BIGINT  NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
    task_id             BIGINT  REFERENCES tasks(id) ON DELETE CASCADE,
    actor_id            BIGINT  REFERENCES users(id) ON DELETE SET NULL,
    type                VARCHAR(30) NOT NULL,
    message             VARCHAR(300) NOT NULL,
    is_read             BOOLEAN     NOT NULL DEFAULT FALSE,
    dedupe_key          VARCHAR(100),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_notifications_user ON notifications(user_id, is_read, created_at DESC);

CREATE UNIQUE INDEX uq_notifications_dedupe ON notifications(user_id, dedupe_key)
    WHERE dedupe_key IS NOT NULL;

-- 이미 테이블이 있는 DB에서는 아무것도 바꾸지 않는다.
CREATE TABLE IF NOT EXISTS pcs (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    group_no   INT          NOT NULL,
    pc_no      INT          NOT NULL,
    name       VARCHAR(255) NOT NULL,
    status     VARCHAR(255) NOT NULL,
    updated_at DATETIME(6)
);

CREATE TABLE IF NOT EXISTS pc_logs (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    pc_id      BIGINT       NOT NULL,
    event_type VARCHAR(255) NOT NULL,
    value      VARCHAR(255) NOT NULL,
    created_at DATETIME(6)
);

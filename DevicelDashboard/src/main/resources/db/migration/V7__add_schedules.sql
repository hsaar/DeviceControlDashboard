-- 자동 예약: auto_mode를 켠 PC에만 적용한다.
ALTER TABLE pcs ADD COLUMN auto_mode BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE schedules (
    id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    group_no    INT,                   -- 비어 있으면 모든 채널
    days        VARCHAR(7)  NOT NULL,  -- 1(월)~7(일). 평일이면 12345
    run_time    VARCHAR(5)  NOT NULL,  -- 09:00
    cmd         VARCHAR(10) NOT NULL,  -- ON, OFF
    enabled     BOOLEAN     NOT NULL,
    last_run_at DATETIME(6),
    last_result VARCHAR(255)
);

-- Mosquitto와 ESP32 보드가 연결되거나 끊긴 이력
CREATE TABLE connection_logs (
    id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    group_no      INT         NOT NULL,  -- 보드 번호. 0이면 Mosquitto
    online        BOOLEAN     NOT NULL,
    checked_later BOOLEAN     NOT NULL,  -- true: 실제로 바뀐 때가 아니라 서버가 나중에 확인한 시각
    created_at    DATETIME(6) NOT NULL
);
CREATE INDEX idx_connection_logs_group ON connection_logs (group_no, id);

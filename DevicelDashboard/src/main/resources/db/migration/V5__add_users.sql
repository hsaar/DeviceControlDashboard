-- 로그인 계정. 비밀번호는 원래 값을 알 수 없는 해시로만 저장한다.
CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(30)  NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL
);

-- 명령한 사람. 상태 기록과 로그인 기능 이전의 명령은 비어 있다.
ALTER TABLE pc_logs ADD COLUMN username VARCHAR(30);

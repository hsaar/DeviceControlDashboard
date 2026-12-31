-- 계정 변경 기록. 계정을 지워도 남도록 아이디를 글자로 저장한다. 비밀번호는 저장하지 않는다.
CREATE TABLE account_logs (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    actor      VARCHAR(30) NOT NULL,
    target     VARCHAR(30) NOT NULL,
    action     VARCHAR(20) NOT NULL,
    role       VARCHAR(20),
    created_at DATETIME(6) NOT NULL
);

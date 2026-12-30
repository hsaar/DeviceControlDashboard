-- 설정 화면: 쓰지 않는 PC 숨김, 채널 이름
ALTER TABLE pcs ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE;

-- 이름을 정한 채널만 들어 있다. 없으면 화면에 CH1처럼 번호만 나온다.
CREATE TABLE channels (
    group_no INT          NOT NULL PRIMARY KEY,
    name     VARCHAR(255) NOT NULL
);

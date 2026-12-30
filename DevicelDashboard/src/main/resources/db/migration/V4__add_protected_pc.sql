-- 보호 PC: 여러 대를 한 번에 끄는 명령에서 제외한다.
ALTER TABLE pcs ADD COLUMN is_protected BOOLEAN NOT NULL DEFAULT FALSE;

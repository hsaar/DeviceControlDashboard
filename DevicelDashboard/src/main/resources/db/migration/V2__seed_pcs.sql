-- pcs가 비어 있을 때만 PC 20대(그룹 5개 x 4대)를 등록한다.
INSERT INTO pcs (group_no, pc_no, name, status)
SELECT seed.group_no, seed.pc_no, CONCAT('PC ', seed.group_no, '-', seed.pc_no), 'UNKNOWN'
FROM (SELECT g.n AS group_no, p.n AS pc_no
      FROM (SELECT 1 AS n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5) g
      CROSS JOIN (SELECT 1 AS n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4) p) seed
WHERE NOT EXISTS (SELECT 1 FROM pcs)
ORDER BY seed.group_no, seed.pc_no;

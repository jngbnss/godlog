-- 시작용 목표와 예시 잡무. 수치는 앱에서 언제든 바꿀 수 있다.
INSERT INTO goal (area, tier, title, metric_type, weekly_target, sort_order) VALUES
  ('HEALTH',    'PRIMARY',     '유산소',          'MINUTES', 150, 10),
  ('HEALTH',    'PRIMARY',     '웨이트',          'COUNT',     4, 20),
  ('HEALTH',    'PRIMARY',     '식단 기록',       'DAYS',      5, 30),
  ('PORTFOLIO', 'PRIMARY',     '포트폴리오 작업', 'MINUTES', 600, 40),
  ('ALGORITHM', 'PRIMARY',     '백준 풀이',       'COUNT',    10, 50),
  ('CS',        'PRIMARY',     'CS 학습',         'MINUTES', 300, 60),
  ('JOB',       'PRIMARY',     '취업 준비',       'MINUTES', 180, 70),
  ('ENGLISH',   'RECOMMENDED', '영어 콘텐츠',     'DAYS',      5, 80),
  ('ECONOMY',   'RECOMMENDED', '경제 공부',       'COUNT',     2, 90),
  ('GROOMING',  'RECOMMENDED', '피부·그루밍',     'DAYS',      5, 100),
  ('LIFE',      'RECOMMENDED', '휴식·취미',       'DAYS',      2, 110);

INSERT INTO task (title, kind) VALUES
  ('채용 사이트 프로필 정비', 'CHORE'),
  ('이력서용 증명사진 확인',  'CHORE'),
  ('공과금 정산 확인',        'CHORE');

-- 추천 마법사 1/5 주제(장르) + 2/5 키워드 칩 처음 목록 (7.1, AI-04 ②③, ADM-06 ①②)
-- [제안] 11/2 마법사 테스트 v3(week4/wizard_1102/wizard_test_v3_1102.py)의 CHIPS 12개 주제를 그대로 씀
--   (AI가 실제로 이 이름들로 추천해 본 목록이라서). 어색한 칩 2개만 뺌: 역사·여행의 '우주', 경제·경영의 '에너지'
--   글자를 바꾸고 싶으면 승은과 정한 뒤 이 파일만 고치고 다시 넣으면 돼요 (관리자 화면 ADM-06은 12월)
-- 칩 글자는 AI 프롬프트에 그대로 들어가요 → 30자 이하 (genre_keyword.keyword VARCHAR(30))
-- 같은 칩 글자가 두 주제에 있어도 돼요(UQ가 genre_id + keyword). 화면은 같은 글자를 한 번만 보여 줌(승은 7.6)
-- 넣는 법: 01~05와 같음 (docker cp 로 넣고 source). 다시 넣을 때는 아래 DELETE 두 줄이 먼저 지움
SET NAMES utf8mb4;
SET time_zone = '+09:00';

DELETE FROM genre_keyword;
DELETE FROM genre;

INSERT INTO genre (id, name, sort_order, updated_at, updated_by) VALUES
(1, '소설', 1, NOW(), NULL),
(2, '시·에세이', 2, NOW(), NULL),
(3, '인문·심리', 3, NOW(), NULL),
(4, '종교', 4, NOW(), NULL),
(5, '사회·정치', 5, NOW(), NULL),
(6, '경제·경영', 6, NOW(), NULL),
(7, '교육·육아', 7, NOW(), NULL),
(8, '과학', 8, NOW(), NULL),
(9, 'IT·컴퓨터', 9, NOW(), NULL),
(10, '건강·요리·생활', 10, NOW(), NULL),
(11, '예술·취미', 11, NOW(), NULL),
(12, '역사·여행', 12, NOW(), NULL);

INSERT INTO genre_keyword (genre_id, keyword, sort_order, updated_at, updated_by) VALUES
(1, '판타지', 1, NOW(), NULL), (1, 'SF', 2, NOW(), NULL), (1, '추리·미스터리', 3, NOW(), NULL),
(1, '성장', 4, NOW(), NULL), (1, '로맨스', 5, NOW(), NULL), (1, '역사소설', 6, NOW(), NULL),
(1, '따뜻한', 7, NOW(), NULL), (1, '우주', 8, NOW(), NULL),
(2, '일상', 1, NOW(), NULL), (2, '위로', 2, NOW(), NULL), (2, '여행', 3, NOW(), NULL),
(2, '자연', 4, NOW(), NULL), (2, '사랑', 5, NOW(), NULL),
(3, '마음', 1, NOW(), NULL), (3, '관계', 2, NOW(), NULL), (3, '철학', 3, NOW(), NULL),
(3, '행복', 4, NOW(), NULL), (3, '자존감', 5, NOW(), NULL),
(4, '마음', 1, NOW(), NULL), (4, '명상', 2, NOW(), NULL), (4, '불교', 3, NOW(), NULL),
(4, '기독교', 4, NOW(), NULL),
(5, '기후', 1, NOW(), NULL), (5, '환경', 2, NOW(), NULL), (5, '불평등', 3, NOW(), NULL),
(5, '미래', 4, NOW(), NULL), (5, '도시', 5, NOW(), NULL),
(6, '투자', 1, NOW(), NULL), (6, '습관', 2, NOW(), NULL), (6, '재테크', 3, NOW(), NULL),
(6, '창업', 4, NOW(), NULL),
(7, '육아', 1, NOW(), NULL), (7, '공부법', 2, NOW(), NULL), (7, '독서교육', 3, NOW(), NULL),
(8, '우주', 1, NOW(), NULL), (8, '공룡', 2, NOW(), NULL), (8, '기후', 3, NOW(), NULL),
(8, '뇌과학', 4, NOW(), NULL), (8, '생명', 5, NOW(), NULL),
(9, '파이썬', 1, NOW(), NULL), (9, '인공지능', 2, NOW(), NULL), (9, '데이터', 3, NOW(), NULL),
(9, '웹 개발', 4, NOW(), NULL),
(10, '요리', 1, NOW(), NULL), (10, '운동', 2, NOW(), NULL), (10, '정리', 3, NOW(), NULL),
(10, '식물', 4, NOW(), NULL),
(11, '미술', 1, NOW(), NULL), (11, '음악', 2, NOW(), NULL), (11, '사진', 3, NOW(), NULL),
(11, '그림', 4, NOW(), NULL),
(12, '조선', 1, NOW(), NULL), (12, '세계사', 2, NOW(), NULL), (12, '한국사', 3, NOW(), NULL),
(12, '여행', 4, NOW(), NULL);
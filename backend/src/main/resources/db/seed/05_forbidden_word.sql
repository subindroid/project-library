-- 금칙어 처음 목록 (5.5, ADM-06). 닉네임·리뷰에 이 글자가 "들어 있으면" 막음 (공백 빼고, 영어는 소문자로 비교)
-- 11/13 결정: 공개 목록(공공데이터·GitHub)을 통째로 쓰지 않고 팀이 직접 고른 "명백한 욕설·비하 표현"만 [제안]
--   - 정상 단어 안에 들어가는 것은 뺌: 시발(시발점), 등신(등신대), 개년(5개년), 씹(씹다), 보지(보지 마), 닥쳐(닥쳐오다), 새끼(새끼 고양이)
--   - 확인 테스트: ForbiddenWordSeedTest (이 파일을 읽어서 정상 문장이 안 막히는지 봄). 단어를 더하면 테스트부터 돌리기
--   - 관리자·운영자·admin 같은 사칭 방지 단어는 여기 말고 NicknameService(닉네임만)에 있음
-- 넣는 법: docker cp 로 넣고 source (01~04와 같음). created_by = NULL(처음 넣은 것)
SET NAMES utf8mb4;
SET time_zone = '+09:00';

INSERT INTO forbidden_word (word, created_at, created_by) VALUES
-- 욕설
('씨발', NOW(), NULL),
('씨바', NOW(), NULL),
('씨팔', NOW(), NULL),
('시팔', NOW(), NULL),
('씨벌', NOW(), NULL),
('쓰벌', NOW(), NULL),
('시발놈', NOW(), NULL),
('시발년', NOW(), NULL),
('시발새끼', NOW(), NULL),
('ㅅㅂ', NOW(), NULL),
('ㅆㅂ', NOW(), NULL),
('병신', NOW(), NULL),
('븅신', NOW(), NULL),
('빙신', NOW(), NULL),
('ㅂㅅ', NOW(), NULL),
('개새끼', NOW(), NULL),
('개새기', NOW(), NULL),
('개색기', NOW(), NULL),
('개색끼', NOW(), NULL),
('개세끼', NOW(), NULL),
('개쉑', NOW(), NULL),
('씹새끼', NOW(), NULL),
('씹새', NOW(), NULL),
('씹년', NOW(), NULL),
('좆', NOW(), NULL),
('좃같', NOW(), NULL),
('존나', NOW(), NULL),
('지랄', NOW(), NULL),
('썅', NOW(), NULL),
('쌍놈', NOW(), NULL),
('쌍년', NOW(), NULL),
('미친놈', NOW(), NULL),
('미친년', NOW(), NULL),
('미친새끼', NOW(), NULL),
('니애미', NOW(), NULL),
('느금마', NOW(), NULL),
('엠창', NOW(), NULL),
('염병할', NOW(), NULL),
-- 영어·자판 그대로 친 것 (tlqkf = 시발, qudtls = 병신, wlfkf = 지랄)
('fuck', NOW(), NULL),
('shit', NOW(), NULL),
('bitch', NOW(), NULL),
('asshole', NOW(), NULL),
('sibal', NOW(), NULL),
('ssibal', NOW(), NULL),
('tlqkf', NOW(), NULL),
('qudtls', NOW(), NULL),
('wlfkf', NOW(), NULL),
-- 비하·혐오 표현
('한남충', NOW(), NULL),
('김치녀', NOW(), NULL),
('된장녀', NOW(), NULL),
('맘충', NOW(), NULL),
('틀딱', NOW(), NULL),
('급식충', NOW(), NULL),
('짱깨', NOW(), NULL),
('쪽바리', NOW(), NULL);
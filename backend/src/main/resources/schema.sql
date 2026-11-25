-- =====================================================================
-- 서로(書路) ERD v10 (2026-11-23) / MySQL 8.0.16 이상
-- v10: book.class_name 추가(정보나루 class_nm "문학 > 한국문학 > 소설", BOOK-03 주제 칩, 11/23 결정)
--      이미 만든 DB는 이 한 줄만: ALTER TABLE book ADD COLUMN class_name VARCHAR(100) NULL AFTER class_no;
-- v9: 멘토링 #5(11/11) 반영
--     usage_counter 삭제(AI 하루 횟수 + 소장 확인 1인 20회 제한 모두 없앰, 11/12 결정)
--     SPRING_SESSION·SPRING_SESSION_ATTRIBUTES 추가(11/9 결정 B3: 배포 서버는 세션을 DB에 저장)
--       → Spring Session JDBC 4.1.1 공식 schema-mysql.sql과 같은 구조. 이름이 대문자인 건 라이브러리 규칙이라 예외.
--         인덱스만 이 문서 규칙대로 CREATE TABLE 안으로 옮김(ALTER·CREATE INDEX 없음)
-- v8: book_popularity.seq 추가 + UQ를 seq 기준으로 / data_sync_log.retry_count CHECK >= 0
--     library.phone VARCHAR(50) / library_code_link.ext_lat·ext_lng·ext_detail 추가 / event.is_free → free
-- v7: data_sync_issue.rule_code CHECK·주석만 바뀜(R1~R10 → R·D·E·P·B·H·T + 1~19)
-- 28개 테이블(우리 표 26개 + 스프링 세션 2개). 모든 제약조건(PK·UQ·FK·CHECK·DEFAULT·인덱스)은 CREATE 문 안에 있음. ALTER 없음.
-- FK가 가리키는 테이블이 먼저 나오도록 순서를 맞춤. 위에서부터 한 번에 실행하면 됨.
-- =====================================================================


-- CREATE DATABASE `library` DEFAULT CHARACTER SET utf8mb4;
-- USE `library`;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 4-1. member (회원 계정)
-- ---------------------------------------------------------------------
CREATE TABLE `member` (
  `id`                   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '회원 번호',
  `provider`             VARCHAR(10)  NOT NULL COMMENT '가입 방법 KAKAO/LOCAL',
  `provider_id`          VARCHAR(50)  NULL     COMMENT '카카오 회원번호(탈퇴 시 NULL)',
  `email`                VARCHAR(100) NULL     COMMENT '이메일(로그인 아이디, 탈퇴 시 NULL)',
  `password`             VARCHAR(100) NULL     COMMENT 'BCrypt 비밀번호(탈퇴 시 NULL)',
  `nickname`             VARCHAR(20)  NOT NULL COMMENT '닉네임(탈퇴 시 탈퇴회원_{id})',
  `gender`               VARCHAR(10)  NOT NULL COMMENT '성별 FEMALE/MALE',
  `age_group`            VARCHAR(15)  NOT NULL COMMENT '연령대',
  `profile_type`         VARCHAR(10)  NOT NULL DEFAULT 'HORONGI' COMMENT '프로필 종류 HORONGI/NONE/PHOTO/KAKAO',
  `profile_color`        CHAR(7)      NULL     COMMENT '프로필 배경색 코드 #RRGGBB',
  `profile_image_url`    VARCHAR(500) NULL     COMMENT '카카오 사진 주소 또는 내 사진 경로',
  `role`                 VARCHAR(10)  NOT NULL DEFAULT 'USER' COMMENT '역할 USER/ADMIN',
  `terms_agreed_at`      DATETIME     NOT NULL COMMENT '약관 동의 시각',
  `push_event_enabled`   BOOLEAN      NOT NULL DEFAULT TRUE COMMENT '행사 알림 켜기',
  `push_popular_enabled` BOOLEAN      NOT NULL DEFAULT TRUE COMMENT '인기 도서 알림 켜기',
  `push_review_enabled`  BOOLEAN      NOT NULL DEFAULT TRUE COMMENT '리뷰 알림 켜기',
  `created_at`           DATETIME     NOT NULL COMMENT '가입 시각',
  `updated_at`           DATETIME     NOT NULL COMMENT '수정 시각',
  `withdrawn`            BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '탈퇴 여부(TRUE=탈퇴)',
  `withdrawn_at`         DATETIME     NULL     COMMENT '탈퇴 시각',
  `failed_login_count`   TINYINT      NOT NULL DEFAULT 0 COMMENT '이메일 로그인 연속 실패 수',
  `locked_until`         DATETIME     NULL     COMMENT '로그인 잠금 풀리는 시각',
  CONSTRAINT `pk_member` PRIMARY KEY (`id`),
  CONSTRAINT `uq_member_provider_provider_id` UNIQUE (`provider`, `provider_id`),
  CONSTRAINT `uq_member_email` UNIQUE (`email`),
  CONSTRAINT `uq_member_nickname` UNIQUE (`nickname`),
  CONSTRAINT `chk_member_provider` CHECK (`provider` IN ('KAKAO', 'LOCAL')),
  CONSTRAINT `chk_member_gender` CHECK (`gender` IN ('FEMALE', 'MALE')),
  CONSTRAINT `chk_member_age_group` CHECK (`age_group` IN ('TEENS', 'TWENTIES', 'THIRTIES', 'FORTIES', 'FIFTIES_PLUS')),
  CONSTRAINT `chk_member_profile_type` CHECK (`profile_type` IN ('HORONGI', 'NONE', 'PHOTO', 'KAKAO')),
  CONSTRAINT `chk_member_profile_color` CHECK (`profile_color` IS NULL OR `profile_color` REGEXP '^#[0-9A-Fa-f]{6}$'),
  CONSTRAINT `chk_member_role` CHECK (`role` IN ('USER', 'ADMIN')),
  CONSTRAINT `chk_member_withdrawn_at` CHECK ((`withdrawn` = FALSE AND `withdrawn_at` IS NULL)
                                           OR (`withdrawn` = TRUE AND `withdrawn_at` IS NOT NULL)),
  CONSTRAINT `chk_member_failed_login_count` CHECK (`failed_login_count` BETWEEN 0 AND 5),
  KEY `idx_member_withdrawn` (`withdrawn`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='회원 계정';

-- ---------------------------------------------------------------------
-- 4-25. email_verification (이메일 인증 코드) [v6 새로]
-- ---------------------------------------------------------------------
CREATE TABLE `email_verification` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '번호',
  `email`       VARCHAR(100) NOT NULL COMMENT '코드를 보낸 이메일',
  `purpose`     VARCHAR(15)  NOT NULL COMMENT '용도 SIGNUP/PASSWORD_RESET',
  `code_hash`   CHAR(64)     NOT NULL COMMENT '인증 코드 SHA-256',
  `fail_count`  TINYINT      NOT NULL DEFAULT 0 COMMENT '틀린 횟수(5면 다시 받기)',
  `sent_at`     DATETIME     NOT NULL COMMENT '보낸 시각(60초 재전송 막기)',
  `expires_at`  DATETIME     NOT NULL COMMENT '만료 시각(보낸 뒤 10분)',
  `verified_at` DATETIME     NULL     COMMENT '맞힌 시각',
  CONSTRAINT `pk_email_verification` PRIMARY KEY (`id`),
  CONSTRAINT `uq_email_verification_email_purpose` UNIQUE (`email`, `purpose`),
  CONSTRAINT `chk_email_verification_purpose` CHECK (`purpose` IN ('SIGNUP', 'PASSWORD_RESET')),
  CONSTRAINT `chk_email_verification_fail_count` CHECK (`fail_count` BETWEEN 0 AND 5),
  CONSTRAINT `chk_email_verification_expires` CHECK (`expires_at` > `sent_at`),
  KEY `idx_email_verification_expires_at` (`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='이메일 인증 코드';

-- ---------------------------------------------------------------------
-- 4-2. genre (장르)
-- ---------------------------------------------------------------------
CREATE TABLE `genre` (
  `id`         INT         NOT NULL AUTO_INCREMENT COMMENT '장르 번호',
  `name`       VARCHAR(20) NOT NULL COMMENT '장르 이름',
  `sort_order` INT         NOT NULL COMMENT '마법사 버튼 순서',
  `updated_at` DATETIME    NOT NULL COMMENT '수정 시각',
  `updated_by` BIGINT      NULL     COMMENT '수정한 관리자',
  CONSTRAINT `pk_genre` PRIMARY KEY (`id`),
  CONSTRAINT `uq_genre_name` UNIQUE (`name`),
  CONSTRAINT `fk_genre_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `member` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='마법사 주제(장르)';

-- ---------------------------------------------------------------------
-- 4-2. genre_kdc (장르 ↔ KDC 앞자리)
-- ---------------------------------------------------------------------
CREATE TABLE `genre_kdc` (
  `id`         INT        NOT NULL AUTO_INCREMENT COMMENT '번호',
  `genre_id`   INT        NOT NULL COMMENT '장르',
  `kdc_prefix` VARCHAR(5) NOT NULL COMMENT 'KDC 앞자리(문자열)',
  CONSTRAINT `pk_genre_kdc` PRIMARY KEY (`id`),
  CONSTRAINT `uq_genre_kdc_genre_prefix` UNIQUE (`genre_id`, `kdc_prefix`),
  CONSTRAINT `fk_genre_kdc_genre_id` FOREIGN KEY (`genre_id`) REFERENCES `genre` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_genre_kdc_prefix` CHECK (`kdc_prefix` REGEXP '^[0-9]{1,3}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='장르-KDC 연결';

-- ---------------------------------------------------------------------
-- 4-3. genre_keyword (장르별 마법사 키워드 칩)
-- ---------------------------------------------------------------------
CREATE TABLE `genre_keyword` (
  `id`         INT         NOT NULL AUTO_INCREMENT COMMENT '번호',
  `genre_id`   INT         NOT NULL COMMENT '장르',
  `keyword`    VARCHAR(30) NOT NULL COMMENT '칩 글자',
  `sort_order` INT         NOT NULL COMMENT '칩 순서',
  `updated_at` DATETIME    NOT NULL COMMENT '수정 시각',
  `updated_by` BIGINT      NULL     COMMENT '수정한 관리자',
  CONSTRAINT `pk_genre_keyword` PRIMARY KEY (`id`),
  CONSTRAINT `uq_genre_keyword_genre_keyword` UNIQUE (`genre_id`, `keyword`),
  CONSTRAINT `fk_genre_keyword_genre_id` FOREIGN KEY (`genre_id`) REFERENCES `genre` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_genre_keyword_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `member` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='장르별 키워드 칩';

-- ---------------------------------------------------------------------
-- 4-4. district (서울 25개 구)
-- ---------------------------------------------------------------------
CREATE TABLE `district` (
  `code`       VARCHAR(4)   NOT NULL COMMENT '구 코드',
  `name`       VARCHAR(10)  NOT NULL COMMENT '구 이름',
  `search_url` VARCHAR(300) NULL     COMMENT '구 통합도서관 검색 주소',
  `sort_order` INT          NOT NULL COMMENT '드롭다운 순서',
  CONSTRAINT `pk_district` PRIMARY KEY (`code`),
  CONSTRAINT `uq_district_name` UNIQUE (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='서울 자치구';

-- ---------------------------------------------------------------------
-- 4-5. library (도서관)
-- ---------------------------------------------------------------------
CREATE TABLE `library` (
  `id`                BIGINT        NOT NULL AUTO_INCREMENT COMMENT '도서관 번호(최종 목록 library_id)',
  `source`            VARCHAR(10)   NOT NULL COMMENT '출처 SEOUL/D4L/MANUAL',
  `name`              VARCHAR(100)  NOT NULL COMMENT '도서관 이름',
  `library_type`      VARCHAR(10)   NOT NULL COMMENT '종류 PUBLIC/SMALL/NATIONAL',
  `district_code`     VARCHAR(4)    NOT NULL COMMENT '구 코드',
  `address`           VARCHAR(200)  NOT NULL COMMENT '주소',
  `phone`             VARCHAR(50)   NULL     COMMENT '전화',
  `homepage_url`      VARCHAR(300)  NULL     COMMENT '홈페이지',
  `lat`               DECIMAL(10,7) NULL     COMMENT '위도',
  `lng`               DECIMAL(10,7) NULL     COMMENT '경도',
  `status`            VARCHAR(15)   NOT NULL DEFAULT 'OPEN' COMMENT '운영 상태 OPEN/CLOSED_TEMP',
  `active`            BOOLEAN       NOT NULL DEFAULT TRUE COMMENT '보이기(FALSE=숨김)',
  `lending_type`      VARCHAR(20)   NOT NULL DEFAULT 'LENDABLE' COMMENT '대출 구분',
  `notice`            VARCHAR(200)  NULL     COMMENT '상세 안내 한 줄',
  `hours_raw`         VARCHAR(500)  NULL     COMMENT '운영시간 원문',
  `hours_parse_ok`    BOOLEAN       NOT NULL DEFAULT FALSE COMMENT '운영시간 파싱 성공',
  `hours_manual`      BOOLEAN       NOT NULL DEFAULT FALSE COMMENT '관리자가 운영시간 직접 입력',
  `closed_raw`        VARCHAR(300)  NULL     COMMENT '휴관일 원문',
  `closed_weekdays`   VARCHAR(30)   NULL     COMMENT '휴관 요일 MON,SAT (11/12 20→30)',
  `closed_on_holiday` BOOLEAN       NULL     COMMENT '공휴일 휴관',
  `closed_nth_rule`   VARCHAR(50)   NULL     COMMENT 'n번째 주 휴관 규칙',
  `created_at`        DATETIME      NOT NULL COMMENT '등록 시각',
  `updated_at`        DATETIME      NOT NULL COMMENT '마지막 업데이트',
  `updated_by`        BIGINT        NULL     COMMENT '수정한 관리자',
  CONSTRAINT `pk_library` PRIMARY KEY (`id`),
  CONSTRAINT `fk_library_district_code` FOREIGN KEY (`district_code`) REFERENCES `district` (`code`),
  CONSTRAINT `fk_library_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `member` (`id`) ON DELETE SET NULL,
  CONSTRAINT `chk_library_source` CHECK (`source` IN ('SEOUL', 'D4L', 'MANUAL')),
  CONSTRAINT `chk_library_type` CHECK (`library_type` IN ('PUBLIC', 'SMALL', 'NATIONAL')),
  CONSTRAINT `chk_library_status` CHECK (`status` IN ('OPEN', 'CLOSED_TEMP')),
  CONSTRAINT `chk_library_lending_type` CHECK (`lending_type` IN ('LENDABLE', 'IN_LIBRARY_ONLY', 'INFO_ONLY')),
  CONSTRAINT `chk_library_lat` CHECK (`lat` IS NULL OR `lat` BETWEEN 37.40 AND 37.75),
  CONSTRAINT `chk_library_lng` CHECK (`lng` IS NULL OR `lng` BETWEEN 126.70 AND 127.30),
  KEY `idx_library_district_code` (`district_code`),
  KEY `idx_library_active_status` (`active`, `status`),
  KEY `idx_library_hours_parse_ok` (`hours_parse_ok`)
) ENGINE=InnoDB AUTO_INCREMENT=1340 DEFAULT CHARSET=utf8mb4 COMMENT='도서관';

-- ---------------------------------------------------------------------
-- 4-6. library_code_link (외부 코드 연결표)
-- ---------------------------------------------------------------------
CREATE TABLE `library_code_link` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '번호',
  `source`        VARCHAR(10)  NOT NULL COMMENT '외부 출처 SEOUL/D4L/NLK',
  `source_code`   VARCHAR(20)  NOT NULL COMMENT '외부 코드',
  `library_id`    BIGINT       NULL     COMMENT '우리 도서관(연결 안 함=NULL)',
  `status`        VARCHAR(10)  NOT NULL COMMENT '연결 상태',
  `review_reason` VARCHAR(15)  NULL     COMMENT '확인 필요 사유',
  `match_method`  VARCHAR(10)  NOT NULL COMMENT '연결 방법',
  `ext_name`      VARCHAR(100) NULL     COMMENT '외부 데이터 이름',
  `ext_address`   VARCHAR(200) NULL     COMMENT '외부 데이터 주소',
  `ext_lat`       DECIMAL(10,7) NULL    COMMENT '외부 데이터 위도(마지막 수집)',
  `ext_lng`       DECIMAL(10,7) NULL    COMMENT '외부 데이터 경도(마지막 수집)',
  `ext_detail`    TEXT         NULL     COMMENT '외부 데이터 나머지 값(마지막 수집, JSON)',
  `last_seen_at`  DATETIME     NULL     COMMENT '마지막으로 수집에 나온 시각',
  `confirmed_at`  DATETIME     NULL     COMMENT '사람이 확인한 시각',
  `created_at`    DATETIME     NOT NULL COMMENT '등록 시각',
  `updated_at`    DATETIME     NOT NULL COMMENT '수정 시각',
  `updated_by`    BIGINT       NULL     COMMENT '승인·변경한 관리자',
  CONSTRAINT `pk_library_code_link` PRIMARY KEY (`id`),
  CONSTRAINT `uq_library_code_source_code` UNIQUE (`source`, `source_code`),
  CONSTRAINT `uq_library_code_library_source` UNIQUE (`library_id`, `source`),
  CONSTRAINT `fk_library_code_link_library_id` FOREIGN KEY (`library_id`) REFERENCES `library` (`id`),
  CONSTRAINT `fk_library_code_link_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `member` (`id`) ON DELETE SET NULL,
  CONSTRAINT `chk_library_code_link_source` CHECK (`source` IN ('SEOUL', 'D4L', 'NLK')),
  CONSTRAINT `chk_library_code_link_status` CHECK (`status` IN ('CONFIRMED', 'SUGGESTED', 'REJECTED')),
  CONSTRAINT `chk_library_code_link_reason` CHECK (`review_reason` IS NULL OR `review_reason` IN ('NEW_CODE', 'MISSING', 'CHANGED')),
  CONSTRAINT `chk_library_code_link_method` CHECK (`match_method` IN ('INITIAL', 'NAME', 'ADDRESS', 'COORD', 'MANUAL')),
  KEY `idx_library_code_library_id` (`library_id`),
  KEY `idx_library_code_status_reason` (`status`, `review_reason`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='외부 도서관 코드 연결표';

-- ---------------------------------------------------------------------
-- 4-7. library_hours (요일별 운영 구간)
-- ---------------------------------------------------------------------
CREATE TABLE `library_hours` (
  `id`         BIGINT  NOT NULL AUTO_INCREMENT COMMENT '번호',
  `library_id` BIGINT  NOT NULL COMMENT '도서관',
  `weekday`    TINYINT NOT NULL COMMENT '요일 1=월~7=일',
  `period`     TINYINT NOT NULL DEFAULT 1 COMMENT '그날 몇 번째 구간',
  `open_time`  TIME    NOT NULL COMMENT '여는 시각',
  `close_time` TIME    NOT NULL COMMENT '닫는 시각(24:00은 23:59:59)',
  CONSTRAINT `pk_library_hours` PRIMARY KEY (`id`),
  CONSTRAINT `uq_library_hours_library_weekday_period` UNIQUE (`library_id`, `weekday`, `period`),
  CONSTRAINT `fk_library_hours_library_id` FOREIGN KEY (`library_id`) REFERENCES `library` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_library_hours_weekday` CHECK (`weekday` BETWEEN 1 AND 7),
  CONSTRAINT `chk_library_hours_period` CHECK (`period` >= 1),
  CONSTRAINT `chk_library_hours_time` CHECK (`close_time` > `open_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='도서관 요일별 운영 구간';

-- ---------------------------------------------------------------------
-- 4-8. favorite_library (즐겨찾기)
-- ---------------------------------------------------------------------
CREATE TABLE `favorite_library` (
  `id`         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '번호',
  `member_id`  BIGINT   NOT NULL COMMENT '회원',
  `library_id` BIGINT   NOT NULL COMMENT '도서관',
  `created_at` DATETIME NOT NULL COMMENT '즐겨찾기한 시각',
  CONSTRAINT `pk_favorite_library` PRIMARY KEY (`id`),
  CONSTRAINT `uq_favorite_library_member_library` UNIQUE (`member_id`, `library_id`),
  CONSTRAINT `fk_favorite_library_member_id` FOREIGN KEY (`member_id`) REFERENCES `member` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_favorite_library_library_id` FOREIGN KEY (`library_id`) REFERENCES `library` (`id`),
  KEY `idx_favorite_library_library_id` (`library_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='즐겨찾기 도서관';

-- ---------------------------------------------------------------------
-- 4-9. event (행사)
-- ---------------------------------------------------------------------
CREATE TABLE `event` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '번호',
  `source_key`      VARCHAR(64)   NOT NULL COMMENT '행사 고유키(cultcode, MANUAL:...)',
  `library_id`      BIGINT        NULL     COMMENT '연결된 도서관',
  `match_status`    VARCHAR(15)   NOT NULL COMMENT '연결 상태',
  `title`           VARCHAR(300)  NOT NULL COMMENT '행사 제목',
  `place_raw`       VARCHAR(300)  NULL     COMMENT '장소 원문',
  `lat`             DECIMAL(10,7) NULL     COMMENT '위도',
  `lng`             DECIMAL(10,7) NULL     COMMENT '경도',
  `start_date`      DATE          NOT NULL COMMENT '시작일',
  `end_date`        DATE          NOT NULL COMMENT '끝나는 날',
  `time_raw`        VARCHAR(200)  NULL     COMMENT '시간 원문',
  `target`          VARCHAR(200)  NULL     COMMENT '대상 원문',
  `target_group`    VARCHAR(10)   NULL     COMMENT '관리자가 고친 대상 CHILD/ADULT/BOTH(NULL=규칙 계산)',
  `free`            BOOLEAN       NULL     COMMENT '무료(TRUE)/유료(FALSE)/확인 필요(NULL)',
  `fee_raw`         VARCHAR(200)  NULL     COMMENT '요금 문구',
  `category`        VARCHAR(50)   NULL     COMMENT '분류(CODENAME)',
  `program_text`    TEXT          NULL     COMMENT '행사 안내(PROGRAM)',
  `link_url`        VARCHAR(500)  NULL     COMMENT '상세 링크',
  `image_url`       VARCHAR(500)  NULL     COMMENT '대표 이미지',
  `hidden`          BOOLEAN       NOT NULL DEFAULT FALSE COMMENT '숨김',
  `manual_override` BOOLEAN       NOT NULL DEFAULT FALSE COMMENT '관리자 수정(수집이 덮어쓰지 않음)',
  `notified_at`     DATETIME      NULL     COMMENT '즐겨찾기 알림 보낸 시각',
  `created_at`      DATETIME      NOT NULL COMMENT '등록 시각',
  `updated_at`      DATETIME      NOT NULL COMMENT '수정 시각',
  `updated_by`      BIGINT        NULL     COMMENT '수정한 관리자',
  CONSTRAINT `pk_event` PRIMARY KEY (`id`),
  CONSTRAINT `uq_event_source_key` UNIQUE (`source_key`),
  CONSTRAINT `fk_event_library_id` FOREIGN KEY (`library_id`) REFERENCES `library` (`id`),
  CONSTRAINT `fk_event_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `member` (`id`) ON DELETE SET NULL,
  CONSTRAINT `chk_event_match_status` CHECK (`match_status` IN ('MATCHED', 'UNMATCHED', 'NOT_NEEDED')),
  CONSTRAINT `chk_event_target_group` CHECK (`target_group` IS NULL OR `target_group` IN ('CHILD', 'ADULT', 'BOTH')),
  CONSTRAINT `chk_event_dates` CHECK (`end_date` >= `start_date`),
  KEY `idx_event_start_end` (`start_date`, `end_date`),
  KEY `idx_event_library_id` (`library_id`),
  KEY `idx_event_match_status` (`match_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='도서관·책 관련 행사';

-- ---------------------------------------------------------------------
-- 4-10. book (책)
-- ---------------------------------------------------------------------
CREATE TABLE `book` (
  `isbn13`              CHAR(13)     NOT NULL COMMENT 'ISBN 13자리',
  `title`               VARCHAR(300) NOT NULL COMMENT '제목',
  `author`              VARCHAR(300) NULL     COMMENT '저자',
  `publisher`           VARCHAR(100) NULL     COMMENT '출판사',
  `pub_year`            SMALLINT     NULL     COMMENT '출판연도(정보나루)',
  `cover_url`           VARCHAR(500) NULL     COMMENT '표지(카카오)',
  `description`         TEXT         NULL     COMMENT '책 소개',
  `description_source`  VARCHAR(10)  NULL     COMMENT '소개 출처 D4L/KAKAO',
  `class_no`            VARCHAR(20)  NULL     COMMENT 'KDC 번호',
  `class_name`          VARCHAR(100) NULL     COMMENT 'KDC 이름(정보나루 class_nm) [v10]',  
  `kdc_main`            CHAR(1)      NULL     COMMENT 'KDC 대분류',
  `info_source`         VARCHAR(10)  NOT NULL DEFAULT 'KAKAO' COMMENT '기본 정보 출처 KAKAO/D4L',
  `kakao_fetched_at`    DATETIME     NULL     COMMENT '카카오 정보 받은 시각',
  `d4l_fetched_at`      DATETIME     NULL     COMMENT '정보나루 상세 받은 시각',
  `editions_fetched_at` DATETIME     NULL     COMMENT '다른 판 찾아본 시각',
  `created_at`          DATETIME     NOT NULL COMMENT '저장 시각',
  CONSTRAINT `pk_book` PRIMARY KEY (`isbn13`),
  CONSTRAINT `chk_book_isbn13` CHECK (`isbn13` REGEXP '^97[89][0-9]{10}$'),
  CONSTRAINT `chk_book_description_source` CHECK (`description_source` IS NULL OR `description_source` IN ('D4L', 'KAKAO')),
  CONSTRAINT `chk_book_info_source` CHECK (`info_source` IN ('KAKAO', 'D4L')),
  CONSTRAINT `chk_book_kdc_main` CHECK (`kdc_main` IS NULL OR `kdc_main` REGEXP '^[0-9]$'),
  KEY `idx_book_kdc_main` (`kdc_main`),
  KEY `idx_book_d4l_fetched_at` (`d4l_fetched_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='책';

-- ---------------------------------------------------------------------
-- 4-11. book_edition (같은 책의 다른 판)
-- ---------------------------------------------------------------------
CREATE TABLE `book_edition` (
  `id`             BIGINT   NOT NULL AUTO_INCREMENT COMMENT '번호',
  `isbn13`         CHAR(13) NOT NULL COMMENT '대표 책',
  `edition_isbn13` CHAR(13) NOT NULL COMMENT '다른 판 ISBN(FK 아님)',
  `created_at`     DATETIME NOT NULL COMMENT '저장 시각',
  CONSTRAINT `pk_book_edition` PRIMARY KEY (`id`),
  CONSTRAINT `uq_book_edition_isbn_edition` UNIQUE (`isbn13`, `edition_isbn13`),
  CONSTRAINT `fk_book_edition_isbn13` FOREIGN KEY (`isbn13`) REFERENCES `book` (`isbn13`) ON DELETE CASCADE,
  CONSTRAINT `chk_book_edition_isbn` CHECK (`edition_isbn13` REGEXP '^97[89][0-9]{10}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='같은 책의 다른 판';

-- ---------------------------------------------------------------------
-- 4-12. reading_log (내 서재 = 별점 + 리뷰)
-- ---------------------------------------------------------------------
CREATE TABLE `reading_log` (
  `id`                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '번호',
  `member_id`          BIGINT       NOT NULL COMMENT '회원(탈퇴해도 남음)',
  `isbn13`             CHAR(13)     NOT NULL COMMENT '책',
  `rating`             TINYINT      NOT NULL COMMENT '별점 1~5',
  `review`             VARCHAR(300) NULL     COMMENT '리뷰',
  `created_at`         DATETIME     NOT NULL COMMENT '읽었어요 누른 시각(읽은 날짜로 표시)',
  `updated_at`         DATETIME     NOT NULL COMMENT '수정 시각',
  `review_reminded_at` DATETIME     NULL     COMMENT '리뷰 알림 보낸 시각',
  CONSTRAINT `pk_reading_log` PRIMARY KEY (`id`),
  CONSTRAINT `uq_reading_log_member_isbn` UNIQUE (`member_id`, `isbn13`),
  CONSTRAINT `fk_reading_log_member_id` FOREIGN KEY (`member_id`) REFERENCES `member` (`id`),
  CONSTRAINT `fk_reading_log_isbn13` FOREIGN KEY (`isbn13`) REFERENCES `book` (`isbn13`),
  CONSTRAINT `chk_reading_log_rating` CHECK (`rating` BETWEEN 1 AND 5),
  KEY `idx_reading_log_isbn_created` (`isbn13`, `created_at`),
  KEY `idx_reading_log_isbn_rating` (`isbn13`, `rating`),
  KEY `idx_reading_log_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='내 서재·별점·리뷰';

-- ---------------------------------------------------------------------
-- 4-13. book_popularity (인기대출·급상승 순위)
-- ---------------------------------------------------------------------
CREATE TABLE `book_popularity` (
  `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '번호',
  `list_type`    VARCHAR(15) NOT NULL COMMENT '목록 POPULAR/TRENDING',
  `base_date`    DATE        NOT NULL COMMENT '기준일(어제)',
  `period_start` DATE        NULL     COMMENT '집계 시작일(POPULAR만)',
  `age_group`    VARCHAR(15) NOT NULL DEFAULT 'ALL' COMMENT '연령대',
  `gender`       VARCHAR(10) NOT NULL DEFAULT 'ALL' COMMENT '성별',
  `seq`          SMALLINT    NOT NULL COMMENT '응답 순서(정보나루 no, 1부터, 겹치지 않음)',
  `ranking`      INT         NOT NULL COMMENT '순위(같은 순위 있음, 화면 표시용)',
  `isbn13`       CHAR(13)    NOT NULL COMMENT '책',
  `loan_count`   INT         NULL     COMMENT '대출 횟수',
  `collected_at` DATETIME    NOT NULL COMMENT '수집 시각',
  CONSTRAINT `pk_book_popularity` PRIMARY KEY (`id`),
  CONSTRAINT `uq_book_popularity_snapshot_seq` UNIQUE (`list_type`, `base_date`, `age_group`, `gender`, `seq`),
  CONSTRAINT `fk_book_popularity_isbn13` FOREIGN KEY (`isbn13`) REFERENCES `book` (`isbn13`),
  CONSTRAINT `chk_book_popularity_list_type` CHECK (`list_type` IN ('POPULAR', 'TRENDING')),
  CONSTRAINT `chk_book_popularity_age_group` CHECK (`age_group` IN ('TEENS', 'TWENTIES', 'THIRTIES', 'FORTIES', 'FIFTIES_PLUS', 'ALL')),
  CONSTRAINT `chk_book_popularity_gender` CHECK (`gender` IN ('FEMALE', 'MALE', 'ALL')),
  CONSTRAINT `chk_book_popularity_ranking` CHECK (`ranking` >= 1),
  CONSTRAINT `chk_book_popularity_seq` CHECK (`seq` >= 1),
  KEY `idx_book_popularity_isbn13` (`isbn13`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='인기대출·급상승 순위';

-- ---------------------------------------------------------------------
-- 4-14. holding_fetch (소장 조회 한 번 = 한 줄, 하루 캐시)
-- ---------------------------------------------------------------------
CREATE TABLE `holding_fetch` (
  `id`         BIGINT     NOT NULL AUTO_INCREMENT COMMENT '번호',
  `isbn13`     CHAR(13)   NOT NULL COMMENT '조회한 ISBN(FK 아님, 다른 판 포함)',
  `source`     VARCHAR(5) NOT NULL COMMENT '출처 D4L/NLK',
  `fetched_at` DATETIME   NOT NULL COMMENT '조회한 시각',
  CONSTRAINT `pk_holding_fetch` PRIMARY KEY (`id`),
  CONSTRAINT `uq_holding_fetch_isbn_source` UNIQUE (`isbn13`, `source`),
  CONSTRAINT `chk_holding_fetch_source` CHECK (`source` IN ('D4L', 'NLK')),
  CONSTRAINT `chk_holding_fetch_isbn13` CHECK (`isbn13` REGEXP '^97[89][0-9]{10}$'),
  KEY `idx_holding_fetch_fetched_at` (`fetched_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='소장 조회 기록';

-- ---------------------------------------------------------------------
-- 4-14. holding_library (그 조회에서 나온 소장 도서관)
-- ---------------------------------------------------------------------
CREATE TABLE `holding_library` (
  `id`         BIGINT NOT NULL AUTO_INCREMENT COMMENT '번호',
  `fetch_id`   BIGINT NOT NULL COMMENT '소장 조회',
  `library_id` BIGINT NOT NULL COMMENT '소장 도서관',
  CONSTRAINT `pk_holding_library` PRIMARY KEY (`id`),
  CONSTRAINT `uq_holding_library_fetch_library` UNIQUE (`fetch_id`, `library_id`),
  CONSTRAINT `fk_holding_library_fetch_id` FOREIGN KEY (`fetch_id`) REFERENCES `holding_fetch` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_holding_library_library_id` FOREIGN KEY (`library_id`) REFERENCES `library` (`id`),
  KEY `idx_holding_library_library_id` (`library_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='소장 조회 결과 도서관';

-- ---------------------------------------------------------------------
-- 4-15. forbidden_word (금칙어)
-- ---------------------------------------------------------------------
CREATE TABLE `forbidden_word` (
  `id`         INT         NOT NULL AUTO_INCREMENT COMMENT '번호',
  `word`       VARCHAR(50) NOT NULL COMMENT '금칙어',
  `created_at` DATETIME    NOT NULL COMMENT '추가 시각',
  `created_by` BIGINT      NULL     COMMENT '추가한 관리자(초기 데이터=NULL)',
  CONSTRAINT `pk_forbidden_word` PRIMARY KEY (`id`),
  CONSTRAINT `uq_forbidden_word_word` UNIQUE (`word`),
  CONSTRAINT `fk_forbidden_word_created_by` FOREIGN KEY (`created_by`) REFERENCES `member` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='닉네임·리뷰 금칙어';

-- ---------------------------------------------------------------------
-- 4-16. push_subscription (웹 푸시 구독)
-- ---------------------------------------------------------------------
CREATE TABLE `push_subscription` (
  `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '번호',
  `member_id`       BIGINT       NOT NULL COMMENT '회원',
  `endpoint`        VARCHAR(500) NOT NULL COMMENT '푸시 서버 주소',
  `p256dh`          VARCHAR(200) NOT NULL COMMENT '브라우저 공개키',
  `auth`            VARCHAR(100) NOT NULL COMMENT '인증값',
  `user_agent`      VARCHAR(200) NULL     COMMENT '기기·브라우저',
  `created_at`      DATETIME     NOT NULL COMMENT '구독 시각',
  `last_success_at` DATETIME     NULL     COMMENT '마지막 발송 성공',
  CONSTRAINT `pk_push_subscription` PRIMARY KEY (`id`),
  CONSTRAINT `uq_push_subscription_endpoint` UNIQUE (`endpoint`),
  CONSTRAINT `fk_push_subscription_member_id` FOREIGN KEY (`member_id`) REFERENCES `member` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='웹 푸시 구독';

-- ---------------------------------------------------------------------
-- 4-18. notice (공지)  ※ notification_log가 가리켜서 먼저 만듦
-- ---------------------------------------------------------------------
CREATE TABLE `notice` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '번호',
  `title`      VARCHAR(100) NOT NULL COMMENT '제목',
  `content`    TEXT         NOT NULL COMMENT '본문',
  `visible`    BOOLEAN      NOT NULL DEFAULT TRUE COMMENT '보이기',
  `created_by` BIGINT       NOT NULL COMMENT '작성 관리자',
  `updated_by` BIGINT       NULL     COMMENT '수정 관리자',
  `created_at` DATETIME     NOT NULL COMMENT '작성 시각',
  `updated_at` DATETIME     NOT NULL COMMENT '수정 시각',
  CONSTRAINT `pk_notice` PRIMARY KEY (`id`),
  CONSTRAINT `fk_notice_created_by` FOREIGN KEY (`created_by`) REFERENCES `member` (`id`),
  CONSTRAINT `fk_notice_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `member` (`id`) ON DELETE SET NULL,
  KEY `idx_notice_visible_created` (`visible`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='공지';

-- ---------------------------------------------------------------------
-- 4-17. notification_log (보낸 알림 기록)
-- ---------------------------------------------------------------------
CREATE TABLE `notification_log` (
  `id`                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '번호',
  `notification_type` VARCHAR(15)  NOT NULL COMMENT '알림 종류',
  `ref_key`           VARCHAR(30)  NOT NULL COMMENT '중복 막는 키(날짜·달)',
  `title`             VARCHAR(100) NOT NULL COMMENT '알림 제목',
  `body`              VARCHAR(300) NULL     COMMENT '알림 내용',
  `notice_id`         BIGINT       NULL     COMMENT '공지 푸시면 그 공지',
  `target_count`      INT          NOT NULL DEFAULT 0 COMMENT '보낼 구독 수',
  `success_count`     INT          NOT NULL DEFAULT 0 COMMENT '성공 수',
  `fail_count`        INT          NOT NULL DEFAULT 0 COMMENT '실패 수',
  `sent_by`           BIGINT       NULL     COMMENT '보낸 관리자(자동=NULL)',
  `created_at`        DATETIME     NOT NULL COMMENT '보낸 시각',
  CONSTRAINT `pk_notification_log` PRIMARY KEY (`id`),
  CONSTRAINT `uq_notification_log_type_ref` UNIQUE (`notification_type`, `ref_key`),
  CONSTRAINT `fk_notification_log_notice_id` FOREIGN KEY (`notice_id`) REFERENCES `notice` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_notification_log_sent_by` FOREIGN KEY (`sent_by`) REFERENCES `member` (`id`) ON DELETE SET NULL,
  CONSTRAINT `chk_notification_log_type` CHECK (`notification_type` IN ('EVENT_NEW', 'POPULAR_MONTHLY', 'NOTICE', 'REVIEW_REMIND')),
  CONSTRAINT `chk_notification_log_counts` CHECK (`target_count` >= 0 AND `success_count` >= 0 AND `fail_count` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='보낸 알림 기록';

-- ---------------------------------------------------------------------
-- 4-19. data_sync_log (수집 기록)
-- ---------------------------------------------------------------------
CREATE TABLE `data_sync_log` (
  `id`                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '번호',
  `sync_type`         VARCHAR(20)  NOT NULL COMMENT '수집 종류',
  `trigger_type`      VARCHAR(10)  NOT NULL COMMENT '자동/수동',
  `triggered_by`      BIGINT       NULL     COMMENT '수동 실행한 관리자',
  `started_at`        DATETIME     NOT NULL COMMENT '시작 시각',
  `ended_at`          DATETIME     NULL     COMMENT '끝난 시각',
  `status`            VARCHAR(10)  NOT NULL COMMENT '상태',
  `retry_count`       INT          NOT NULL DEFAULT 0 COMMENT '이번 수집에서 다시 부른 횟수 합(요청마다 2번까지)',
  `received_count`    INT          NOT NULL DEFAULT 0 COMMENT '받은 건수',
  `saved_count`       INT          NOT NULL DEFAULT 0 COMMENT '저장 건수',
  `fixed_count`       INT          NOT NULL DEFAULT 0 COMMENT '보정 건수',
  `excluded_count`    INT          NOT NULL DEFAULT 0 COMMENT '제외 건수',
  `deactivated_count` INT          NOT NULL DEFAULT 0 COMMENT '숨김 처리 도서관 수',
  `parse_fail_count`  INT          NOT NULL DEFAULT 0 COMMENT '운영시간 파싱 실패 수',
  `detail`            VARCHAR(300) NULL     COMMENT '종류별 요약',
  `error_message`     TEXT         NULL     COMMENT '실패 원인',
  CONSTRAINT `pk_data_sync_log` PRIMARY KEY (`id`),
  CONSTRAINT `fk_data_sync_log_triggered_by` FOREIGN KEY (`triggered_by`) REFERENCES `member` (`id`) ON DELETE SET NULL,
  CONSTRAINT `chk_data_sync_log_sync_type` CHECK (`sync_type` IN ('LIBRARY_PUBLIC', 'LIBRARY_SMALL', 'LIBRARY_D4L', 'EVENT',
                                                                'POPULAR', 'TRENDING', 'BOOK_D4L', 'HOLIDAY', 'TODAY_BOOK')),
  CONSTRAINT `chk_data_sync_log_trigger_type` CHECK (`trigger_type` IN ('SCHEDULED', 'MANUAL')),
  CONSTRAINT `chk_data_sync_log_status` CHECK (`status` IN ('RUNNING', 'SUCCESS', 'FAILED')),
  CONSTRAINT `chk_data_sync_log_retry` CHECK (`retry_count` >= 0),
  KEY `idx_data_sync_log_type_started` (`sync_type`, `started_at`),
  KEY `idx_data_sync_log_started_at` (`started_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='데이터 수집 기록';

-- ---------------------------------------------------------------------
-- 4-20. data_sync_issue (제외·보정 건 상세)
-- ---------------------------------------------------------------------
CREATE TABLE `data_sync_issue` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '번호',
  `sync_log_id` BIGINT       NOT NULL COMMENT '수집 기록',
  `issue_type`  VARCHAR(10)  NOT NULL COMMENT 'EXCLUDED/FIXED',
  `rule_code`   VARCHAR(10)  NOT NULL COMMENT '점검 규칙 번호(R·D·E·P·B·H·T + 1~19)',
  `target_key`  VARCHAR(50)  NULL     COMMENT '원본 식별값',
  `raw_value`   TEXT         NULL     COMMENT '문제가 된 원문',
  `reason`      VARCHAR(200) NOT NULL COMMENT '사유',
  CONSTRAINT `pk_data_sync_issue` PRIMARY KEY (`id`),
  CONSTRAINT `fk_data_sync_issue_sync_log_id` FOREIGN KEY (`sync_log_id`) REFERENCES `data_sync_log` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_data_sync_issue_type` CHECK (`issue_type` IN ('EXCLUDED', 'FIXED')),
  CONSTRAINT `chk_data_sync_issue_rule` CHECK (`rule_code` REGEXP '^[RDEPBHT]([1-9]|1[0-9])$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='수집 제외·보정 상세';

-- ---------------------------------------------------------------------
-- 4-21. api_usage_daily (외부 API 하루 호출 수)
-- ---------------------------------------------------------------------
CREATE TABLE `api_usage_daily` (
  `id`          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '번호',
  `api_name`    VARCHAR(20) NOT NULL COMMENT 'API·용도 이름',
  `usage_date`  DATE        NOT NULL COMMENT '날짜',
  `call_count`  INT         NOT NULL DEFAULT 0 COMMENT '호출 수',
  `daily_limit` INT         NULL     COMMENT '그날 한도(없으면 NULL)',
  `stopped_at`  DATETIME    NULL     COMMENT '그날 호출을 멈춘 시각',
  CONSTRAINT `pk_api_usage_daily` PRIMARY KEY (`id`),
  CONSTRAINT `uq_api_usage_daily_api_date` UNIQUE (`api_name`, `usage_date`),
  CONSTRAINT `chk_api_usage_daily_api_name` CHECK (`api_name` IN ('NARU_HOLDING', 'NARU_DETAIL', 'NARU_BATCH', 'NARU_SPARE',
                                                                 'NLK', 'KAKAO_BOOK', 'KAKAO_LOCAL', 'AI', 'MODERATION',
                                                                 'HOLIDAY', 'SEOUL')),
  CONSTRAINT `chk_api_usage_daily_count` CHECK (`call_count` >= 0),
  CONSTRAINT `chk_api_usage_daily_limit` CHECK (`daily_limit` IS NULL OR `daily_limit` > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='외부 API 하루 호출 수';

-- ---------------------------------------------------------------------
-- 4-22. usage_counter → [v9] 삭제 (멘토링 #5 + 11/12 결정: 횟수 제한 없앰). 번호는 비워 둠
-- ---------------------------------------------------------------------

-- ---------------------------------------------------------------------
-- 4-23. holiday (공휴일)
-- ---------------------------------------------------------------------
CREATE TABLE `holiday` (
  `holiday_date` DATE        NOT NULL COMMENT '공휴일 날짜',
  `name`         VARCHAR(50) NOT NULL COMMENT '공휴일 이름',
  `collected_at` DATETIME    NOT NULL COMMENT '받은 시각',
  CONSTRAINT `pk_holiday` PRIMARY KEY (`holiday_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='공휴일';

-- ---------------------------------------------------------------------
-- 4-24. today_book (오늘의 책)
-- ---------------------------------------------------------------------
CREATE TABLE `today_book` (
  `pick_date`  DATE     NOT NULL COMMENT '날짜',
  `isbn13`     CHAR(13) NOT NULL COMMENT '뽑은 책',
  `created_at` DATETIME NOT NULL COMMENT '뽑은 시각',
  CONSTRAINT `pk_today_book` PRIMARY KEY (`pick_date`),
  CONSTRAINT `fk_today_book_isbn13` FOREIGN KEY (`isbn13`) REFERENCES `book` (`isbn13`),
  KEY `idx_today_book_isbn13` (`isbn13`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='오늘의 책';

-- ---------------------------------------------------------------------
-- 4-26. SPRING_SESSION / SPRING_SESSION_ATTRIBUTES (로그인 세션) [v9 새로]
--   Spring Session JDBC가 읽고 쓰는 표. 우리 코드(엔티티)는 이 표를 직접 쓰지 않음.
--   이름·칸은 라이브러리가 정한 그대로(대문자). 바꾸면 세션 저장이 안 됨.
-- ---------------------------------------------------------------------
CREATE TABLE `SPRING_SESSION` (
  `PRIMARY_ID`            CHAR(36)     NOT NULL COMMENT '세션 행 번호(UUID)',
  `SESSION_ID`            CHAR(36)     NOT NULL COMMENT '쿠키에 들어가는 세션 ID',
  `CREATION_TIME`         BIGINT       NOT NULL COMMENT '만든 시각(밀리초)',
  `LAST_ACCESS_TIME`      BIGINT       NOT NULL COMMENT '마지막 요청 시각(밀리초)',
  `MAX_INACTIVE_INTERVAL` INT          NOT NULL COMMENT '요청이 없으면 끝나는 시간(초)',
  `EXPIRY_TIME`           BIGINT       NOT NULL COMMENT '끝나는 시각(밀리초)',
  `PRINCIPAL_NAME`        VARCHAR(100) NULL     COMMENT '로그인한 사람 이름(우리는 회원 번호)',
  CONSTRAINT `SPRING_SESSION_PK` PRIMARY KEY (`PRIMARY_ID`),
  UNIQUE KEY `SPRING_SESSION_IX1` (`SESSION_ID`),
  KEY `SPRING_SESSION_IX2` (`EXPIRY_TIME`),
  KEY `SPRING_SESSION_IX3` (`PRINCIPAL_NAME`)
) ENGINE=InnoDB ROW_FORMAT=DYNAMIC DEFAULT CHARSET=utf8mb4 COMMENT='로그인 세션(Spring Session JDBC)';

CREATE TABLE `SPRING_SESSION_ATTRIBUTES` (
  `SESSION_PRIMARY_ID` CHAR(36)     NOT NULL COMMENT '어느 세션(SPRING_SESSION.PRIMARY_ID)',
  `ATTRIBUTE_NAME`     VARCHAR(200) NOT NULL COMMENT '세션에 넣은 값 이름',
  `ATTRIBUTE_BYTES`    BLOB         NOT NULL COMMENT '값(자바 직렬화)',
  CONSTRAINT `SPRING_SESSION_ATTRIBUTES_PK` PRIMARY KEY (`SESSION_PRIMARY_ID`, `ATTRIBUTE_NAME`),
  CONSTRAINT `SPRING_SESSION_ATTRIBUTES_FK` FOREIGN KEY (`SESSION_PRIMARY_ID`) REFERENCES `SPRING_SESSION` (`PRIMARY_ID`) ON DELETE CASCADE
) ENGINE=InnoDB ROW_FORMAT=DYNAMIC DEFAULT CHARSET=utf8mb4 COMMENT='로그인 세션 속 값(Spring Session JDBC)';

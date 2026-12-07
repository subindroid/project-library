# 서로(書路) · 서울 도서관 PWA

> 내 취향에 맞는 책을 찾고, 그 책이 있는 **서울의 도서관**까지 이어 주는 모바일 웹앱(PWA)이에요.
취향 ↔ 도서 ↔ 도서관을 한 번에 잇는 것이 핵심이에요.
> 
- 서비스 주소: **https://seoro-library.kr:8443** (포트 `:8443`까지 꼭 적어요)
- 팀: 김수빈(백엔드, A) · 이승은(프론트엔드, B)
- 이 문서만 따라 하면 빈 Windows PC에서 같은 화면을 띄울 수 있도록 썼어요 (요구사항 NFR-05).

---

## 1. 무엇을 할 수 있나요

`dev` 브랜치에 합쳐진 기능 기준이에요 (2026-12-03, `cd32f51`).

| 영역 | 기능 |
| --- | --- |
| 도서관 | 서울 도서관 1,338곳 목록·지도(카카오 지도), 지금 운영 중 · 내 주변 2km · 공공도서관만 · 밤/주말 필터, 운영 중 먼저·휴관은 맨 아래, 상세(요일별 운영 시간·휴관일), 즐겨찾기 |
| 책 | 인기 대출·급상승 도서, 제목·저자 책 검색, 책 상세 + 서울 도서관 소장·대출 가능 여부, 오늘의 책 |
| AI | 취향 마법사로 책 추천 (OpenAI), 말로 도서관 검색, 줄거리·구절로 책 찾기 |
| 독서 기록 | 읽었어요 + 별점·리뷰, 내 독서 기록 |
| 행사 | 서울 도서관 문화 행사 목록·상세 |
| 회원 | 이메일 가입(인증 코드 메일)·로그인·비밀번호 찾기, 카카오 로그인, 내 정보 수정·탈퇴, 프로필 사진(사진 검사 포함) |
| 알림 | 웹 푸시 받기·끄기 (새 행사 매일 09:00, 인기 도서 09:10) |
| 관리자 (`/admin`) | A1 요약·수집 실행/기록, A2 도서관 수정·운영 시간·코드 연결 확인, A3 행사 숨김·요금·도서관 연결, A4 회원 검색·역할 변경 |
| 자동 수집 | 도서관 매주 월 04:00, 행사 매일 05:00, 급상승 매일 03:30, 인기 대출 매달 5일 03:00, 공휴일 매달 1일 03:10 (모두 서울 시각) |
- 관리자 A5(공지·전체 알림·금칙어·장르 칩)와 A6(작업 기록) 화면은 아직 제목만 있어요. 공지·금칙어·장르 API는 PR #120, #121에서 작업 중이에요.

## 2. 기술 스택

| 구분 | 사용 |
| --- | --- |
| 프론트엔드 | React 19 + Vite 8, React Router 7, Tailwind CSS 4, axios, PWA(`public/sw.js`, `manifest.webmanifest`) |
| 백엔드 | Spring Boot 4.1.1, **Java 25**, **Maven**(래퍼 `mvnw` 포함), Spring Data JPA, Spring Security(세션 + CSRF), Spring Session JDBC, `application.properties` |
| DB | MySQL 8.4 (Docker Compose, 내 PC 포트 **3307**, DB 이름 `library`) |
| 외부 API | 서울 열린데이터광장, 도서관 정보나루, 카카오(책 검색·로그인·지도), OpenAI(추천·검색·사진 검사), 국립중앙도서관(소장), 특일 정보(공휴일), Resend(메일) |
| 배포 | KT 클라우드(Ubuntu) + 호스트 Nginx(HTTPS 8443, Let's Encrypt) + Docker(백엔드·MySQL) |
| 개발 도구 | VS Code (프론트·백엔드 둘 다), Git/GitHub |

## 3. 폴더 구조

```
project-library/
├─ backend/                    Spring Boot (Maven)
│  ├─ mvnw, mvnw.cmd           Maven 래퍼 (Maven 따로 안 깔아도 됨)
│  └─ src/main/resources/
│     ├─ application.properties  설정 (비밀 값은 .env에서 읽음)
│     ├─ schema.sql              표 28개 (ERD v10). Spring이 자동 실행하지 않음
│     ├─ db/seed/01~06_*.sql     처음 데이터 (구 25 · 도서관 1,338 · 코드 연결 · 운영 시간 · 금칙어 · 장르 칩)
│     └─ ai/                     AI 프롬프트
├─ frontend/                   React + Vite
│  ├─ .env.example             카카오 지도 키 자리
│  └─ src/ (pages, api, components …)
├─ docs/data-samples/          외부 API 실제 응답 샘플 (키는 가림)
├─ docker-compose.yml          개발용 MySQL
└─ .env.example                백엔드·DB 비밀 값 자리 (실제 값은 .env에)
```

## 4. 처음 준비 (Windows)

| 설치할 것 | 버전 | 확인 명령 (PowerShell) |
| --- | --- | --- |
| Git | 아무 최신 | `git --version` |
| Docker Desktop | 최신 | `docker --version` |
| JDK | **25** | `java -version` |
| Node.js | **22** (20.19 이상 또는 22.12 이상) | `node -v` |
| VS Code | 최신 + Extension Pack for Java, Spring Boot Extension Pack |  |

명령은 모두 **PowerShell**에서, **저장소 최상위 폴더**에서 시작해요(아니면 따로 적어 뒀어요).

## 5. 내 PC에서 실행하기

### 5-1. 코드 받기

```powershell
git clone https://github.com/subindroid/project-library.git
cd project-library
git switch dev
```

### 5-2. 비밀 값 파일 만들기

```powershell
Copy-Item .env.example .env
Copy-Item frontend/.env.example frontend/.env.local
```

- `.env`에 **최소한 `DB_PASSWORD`, `DB_ROOT_PASSWORD` 두 줄**만 채우면 서버가 켜져요(값은 직접 정해요). 나머지 키는 6장을 보고, 쓰려는 기능의 키만 넣으면 돼요.
- `.env`, `frontend/.env.local`은 `.gitignore`에 있어서 깃에 안 올라가요. 실제 키는 노션·메신저·커밋에 적지 않아요.

### 5-3. DB 켜기 (Docker)

**Docker Desktop을 먼저 켜고** 왼쪽 아래가 `Engine running`인지 확인해요. 안 켜져 있으면 아래 명령이 `failed to connect to the docker API at npipe:////./pipe/dockerDesktopLinuxEngine`으로 실패해요.

```powershell
docker compose up -d
docker compose ps        # library-mysql 이 Up 이면 OK
```

- `.env`의 `DB_PASSWORD`·`DB_ROOT_PASSWORD`로 MySQL이 만들어져요. 사용자 `library`, DB `library`, 내 PC 포트 `3307`.
- **MySQL이 다 켜진 뒤에** 5-4로 가요. `docker compose logs mysql`에서 `ready for connections ... port: 3306`이 보이면 준비 끝이에요(처음 켤 때 나오는 `port: 0` 줄은 아직 준비 중). 그전에 하면 `ERROR 2002`가 나요.
- **이미 이 PC에 `library-mysql` 컨테이너나 볼륨이 있으면** 새 폴더에 clone해도 그 DB를 그대로 다시 써요. Compose 프로젝트 이름이 폴더 이름(`project-library`)에서 오고, 컨테이너 이름도 `library-mysql`로 고정이라서예요. 이때 5-4를 하면 `Table 'member' already exists`, `Duplicate entry '0001'`이 나요 → 5-4 상자 아래 안내를 봐요.

### 5-4. 표 만들기 + 처음 데이터 넣기 (빈 DB에 처음 한 번만)

`ddl-auto=validate`라서 Spring은 표를 만들지 않아요. `schema.sql`을 먼저, 그다음 `db/seed`의 파일을 01 → 06 순서로 넣어요. **표가 하나도 없는 빈 DB에서만** 해요(이미 넣은 DB에 다시 하면 위 오류가 나요).

```powershell
# 1) 표 28개
docker cp backend/src/main/resources/schema.sql library-mysql:/tmp/schema.sql
docker exec library-mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -ulibrary library < /tmp/schema.sql'

# 2) 처음 데이터 6개 파일 (이름 순서대로)
docker cp backend/src/main/resources/db/seed library-mysql:/tmp/
docker exec library-mysql sh -c 'for f in /tmp/seed/*.sql; do echo $f; MYSQL_PWD=$MYSQL_PASSWORD mysql -ulibrary library < $f || exit 1; done'

# 3) 확인: 도서관 1338, 표 28 이 나오면 OK
'SELECT COUNT(*) FROM library;' | docker exec -i library-mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -ulibrary library'
"SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'library';" | docker exec -i library-mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -ulibrary library'
```

- 명령은 작은따옴표 `'…'` 그대로 복사해요. 파일 내용은 컨테이너 안에서 읽어서 한글이 깨지지 않아요(PowerShell의 `Get-Content | docker exec`는 한글이 깨질 수 있어서 안 써요).
- **SQL 한 줄을 실행할 때는 `mysql -e "…"`를 쓰지 않고, 위 3)처럼 SQL을 `|`로 넘겨요(`docker exec -i`).** Windows PowerShell은 `'…'` 안의 큰따옴표 `"`를 docker에 넘길 때 지워 버려서 `-e "…"` 형태가 `ERROR 1064`로 실패해요. 넘기는 SQL에는 한글을 넣지 않아요(PowerShell 5.1은 파이프로 한글을 넘기면 깨질 수 있어요).
- Git Bash·리눅스(bash)에서는 맨 앞만 `echo "SELECT COUNT(*) FROM library;" | docker exec -i …`로 바꿔요(bash에서 `'…' |`는 명령으로 읽혀요).
- **이미 데이터가 있는 DB라면**(위 확인에서 1338·28이 나오면) 5-4는 건너뛰고 5-5로 가요.
- **기존 DB를 남긴 채 새 DB로 따로 시험하려면** (예: 새 폴더에서 README 재현): 기존 컨테이너는 지우지 말고 `docker stop library-mysql`로 멈춘 뒤, 새 폴더의 `docker-compose.yml`에서 `container_name`만 다른 이름(예: `library-mysql-test`)으로 바꾸고(이 변경은 커밋하지 않음) `docker compose -p seoro-test up -d`처럼 켜요. `-p` 이름은 영어 소문자·숫자·`-`·`_`만 돼요(한글 안 됨). 그러면 볼륨도 `seoro-test_mysql-data`로 새로 생겨요. 이후 명령의 `library-mysql`은 바꾼 컨테이너 이름으로 바꿔 쓰고, `docker compose ps`·`logs`·`down`에도 `-p seoro-test`를 붙여요. 두 DB를 동시에 켜려면 `ports`의 `3307`도 바꿔야 하고, 그때는 `application.properties`의 `spring.datasource.url` 포트도 맞춰야 해요.
- `docker compose down -v`는 **DB 데이터(볼륨)까지 지워요.** 지워도 되는 DB인 게 확실할 때만 쓰고, 기본 해결책으로 쓰지 않아요.

### 5-5. 백엔드 실행 (http://localhost:8080)

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

- 로그에 `Started BackendApplication`이 나오면 OK. 다른 창에서 `curl.exe http://localhost:8080/api/health` → `{"status":"ok",…}`.
- `.env`는 `backend/`에서 켜든 최상위에서 켜든 찾아요 (`spring.config.import`에 두 경로 다 적혀 있음).
- VS Code에서는 `BackendApplication.java`의 **Run**을 눌러도 돼요.
- `MAIL_MODE`를 비워 두면 메일을 실제로 안 보내고 **백엔드 로그에 인증 코드를 찍어요** (`서로 인증 코드: 123456`). 키 없이 가입을 시험할 때 써요.

### 5-6. 프론트엔드 실행 (http://localhost:5173)

새 PowerShell 창에서:

```powershell
cd frontend
npm ci
npm run dev
```

- 브라우저에서 **http://localhost:5173** 을 열어요.
- 화면의 `/api`, `/uploads` 요청은 Vite가 `localhost:8080`(백엔드)으로 넘겨줘요(`vite.config.js`의 proxy). 그래서 개발 중에 CORS 설정이 없어요. 배포 때는 Nginx가 같은 일을 해요.
- 지도를 보려면 `frontend/.env.local`에 `VITE_KAKAO_MAP_KEY`를 넣고 `npm run dev`를 다시 켜요.
- 빌드 확인: `npm run build` → `npm run preview` (빌드한 화면, 같은 proxy). 코드 검사: `npm run lint`.

### 5-7. 관리자 계정 만들기

관리자 화면은 **http://localhost:5173/admin** 이에요. 가입은 일반 회원(`USER`)으로만 되니, 첫 관리자는 DB에서 한 번 바꿔 줘요.

1. 화면에서 이메일로 가입해요 (인증 코드는 5-5처럼 백엔드 로그에서 봐요).
2. 역할을 바꿔요. `me@example.com`을 가입한 내 이메일로 바꿔서 (5-4의 확인 명령과 같은 `|` 방식):
    
    ```powershell
    # 역할 바꾸기
    "UPDATE member SET role = 'ADMIN' WHERE email = 'me@example.com';" | docker exec -i library-mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -ulibrary library'
    # 확인: role 이 ADMIN 이면 OK
    "SELECT id, email, role FROM member WHERE email = 'me@example.com';" | docker exec -i library-mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -ulibrary library'
    ```
    
    (bash에서는 맨 앞에 `echo`를 붙여요. `-e "…"` 방식은 PowerShell에서 따옴표가 깨져서 안 써요.)
    
3. **로그아웃 → 다시 로그인**해야 관리자 권한이 들어와요(로그인할 때 역할을 읽어서).
4. 그다음 관리자는 A4 회원 화면에서 다른 회원의 역할을 바꿀 수 있어요.

## 6. 환경 변수 (`.env`)

값은 절대 이 문서·깃에 적지 않아요. 이름과 쓰는 곳만 적어요. 빈칸이어도 되는 키는 그 기능만 꺼지거나 기본값으로 돌아요.

### 백엔드·DB (`/.env`, 템플릿 `.env.example`)

| 이름 | 필수 | 쓰는 곳 / 비우면 |
| --- | --- | --- |
| `DB_PASSWORD`, `DB_ROOT_PASSWORD` | **필수** | MySQL 비밀번호 (docker-compose와 Spring 둘 다 읽음) |
| `SEOUL_API_KEY` | 줄은 있어야 함 | 서울 열린데이터: 도서관·행사 수집. **줄 자체가 없으면 서버가 안 켜져요**(빈 값은 OK) |
| `D4L_API_KEY` | 선택 | 도서관 정보나루: 인기 대출·급상승·소장 조회·책 상세. 등록한 IP에서만 동작 |
| `KAKAO_REST_API_KEY` | 선택 | 카카오 책 검색(ISBN 붙이기) + 카카오 로그인 client_id |
| `KAKAO_CLIENT_SECRET` | 선택 | 카카오 로그인 |
| `KAKAO_REDIRECT_URI` | 선택 | 비우면 `http://localhost:5173/api/auth/kakao/callback`. 서버는 `https://seoro-library.kr:8443/api/auth/kakao/callback`. 카카오 콘솔에 등록한 주소와 한 글자도 다르면 안 돼요 |
| `OPENAI_API_KEY` | 선택 | AI 추천·말로 검색·책 찾기·프로필 사진 검사 |
| `OPENAI_MODEL`, `OPENAI_TIMEOUT_SECONDS`, `OPENAI_REASONING_EFFORT`, `OPENAI_SEARCH_TIMEOUT_SECONDS`, `OPENAI_SEARCH_REASONING_EFFORT`, `OPENAI_BOOK_SEARCH_REASONING_EFFORT` | 선택 (주석) | 시험할 때만. 기본값은 `application.properties` |
| `NLK_API_KEY` | 선택 | 국립중앙도서관 소장 확인 |
| `HOLIDAY_API_KEY` | 선택 | 특일 정보(공휴일), 공공데이터포털 **디코딩** 키 |
| `RESEND_API_KEY`, `MAIL_FROM`, `MAIL_MODE` | 선택 | 메일(Resend SMTP 465). `MAIL_MODE` 비움 = `log`(로그에만 찍음), `smtp` = 실제 발송 |
| `VERIFICATION_CODE_SECRET` | 서버만 | 인증 코드 해시 키(32바이트 Base64). 비우면 켤 때마다 임시 키 |
| `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY` | 선택 | 웹 푸시. 둘 다 비우면 푸시만 꺼짐. 배포 뒤에는 바꾸지 않기 |
| `USAGE_LIMIT_NARU_HOLDING`, `USAGE_LIMIT_NARU_DETAIL`, `USAGE_LIMIT_NARU_BATCH`, `USAGE_LIMIT_NARU_SPARE`, `USAGE_NARU_TOTAL_WARN_AT`, `USAGE_NARU_TOTAL_STOP_AT`, `USAGE_LIMIT_KAKAO_BOOK` | 서버만 (주석) | 외부 API 하루 몫 7줄. 내 PC는 비워 두면 개발 값, 서버는 운영 값(`.env.example` 주석 참고) |

`.env.example`에는 없지만 `application.properties`가 읽는 선택 키: `UPLOAD_DIR`(프로필 사진 폴더, 기본 `uploads`, 서버는 `/app/uploads`), `VAPID_SUBJECT`(기본 `mailto:no-reply@seoro-library.kr`).

### 프론트엔드 (`frontend/.env.local`, 템플릿 `frontend/.env.example`)

| 이름 | 쓰는 곳 |
| --- | --- |
| `VITE_KAKAO_MAP_KEY` | 카카오 지도 JavaScript 키. 카카오 콘솔의 JavaScript SDK 도메인에 `http://localhost:5173`(배포는 `https://seoro-library.kr:8443`)이 등록돼 있어야 해요 |

## 7. 테스트

DB(5-3·5-4)가 켜져 있고 `.env`가 있어야 해요(`BackendApplicationTests`가 실제 DB로 Spring을 켜 봐요).

```powershell
cd backend
.\mvnw.cmd test
```

- 2026-12-07 `dev`(`b19cdb6`)를 새 폴더에 clone해 재현한 결과 **1,993개 실행, 실패 0, 오류 0, 건너뜀 1** → `BUILD SUCCESS`.
- 이 프로젝트는 **Maven 래퍼**예요. Windows는 `.\mvnw.cmd test`, Git Bash·리눅스는 `sh mvnw test`(Gradle 아님, `gradlew` 없음).
- **Mockito 참고:** Windows 사용자 폴더 이름이 한글이면(예: `C:\Users\김수빈`) Mockito 기본 방식(inline)이 `Error opening zip file`로 실패해요. 그래서 저장소에 `src/test/resources/mockito-extensions/`의 두 파일(`mock-maker-subclass`, `member-accessor-reflection`)을 넣어 뒀어요. 따로 할 일은 없고, 새 테스트에서는 **인터페이스만 mock** 하고 `final`·`static` 메서드는 mock 하지 않아요.
- 프론트: `cd frontend` → `npm run lint`, `npm run build`.

## 8. 배포 (요약)

| 항목 | 내용 |
| --- | --- |
| 서버 | KT 클라우드 Ubuntu 22.04 |
| 주소 | **https://seoro-library.kr:8443** (도메인 가비아. 80/443은 같은 공인 IP를 쓰는 다른 팀 것이라 8443 사용) |
| HTTPS | Let's Encrypt 인증서(DNS TXT 수동 발급, 자동 갱신 없음 → 2027-03-02 만료 전에 다시 발급) |
| Nginx (호스트) | 화면 `/var/www/seoro`(프론트 `dist`), `/api/`·`/uploads/` → `127.0.0.1:8080`, `/sw.js`·`/manifest.webmanifest`는 캐시 없이 |
| 백엔드 | Docker 컨테이너 `seoro-backend` (`eclipse-temurin:25`, 저장소 폴더를 `/app`에 연결해 jar 실행, 서울 시각) |
| DB | Docker `library-mysql` (MySQL 8.4, `127.0.0.1:3307`만 열림) |

다시 배포하는 순서(서버, 저장소 폴더에서):

```bash
git switch dev && git pull
# 백엔드: JDK 25 컨테이너에서 빌드 → 재시작
docker run --rm -v "$PWD/backend":/app -v m2:/root/.m2 -w /app eclipse-temurin:25-jdk sh mvnw -q -DskipTests package
docker restart seoro-backend
# 프론트: Node 22 컨테이너에서 빌드 → Nginx 폴더로 복사
cd frontend
docker run --rm -u $(id -u):$(id -g) -e HOME=/tmp -v "$PWD":/app -w /app node:22 sh -c "npm ci --no-audit --no-fund && npm run build"
sudo cp -r dist/. /var/www/seoro/
```

- `mvnw`는 깃에 실행 권한 없이 올라가 있어서 리눅스에서는 `sh mvnw`로 실행해요.
- 표가 바뀐 PR이 있으면 백엔드를 켜기 전에 DB를 먼저 바꿔요(`validate`라서 표가 안 맞으면 서버가 안 켜져요). 바꾸기 전에 `mysqldump`로 백업해요.
- 서버 `.env`에는 실제 키 + `MAIL_MODE=smtp`, `VERIFICATION_CODE_SECRET`, `UPLOAD_DIR=/app/uploads`, VAPID 2줄, `USAGE_*` 운영 값 7줄, `KAKAO_REDIRECT_URI`(8443 주소)가 들어가요.

## 9. 같이 작업하는 규칙

- 기본 브랜치는 **`dev`**. 작업은 `dev`에서 새 브랜치(`feat/…`, `fix/…`, `chore/…`)를 만들어 하고, **PR은 `dev`로** 보내요.
- 다른 사람이 리뷰하고 승인해야 합쳐요(브랜치 보호). `dev`에 바로 push 하지 않아요.
- 같이 쓰는 파일(`application.properties`, `schema.sql`, `pom.xml`, `docker-compose.yml`, `.env.example`, `frontend/src/api/client.js`, `router.jsx` 등)을 고치면 PR에 꼭 적어요.
- 응답 모양은 `{ "success", "data", "error" }`, boolean 이름에 `is`를 붙이지 않아요(예: JSON `free`).

## 10. 자주 막히는 곳

| 증상 | 원인 → 해결 |
| --- | --- |
| 백엔드가 `missing table` 오류로 안 켜짐 | 5-4를 안 했거나 DB를 지웠음 → 5-4 다시 |
| `Could not resolve placeholder 'SEOUL_API_KEY'` | `.env`에 `SEOUL_API_KEY=` 줄이 없음 → `.env.example`을 다시 복사 |
| `Access denied for user 'library'` | DB를 만든 뒤 `.env`의 `DB_PASSWORD`를 바꿈 → `.env`를 처음 값으로 되돌려요. (DB를 지워도 될 때만 `docker compose down -v` 후 5-3부터. 데이터까지 지워져요) |
| 5-4에서 `Table 'member' already exists` / `Duplicate entry '0001'` | 이미 표·데이터가 있는 DB(같은 이름의 기존 컨테이너·볼륨) → 5-4 건너뛰기. 따로 시험하려면 5-4 아래 안내 |
| `mysql -e "…"` 명령이 `ERROR 1064` | PowerShell이 큰따옴표를 지움 → SQL을 `'…' \| docker exec -i …`로 넘기기 (5-4 확인 명령) |
| `failed to connect to the docker API at npipe:////./pipe/dockerDesktopLinuxEngine` | Docker Desktop이 꺼져 있음 → 켜고 `Engine running` 확인 후 5-3 다시 |
| `ERROR 2002 Can't connect` | MySQL이 아직 켜지는 중 → 30초 기다리기 |
| 화면은 뜨는데 API가 전부 실패 | 백엔드(8080)가 안 켜져 있음 → 5-5 |
| 관리자 화면에 못 들어감 | 역할을 바꾼 뒤 다시 로그인 안 함 → 로그아웃 → 로그인 |
| 지도가 안 보임 | `frontend/.env.local`의 `VITE_KAKAO_MAP_KEY` 또는 카카오 콘솔 도메인 등록 확인 후 `npm run dev` 다시 |

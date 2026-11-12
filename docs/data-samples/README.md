# data-samples

외부 API 실제 응답 모음이에요. **코드에서 칸 이름·모양을 확인할 때 이 파일을 봐요.**

- 키는 모두 `(키)`로 가렸어요. 실제 키는 `.env`에만.
- 개인정보(카카오 로그인)는 가짜 값으로 바꿨어요.
- 요청을 모르는 샘플은 "요청 기록 없음"이라고 적고, 그 API를 코드로 만들 때 실제 요청으로 다시 받아 바꿔요.
- 받은 날을 모르면 "모름"이라고 적어요.

## seoul (서울 열린데이터, `http://openapi.seoul.go.kr:8088/(키)/json/서비스이름/시작/끝/`)

| 파일 | 요청 (뒤에 붙는 것) | 받은 날 | 쓰는 곳 |
| --- | --- | --- | --- |
| SeoulPublicLibraryInfo_ok.json | `SeoulPublicLibraryInfo/1/5/` | 모름 | library 수집 (주 1회) |
| SeoulSmallLibraryInfo_ok.json | `SeoulSmallLibraryInfo/1/5/` | 모름 | library 수집 (주 1회) |
| culturalEventInfo_ok.json | `culturalEventInfo/1/5/` | 모름 | event 수집 (매일) |
| error_INFO-200.json | `SeoulPublicLibraryInfo/1/5/000` | 11/4 | 데이터 없음 (마지막 칸에 없는 값을 넣으면 옴). 실패가 아니라 0건으로 처리 |
| error_ERROR-500.json | 요청 기록 없음 (재현 안 됨) | 모름 | 서버 오류. 60초 timeout, 2회 재시도 확인용 |

## d4l (도서관 정보나루, `http://data4library.kr/api/…?authKey=(키)&format=json`)

요청은 응답 맨 위 `request` 칸 기준이에요.

| 파일 | 요청 (뒤에 붙는 것) | 받은 날 | 쓰는 곳 |
| --- | --- | --- | --- |
| libSrch_ok.json | `libSrch?region=11&pageNo=1&pageSize=5` | 모름 | library_code_link (주 1회) |
| loanItemSrch_ok.json | `loanItemSrch?region=11&age=20&gender=1&startDt=2026-09-01&endDt=2026-09-30` (pageSize는 기본값 200) | 모름 | book_popularity 인기 대출 (월 18번). `gender=1`은 여성 |
| hotTrend_ok.json | `hotTrend?searchDt=2026-10-30` | 모름 | book_popularity 급상승 (매일) |
| srchDtlList_ok.json | `srchDtlList?isbn13=9788998441012` | 모름 | book 보강 (BOOK-03) |
| srchDtlList_ok_loaninfoYN_Y.json | `srchDtlList?isbn13=9788998441012&loaninfoYN=Y` | 모름 | 쓰지 않음. 위 응답에 loanInfo(전체·지역·연령·성별 대출 건수)가 더 붙음  |
| srchDtlList_error_isbnMpngErr.json | 요청 기록 없음 (없는 책의 isbn13) | 모름 | 없는 책 |
| libSrchByBook_ok.json | `libSrchByBook?isbn=9788972758624&region=11&pageSize=1000` | 모름 | 소장 조회 (BOOK-05). `pageSize=1000`이 아니면 10곳만 옴 |
| libSrchByBook_otherEdition.json | `libSrchByBook?isbn=(다른 판)&region=11&pageSize=1000` | 모름 | 판 최대 2개 |
| libSrchByBook_error_authErr.json | `libSrchByBook?authKey=(빈 값)&isbn=9788972758624&region=11` | 10/29 | 키 오류 |
| libSrchByBook_error_isbnLengthErr.json | `libSrchByBook?isbn=0000000&region=11&pageSize=1000` | 10/29 | ISBN 오류 |
| bookExist_hasBookY.json | `bookExist?isbn13=9788936434120&libCode=711618` | 모름 | 소장 보조. 소장함, 대출 가능 (`hasBook: Y, loanAvailable: Y`) |
| bookExist_hasBookN.json | `bookExist?isbn13=9788972758624&libCode=111148` | 모름 | 소장 보조. 소장 안 함 (`hasBook: N, loanAvailable: N`) |
| bookExist_error_libCodeErr.json | `bookExist?libCode=(비참여 도서관)` | 10/29 | 비참여 도서관 |
| keywordList_ok.json | `keywordList?isbn13=9788936434120&additionalYN=Y` | 모름 | (선택) BOOK-06 |

## kakao (모든 요청에 헤더 `Authorization: KakaoAK (키)`)

| 파일 | 요청 | 받은 날 | 쓰는 곳 |
| --- | --- | --- | --- |
| book_search_isbn_total1.json | `GET https://dapi.kakao.com/v3/search/book?query=9788998441012` | 11/5 | ISBN으로 책 한 권 확인 |
| book_search_mosun_total230.json | `GET …/v3/search/book?query=모순` | 11/5 | 제목 검색: 한 번에 10건, 총 230건. 같은 제목의 다른 책이 섞임 |
| book_search_editions_total35.json | `GET …/v3/search/book?query=미움받을 용기` | 11/4 | 판 고르기: 한 번에 10건, 총 35건. 합본·세트·epub·외국어판·다른 저자가 섞임 |
| book_search_empty_total0.json | `GET …/v3/search/book?query=0000000` | 11/4 | 없는 책 |
| error_401_wrongKey.json / error_401_noHeader.json | 위 책 검색 + 헤더 `KakaoAK 00000` / 헤더 없음 | 10/29 | 키 오류 (HTTP 401) |
| user_me_beforeConsent.json / user_me_afterConsent.json | `GET https://kapi.kakao.com/v2/user/me` (로그인 뒤, 헤더 `Bearer (토큰)`) | 10/29 | 카카오 로그인 (가짜 값). after는 `scope=profile_nickname,profile_image`로 동의 다시 받은 뒤 |

## nlk (국립중앙도서관, `https://www.nl.go.kr/NL/search/openApi/search.do?key=(키)&detailSearch=true&isbnOp=isbn&apiType=json`)

| 파일 | 요청 (뒤에 붙는 것) | 받은 날 | 쓰는 곳 |
| --- | --- | --- | --- |
| search_offline_ok.json | `&isbnCode=9788998441012&systemType=오프라인자료` | 모름 | 소장 조회 국립중앙 (기준) |
| search_noSystemType_total9.json | `&isbnCode=9788998441012` (systemType 없음) | 모름 | 참고: 온라인자료 섞임. 우리는 쓰지 않음 |
| search_empty_total0.json | `&isbnCode=gdgd&systemType=오프라인자료` | 모름 | 소장 없음 (`result` 칸이 아예 없음) |
| error_010_noKey.json | `key=` 비움 | 10/29 | 키 없음 (HTTP 200, 본문 `errorCode: 010`) |
| error_011_wrongKey.json | `key=아무글자` + `&isbnCode=9788998441012&systemType=오프라인자료` | 11/4 | 잘못된 키 (HTTP 200, 본문 `errorCode: 011`) |

- 국립중앙은 오류도 HTTP 200으로 와요. 상태 코드가 아니라 본문 맨 위 `errorCode`가 있는지로 오류를 가려요.

## holiday (한국천문연구원 특일 정보, `https://apis.data.go.kr/B090041/openapi/service/SpcdeInfoService/`)

| 파일 | 요청 (뒤에 붙는 것) | 받은 날 | 쓰는 곳 |
| --- | --- | --- | --- |
| getRestDeInfo_2026.json | `getRestDeInfo?solYear=2026&_type=json&numOfRows=200&ServiceKey=(키)` | 11/2 | holiday (월 1번) |

## openai (Moderation, `POST https://api.openai.com/v1/moderations`, 헤더 `Authorization: Bearer (키)`)

| 파일 | 요청 본문 | 받은 날 | 쓰는 곳 |
| --- | --- | --- | --- |
| moderation_image_dataurl_ok.json | `{"model":"omni-moderation-latest","input":[{"type":"image_url","image_url":{"url":"data:image/jpeg;base64,(생략)"}}]}` | 11/12 | 프로필 사진 검사 (서버는 이 방식) |
| moderation_image_url_ok.json | 위와 같고 `url`만 `https://…(사진 주소)` | 11/12 | 참고. 우리 서버 사진은 외부에서 못 받으니 안 씀 |
| error_403_forbidden.json | 이미지 URL 요청 (본문 위와 같음) | 11/12 | HTTP 403, `message: Forbidden`. 키 권한·허용 모델 설정 직후에 옴. 몇 분 뒤 같은 요청이 200 (원인 추정: 설정 반영 지연) |
| moderation_image_url_flagged.json | 이미지 URL 요청 (싸우는 장면 사진) | 11/12 | 막히는 경우. `flagged: true`, `violence: true` (점수 0.81) |

## openai (7주차에 AI 추천·말로 검색·AI 책찾기 응답 추가 예정)

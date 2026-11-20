package com.mercury.backend.sync.domain;

/* data_sync_log.sync_type: 수집 종류 (ERD 4-19 CHECK와 같은 9개). 지금 코드가 있는 건 LIBRARY_PUBLIC·LIBRARY_SMALL */
public enum SyncType {
    LIBRARY_PUBLIC, LIBRARY_SMALL, LIBRARY_D4L, EVENT, POPULAR, TRENDING, BOOK_D4L, HOLIDAY, TODAY_BOOK
}
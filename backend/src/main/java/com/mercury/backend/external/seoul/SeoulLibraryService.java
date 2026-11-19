package com.mercury.backend.external.seoul;

/*
 * 서울 열린데이터 도서관 서비스 두 개 (공공·작은도서관). 응답 칸 이름은 둘이 같아요.
 */
public enum SeoulLibraryService {
    PUBLIC("SeoulPublicLibraryInfo"),
    SMALL("SeoulSmallLibraryInfo");

    private final String serviceName;

    SeoulLibraryService(String serviceName) {
        this.serviceName = serviceName;
    }

    public String serviceName() {
        return serviceName;
    }
}
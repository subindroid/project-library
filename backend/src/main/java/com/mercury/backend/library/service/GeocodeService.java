package com.mercury.backend.library.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.mercury.backend.external.kakao.KakaoAddressDoc;
import com.mercury.backend.external.kakao.KakaoLocalClient;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.dto.GeocodeResult;

import lombok.RequiredArgsConstructor;

/*
 * [8.2] 관리자 [좌표 찾기] (API-ADM-18, ADM-03 ②)
 * 찾기만 하고 저장은 안 해요. 관리자가 후보를 골라서 ADM-07(추가)·ADM-08(수정)의 lat·lng로 보내요
 * DB를 안 만지니 @Transactional 없음
 */
@Service
@RequiredArgsConstructor
public class GeocodeService {

    private final KakaoLocalClient kakaoLocalClient;

    public List<GeocodeResult> search(String address) {
        if (address == null || address.isBlank() || address.strip().length() > 200) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "address"));
        }
        List<GeocodeResult> result = new ArrayList<>();
        for (KakaoAddressDoc d : kakaoLocalClient.searchAddress(address.strip())) {
            BigDecimal lat = number(d.y());
            BigDecimal lng = number(d.x());
            if (lat == null || lng == null) {
                continue;                                  // 좌표가 이상한 줄은 뺌
            }
            result.add(new GeocodeResult(d.addressName(), d.roadAddressName(), lat, lng, inSeoul(lat, lng)));
        }
        return result;
    }

    /* "37.56353" → 37.5635300 (DB 칸 DECIMAL(10,7)에 맞게 소수 7자리). 숫자가 아니면 null */
    static BigDecimal number(String s) {
        try {
            return s == null ? null : new BigDecimal(s.strip()).setScale(7, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /* 서울 범위 = schema.sql CHECK 범위 (LibraryAdminService.checkCoordinates와 같은 숫자) */
    static boolean inSeoul(BigDecimal lat, BigDecimal lng) {
        return lat.compareTo(LibraryAdminService.LAT_MIN) >= 0 && lat.compareTo(LibraryAdminService.LAT_MAX) <= 0
                && lng.compareTo(LibraryAdminService.LNG_MIN) >= 0 && lng.compareTo(LibraryAdminService.LNG_MAX) <= 0;
    }
}

package com.mercury.backend.external.d4l;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * 정보나루 응답 껍데기들. 모양:
 *  인기대출 { "response": { "resultNum": 200, "docs": [ { "doc": {...} } ] } }
 *  급상승   { "response": { "results": [ { "result": { "date": "2026-10-29", "docs": [ { "doc": {...} } ] } } ] } }
 *  [6.5] 책 상세 { "response": { "detail": [ { "book": {...} } ] } }
 *  [6.5] 소장     { "response": { "numFound": 12, "libs": [ { "lib": { "libCode": "111453", ... } } ] } }
 *  오류     { "response": { "errCode": "authErr", "error": "인증정보가 일치하지 않습니다." } }  ← HTTP는 200
 */
final class D4lResponses {

    private D4lResponses() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LoanResponse(@JsonProperty("response") LoanBody response) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LoanBody(
            @JsonProperty("errCode") String errCode,
            @JsonProperty("error") String error,
            @JsonProperty("docs") List<LoanWrap> docs) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LoanWrap(@JsonProperty("doc") D4lLoanDoc doc) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TrendResponse(@JsonProperty("response") TrendBody response) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TrendBody(
            @JsonProperty("errCode") String errCode,
            @JsonProperty("error") String error,
            @JsonProperty("results") List<TrendResultWrap> results) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TrendResultWrap(@JsonProperty("result") TrendResult result) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TrendResult(@JsonProperty("date") String date, @JsonProperty("docs") List<TrendWrap> docs) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TrendWrap(@JsonProperty("doc") D4lTrendDoc doc) {
    }

    // ----- [6.5] 책 상세 (srchDtlList) -----
    @JsonIgnoreProperties(ignoreUnknown = true)
    record DetailResponse(@JsonProperty("response") DetailBody response) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DetailBody(
            @JsonProperty("errCode") String errCode,
            @JsonProperty("error") String error,
            @JsonProperty("detail") List<DetailWrap> detail) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DetailWrap(@JsonProperty("book") D4lBookDetail book) {
    }

    // ----- [6.5] 소장 도서관 (libSrchByBook) -----
    @JsonIgnoreProperties(ignoreUnknown = true)
    record HoldingResponse(@JsonProperty("response") HoldingBody response) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record HoldingBody(
            @JsonProperty("errCode") String errCode,
            @JsonProperty("error") String error,
            @JsonProperty("libs") List<LibWrap> libs) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LibWrap(@JsonProperty("lib") HoldingLib lib) {
    }

    /* 소장 도서관 한 곳. 이름·주소도 오지만 우리 도서관 표에 있어서 코드만 씀 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record HoldingLib(@JsonProperty("libCode") String libCode) {
    }
}

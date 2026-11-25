package com.mercury.backend.readinglog.dto;

/*
 * [6.6] API-LOG-03 요청. "보낸 칸만 바뀜" + "review: null 이면 리뷰 글만 지움"
 *
 * 문제: record로 받으면 아래 두 요청이 똑같이 review == null 이 돼서 구별이 안 돼요
 *   { "rating": 4 }                 → 리뷰는 그대로 둬야 함 (안 보냄)
 *   { "rating": 4, "review": null } → 리뷰 글을 지워야 함 (null을 보냄)
 * 해결: Jackson은 JSON에 칸이 "있을 때만" setter를 불러요 (값이 null이어도 부름)
 *       그래서 setReview가 불렸는지(reviewSent)를 따로 적어 두면 둘을 구별할 수 있어요
 *
 * 왜 @Getter를 안 붙였나: isReviewSent()가 생기면 Jackson이 "reviewSent"도 JSON 칸으로 여겨서
 * 손님이 { "reviewSent": true } 를 보내 값을 바꿀 수 있어요. 그래서 이름이 get/is로 시작하지 않는
 * reviewSent() 를 직접 만들었어요
 */
public class ReadingLogUpdateRequest {

    private Integer rating;          // 안 보냈으면 null → 별점은 그대로
    private String review;
    private boolean reviewSent;      // JSON에 "review" 칸이 있었나

    public void setRating(Integer rating) {
        this.rating = rating;
    }

    public void setReview(String review) {
        this.review = review;
        this.reviewSent = true;      // null이 와도 여기까지 옴 → "지워 주세요"
    }

    public Integer getRating() {
        return rating;
    }

    public String getReview() {
        return review;
    }

    public boolean reviewSent() {
        return reviewSent;
    }
}
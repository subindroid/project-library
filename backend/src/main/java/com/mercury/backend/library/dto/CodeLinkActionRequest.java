package com.mercury.backend.library.dto;

import jakarta.validation.constraints.NotNull;

/*
 * [8.2] API-ADM-11 PATCH /api/admin/code-links/{id} 요청
 * { "action": "CONFIRM" } / { "action": "CHANGE", "libraryId": 120 } / { "action": "REJECT" }
 * { "action": "ACKNOWLEDGE" } / { "action": "APPLY" }
 */
public record CodeLinkActionRequest(@NotNull CodeLinkAction action, Long libraryId) {
}

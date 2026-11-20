package com.mercury.backend.admin.dto;

import jakarta.validation.constraints.NotBlank;

/* API-ADM-04 요청 { "type": "LIBRARY" } */
public record SyncJobRequest(@NotBlank String type) {
}
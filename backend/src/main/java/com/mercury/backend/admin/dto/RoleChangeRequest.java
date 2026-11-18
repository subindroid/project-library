package com.mercury.backend.admin.dto;

import com.mercury.backend.member.domain.Role;

import jakarta.validation.constraints.NotNull;

/* API-ADM-23 요청 { "role": "ADMIN" } */
public record RoleChangeRequest(@NotNull Role role) {
}
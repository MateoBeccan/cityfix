package com.backend.cityfix.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public final class UserRequests {
    private UserRequests() {}

    public record RoleRef(@NotNull @Positive Long id) {}

    public record Create(@NotBlank @Size(min = 2, max = 100) String nombre,
                         @NotBlank @Email @Size(max = 100) String email,
                         @NotBlank @Size(min = 6, max = 72) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password,
                         @NotNull @Valid RoleRef role) {}

    public record CreateWithRole(@NotBlank @Size(min = 2, max = 100) String nombre,
                                 @NotBlank @Email @Size(max = 100) String email,
                                 @NotBlank @Size(min = 6, max = 72) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password,
                                 @NotBlank @Size(max = 50) String roleName) {}

    public record Update(@Size(min = 2, max = 100) String nombre,
                         @Email @Size(max = 100) String email,
                         @Size(min = 6, max = 72) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password,
                         @Size(max = 50) String roleId) {}
}

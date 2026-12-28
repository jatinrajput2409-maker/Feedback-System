package com.feedback.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CollegeCreateRequest(
        @NotBlank(message = "College name is required")
        @Size(max = 150, message = "College name must be at most 150 characters")
        String name,

        @NotBlank(message = "College code is required")
        @Size(max = 50, message = "College code must be at most 50 characters")
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "College code may contain only letters, digits, hyphen and underscore")
        String code,

        @NotBlank(message = "College email is required")
        @Email(message = "College email must be valid")
        @Size(max = 150, message = "College email must be at most 150 characters")
        String email,

        @Pattern(regexp = "^[0-9+\\-() ]{6,20}$", message = "Phone number format is invalid")
        String phone,

        @Size(max = 255, message = "Address must be at most 255 characters")
        String address,

        @Size(max = 100, message = "City must be at most 100 characters")
        String city,

        @Size(max = 100, message = "State must be at most 100 characters")
        String state,

        @Size(max = 100, message = "Country must be at most 100 characters")
        String country,

        @Size(max = 255, message = "Website must be at most 255 characters")
        String website,

        @Size(max = 500, message = "Logo URL must be at most 500 characters")
        String logoUrl
) {
}

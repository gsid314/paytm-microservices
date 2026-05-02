package com.paytm.auth.dto;

import jakarta.validation.constraints.*;
import lombok.*;
import java.util.UUID;

public class AuthDTOs {

    @Data public static class RegisterRequest {
        @NotBlank @Pattern(regexp = "^[6-9]\\d{9}$", message = "Invalid Indian mobile number")
        private String phone;
        @Email private String email;
        @NotBlank @Size(min = 2, max = 100) private String fullName;
        @NotBlank @Pattern(regexp = "\\d{6}", message = "MPIN must be 6 digits")
        private String mpin;
    }

    @Data public static class LoginRequest {
        @NotBlank private String phone;
        @NotBlank private String mpin;
    }

    @Data @Builder public static class AuthResponse {
        private String accessToken;
        private String tokenType;
        private UserDTO user;
    }

    @Data @Builder public static class UserDTO {
        private UUID   id;
        private String phone;
        private String email;
        private String fullName;
        private String kycStatus;
    }
}

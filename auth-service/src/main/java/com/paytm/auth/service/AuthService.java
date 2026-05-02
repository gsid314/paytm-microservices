package com.paytm.auth.service;

import com.paytm.auth.dto.AuthDTOs.*;
import com.paytm.auth.entity.User;
import com.paytm.auth.repository.UserRepository;
import com.paytm.auth.security.JwtService;
import com.paytm.common.events.UserRegisteredEvent;
import com.paytm.common.exception.AuthException;
import com.paytm.common.exception.ConflictException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

@Service @RequiredArgsConstructor @Slf4j
public class AuthService {

    private final UserRepository  userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService      jwtService;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepo.existsByPhone(request.getPhone()))
            throw new ConflictException("Phone already registered");

        User user = userRepo.save(User.builder()
                .phone(request.getPhone())
                .email(request.getEmail())
                .fullName(request.getFullName())
                .pinHash(passwordEncoder.encode(request.getMpin()))
                .build());

        // Publish event — wallet-service will create the wallet automatically
        kafkaTemplate.send("paytm.user.registered", user.getId().toString(),
                UserRegisteredEvent.builder()
                        .eventId(UUID.randomUUID().toString())
                        .userId(user.getId().toString())
                        .phone(user.getPhone())
                        .email(user.getEmail())
                        .fullName(user.getFullName())
                        .registeredAt(OffsetDateTime.now())
                        .build());

        log.info("Registered user {}, published user.registered event", user.getId());
        return buildResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepo.findByPhone(request.getPhone())
                .orElseThrow(() -> new AuthException("Invalid phone or MPIN"));
        if (!user.isActive())
            throw new AuthException("Account is deactivated");
        if (!passwordEncoder.matches(request.getMpin(), user.getPinHash()))
            throw new AuthException("Invalid phone or MPIN");
        return buildResponse(user);
    }

    private AuthResponse buildResponse(User user) {
        return AuthResponse.builder()
                .accessToken(jwtService.generateToken(user.getId().toString(), user.getPhone()))
                .tokenType("Bearer")
                .user(UserDTO.builder()
                        .id(user.getId())
                        .phone(user.getPhone())
                        .email(user.getEmail())
                        .fullName(user.getFullName())
                        .kycStatus(user.getKycStatus().name())
                        .build())
                .build();
    }
}

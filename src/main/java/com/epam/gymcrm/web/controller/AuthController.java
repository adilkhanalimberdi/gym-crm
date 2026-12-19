package com.epam.gymcrm.web.controller;

import com.epam.gymcrm.dto.Credentials;
import com.epam.gymcrm.dto.request.ChangePasswordRequest;
import com.epam.gymcrm.dto.request.LoginRequest;
import com.epam.gymcrm.dto.response.LoginResponse;
import com.epam.gymcrm.security.BearerTokenExtractor;
import com.epam.gymcrm.security.SecurityAccess;
import com.epam.gymcrm.service.AuthenticationService;
import com.epam.gymcrm.service.UserService;
import com.epam.gymcrm.web.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Login, logout and password change")
public class AuthController {

    private final AuthenticationService authenticationService;
    private final UserService userService;

    @PostMapping("/login")
    @Operation(summary = "Authenticate with username and password",
            description = "Returns a signed Bearer JWT on success. Locks the account for 5 minutes after 3 consecutive failed attempts.")
    @ApiResponse(responseCode = "200", description = "Authenticated; Bearer JWT returned")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Username and password do not match")
    @ApiResponse(responseCode = "423", description = "Account temporarily locked after repeated failed login attempts")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = authenticationService.login(
                new Credentials(request.username(), request.password())
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.AUTHORIZATION, BearerTokenExtractor.BEARER_PREFIX + response.token())
                .body(response);
    }

    @PutMapping("/password")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Change the password",
            description = "Requires Bearer JWT authentication. The caller can only change their own password, and the old password must match.")
    @ApiResponse(responseCode = "200", description = "Password updated")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Missing/invalid token or old password does not match")
    @ApiResponse(responseCode = "403", description = "The account belongs to another user")
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            Authentication authentication
    ) {
        String caller = SecurityAccess.requireOwner(authentication, request.username());
        userService.changePassword(caller, request.oldPassword(), request.newPassword());
        return ResponseEntity.ok().build();
    }
}
